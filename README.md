# Quiz Leaderboard System

Spring Boot 3 backend that consumes a polling quiz API, deduplicates events per `(roundId, participant)`, aggregates scores, and submits a final sorted leaderboard exactly once.

**Assignment:** Bajaj Finserv Health / Vidal Health — JAVA Qualifier (SRM).

---

## Problem Summary

The grading API exposes a polling endpoint that returns batches of scoring events, with duplicate events appearing across polls. The task is to issue exactly **10 polls at 5-second intervals**, deduplicate the events by their composite key, sum per-participant scores, and `POST` a sorted leaderboard **exactly once** to `/quiz/submit`. Total runtime is ~45s (9 × 5s sleeps + network).

## Approach

| Concern | Strategy |
|---|---|
| **Exactly 10 polls** | Plain `for` loop `i = 0..9` in `PollingService` — no streams, no parallelism |
| **Mandatory 5s delay** | `sleeper.sleep(delay)` gated by `if (i < n - 1)` — no sleep after the last poll |
| **Dedup across polls** | `HashSet<String>` keyed on `roundId + "|" + participant`; `Set.add()` returns false on duplicates, so we combine existence-check and insert in one atomic op |
| **Submit exactly once** | `AtomicBoolean.compareAndSet(false, true)` guards `submitOnce()` — second call is a silent no-op |
| **Stable leaderboard order** | `Comparator.comparingInt(totalScore).reversed().thenComparing(participant)` — score DESC, name ASC on ties |
| **Retry on transient 5xx (GET only)** | `QuizApiClient.executeWithRetry` retries once with 1s backoff on `HttpServerErrorException`. `POST /quiz/submit` is **never** retried, per spec |
| **Testability** | `Sleeper` functional interface lets `PollingServiceTest` verify "exactly 10 calls, exactly 9 sleeps" in milliseconds instead of 45s |

## How to Run

### Prerequisites

- **Java 17 or newer** (JDK 21 tested)
- No need for a local Maven install — the project ships with `./mvnw`

### Configure the registration number

The registration number is **not** hardcoded. Supply it via env var:

```bash
export QUIZ_REG_NO=<YOUR_REG_NO>
```

Or override in `src/main/resources/application.yml`:

```yaml
quiz:
  reg-no: <YOUR_REG_NO>
```

If `regNo` is missing, the app logs an error and exits with code `2`.

### Build

```bash
./mvnw clean package
```

Produces a self-contained fat jar at `target/quiz-leaderboard-1.0.0.jar`.

### Run

```bash
# Preferred: run the built jar
java -jar target/quiz-leaderboard-1.0.0.jar

# Or via the Spring Boot Maven plugin
./mvnw spring-boot:run
```

Expected runtime: ~45 seconds (9 × 5s delays + HTTP round-trips).

### Tests

```bash
./mvnw test
```

28 unit tests covering all five critical requirements.

## Project Structure

```
.
├── pom.xml
├── mvnw, mvnw.cmd, .mvn/wrapper/...
├── src/main/java/com/srm/quiz/
│   ├── QuizLeaderboardApplication.java   # CommandLineRunner entry point
│   ├── config/
│   │   ├── QuizProperties.java           # @ConfigurationProperties binding
│   │   └── HttpConfig.java               # RestTemplate bean with timeouts
│   ├── client/
│   │   └── QuizApiClient.java            # pollMessages (retry-once-on-5xx) + submit (no retry)
│   ├── model/
│   │   ├── Event.java
│   │   ├── PollResponse.java
│   │   ├── LeaderboardEntry.java
│   │   ├── SubmitRequest.java
│   │   └── SubmitResponse.java
│   └── service/
│       ├── DeduplicationService.java     # HashSet-based composite-key dedup
│       ├── LeaderboardService.java       # Map aggregation + AtomicBoolean submit-once
│       ├── PollingService.java           # Serial 10-poll loop with Sleeper
│       └── Sleeper.java                  # Testability seam around Thread.sleep
├── src/main/resources/application.yml
└── src/test/java/com/srm/quiz/
    ├── service/
    │   ├── DeduplicationServiceTest.java
    │   ├── LeaderboardServiceTest.java
    │   └── PollingServiceTest.java
    └── client/
        └── QuizApiClientTest.java
```

## Configuration Reference (`application.yml`)

```yaml
spring:
  main:
    web-application-type: none   # CLI job, no Tomcat
    banner-mode: off

quiz:
  base-url: https://devapigw.vidalhealthtpa.com/srm-quiz-task
  reg-no: ${QUIZ_REG_NO:REPLACE_ME}
  poll-delay-ms: 5000
  poll-count: 10
  connect-timeout-ms: 5000
  read-timeout-ms: 10000
```

## Sample Log Output

A representative run of the application (trimmed for readability):

```
19:21:15.218 INFO  QuizLeaderboardApplication - Starting quiz run for regNo=2024CS101 baseUrl=https://devapigw.vidalhealthtpa.com/srm-quiz-task
19:21:15.224 INFO  PollingService - Poll 0 / 9 — calling /quiz/messages
19:21:15.612 INFO  PollingService - Poll 0: received=4 new-after-dedup=4 total-unique-so-far=4
19:21:20.613 INFO  PollingService - Poll 1 / 9 — calling /quiz/messages
19:21:20.893 INFO  PollingService - Poll 1: received=5 new-after-dedup=3 total-unique-so-far=7
19:21:25.894 INFO  PollingService - Poll 2 / 9 — calling /quiz/messages
19:21:26.170 INFO  PollingService - Poll 2: received=4 new-after-dedup=2 total-unique-so-far=9
...
19:21:59.812 INFO  PollingService - Poll 9 / 9 — calling /quiz/messages
19:22:00.101 INFO  PollingService - Poll 9: received=3 new-after-dedup=0 total-unique-so-far=17
19:22:00.102 INFO  LeaderboardService - Final aggregated totals: {Alice=100, Bob=120, Charlie=80}
19:22:00.102 INFO  LeaderboardService - Submitting leaderboard of 3 entries, sum=300
19:22:00.445 INFO  LeaderboardService - Submit response: isCorrect=true isIdempotent=false submittedTotal=300 expectedTotal=300 message=Correct!
19:22:00.446 INFO  QuizLeaderboardApplication - Done in 45228ms
```

Key things to verify from logs:
- Exactly **10 `Poll N / 9` lines** (indices 0..9).
- **9 gaps of ~5s** between polls; **no gap after poll 9**.
- `new-after-dedup` counts decrease or stay flat as duplicates appear in later polls.
- Final `submittedTotal` equals `expectedTotal` and `isCorrect=true`.

## Test Summary

```
Tests run: 28, Failures: 0, Errors: 0, Skipped: 0

DeduplicationServiceTest          6 tests  — cross-call dedup, null-safety, composite-key correctness
LeaderboardServiceTest            9 tests  — aggregation, sort order, submit-once guard, sum integrity
PollingServiceTest                7 tests  — exactly 10 calls with indices 0..9, 9 sleeps (not 10), InterruptedException propagation
QuizApiClientTest                 6 tests  — URL construction, retry-once-on-5xx (GET), no retry on 4xx, no retry on POST 5xx
```

## Exit Codes

| Code | Meaning |
|---|---|
| 0 | Successful run, leaderboard submitted |
| 1 | Generic failure (4xx, network error, unhandled exception) |
| 2 | `regNo` not configured |
| 3 | Polling interrupted (`InterruptedException` during `sleep`) |

## Assumptions

1. **Tie-break order** is not specified in the prompt. We break ties by participant name ascending — deterministic, human-readable, and consistent with "stable sort" conventions.
2. **Dedup key** is `roundId + "|" + participant`. We do **not** rely on `pollIndex` from the response since the spec explicitly says duplicates can appear across polls.
3. **`POST /quiz/submit` is never retried.** The spec says never retry a 2xx. We extend that to 5xx on submit as well — a 5xx may mean "server persisted but comms failed", and a retry could double-submit. The `AtomicBoolean` guard prevents the same JVM from re-submitting, but we do not mask the error.
4. **Sequential polls only.** No parallelism — the 5s delay is mandatory and serial.
5. **`regNo` is always supplied via config or env var.** The app fails fast (exit 2) rather than hit the API with a placeholder.
6. **Null-safe responses.** A null `events` list or null `PollResponse` body is treated as empty — defensive against server-side oddities.

## Submission

- Public GitHub repo: *(fill in after push)*
- Format: `https://github.com/<username>/<repo>.git`
