package com.srm.quiz.service;

import com.srm.quiz.client.QuizApiClient;
import com.srm.quiz.config.QuizProperties;
import com.srm.quiz.model.Event;
import com.srm.quiz.model.PollResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PollingService {

    private static final Logger log = LoggerFactory.getLogger(PollingService.class);

    private final QuizApiClient client;
    private final DeduplicationService dedup;
    private final LeaderboardService leaderboard;
    private final QuizProperties props;
    private final Sleeper sleeper;

    public PollingService(QuizApiClient client,
                          DeduplicationService dedup,
                          LeaderboardService leaderboard,
                          QuizProperties props,
                          Sleeper sleeper) {
        this.client = client;
        this.dedup = dedup;
        this.leaderboard = leaderboard;
        this.props = props;
        this.sleeper = sleeper;
    }

    public void runAllPolls() throws InterruptedException {
        int n = props.getPollCount();
        long delay = props.getPollDelayMs();

        for (int i = 0; i < n; i++) {
            log.info("Poll {} / {} — calling /quiz/messages", i, n - 1);
            PollResponse resp = client.pollMessages(props.getRegNo(), i);
            List<Event> incoming = resp == null ? List.of() : resp.getEvents();
            List<Event> fresh = dedup.filterNew(incoming);
            log.info("Poll {}: received={} new-after-dedup={} total-unique-so-far={}",
                    i, incoming.size(), fresh.size(), dedup.seenCount());
            leaderboard.aggregate(fresh);

            if (i < n - 1) {
                log.debug("Sleeping {}ms before next poll...", delay);
                sleeper.sleep(delay);
            }
        }
    }
}
