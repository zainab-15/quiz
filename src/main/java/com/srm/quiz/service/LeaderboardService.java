package com.srm.quiz.service;

import com.srm.quiz.client.QuizApiClient;
import com.srm.quiz.config.QuizProperties;
import com.srm.quiz.model.Event;
import com.srm.quiz.model.LeaderboardEntry;
import com.srm.quiz.model.SubmitRequest;
import com.srm.quiz.model.SubmitResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class LeaderboardService {

    private static final Logger log = LoggerFactory.getLogger(LeaderboardService.class);

    private final Map<String, Integer> totals = new HashMap<>();
    private final AtomicBoolean submitted = new AtomicBoolean(false);
    private final QuizApiClient client;
    private final QuizProperties props;

    public LeaderboardService(QuizApiClient client, QuizProperties props) {
        this.client = client;
        this.props = props;
    }

    public void aggregate(List<Event> dedupedEvents) {
        if (dedupedEvents == null || dedupedEvents.isEmpty()) {
            return;
        }
        for (Event e : dedupedEvents) {
            totals.merge(e.getParticipant(), e.getScore(), Integer::sum);
        }
    }

    public List<LeaderboardEntry> buildBoard() {
        return totals.entrySet().stream()
                .map(en -> new LeaderboardEntry(en.getKey(), en.getValue()))
                .sorted(Comparator
                        .comparingInt(LeaderboardEntry::getTotalScore).reversed()
                        .thenComparing(LeaderboardEntry::getParticipant))
                .toList();
    }

    public Optional<SubmitResponse> submitOnce() {
        if (!submitted.compareAndSet(false, true)) {
            log.warn("submitOnce() called again; already submitted — skipping.");
            return Optional.empty();
        }
        List<LeaderboardEntry> board = buildBoard();
        int totalSum = board.stream().mapToInt(LeaderboardEntry::getTotalScore).sum();
        log.info("Final aggregated totals: {}", totals);
        log.info("Submitting leaderboard of {} entries, sum={}", board.size(), totalSum);

        SubmitRequest req = new SubmitRequest(props.getRegNo(), board);
        SubmitResponse resp = client.submit(req);

        if (resp != null) {
            log.info("Submit response: isCorrect={} isIdempotent={} submittedTotal={} expectedTotal={} message={}",
                    resp.isCorrect(), resp.isIdempotent(),
                    resp.getSubmittedTotal(), resp.getExpectedTotal(), resp.getMessage());
        } else {
            log.warn("Submit response body was null");
        }
        return Optional.ofNullable(resp);
    }

    Map<String, Integer> getTotalsSnapshot() {
        return new HashMap<>(totals);
    }
}
