package com.srm.quiz;

import com.srm.quiz.config.QuizProperties;
import com.srm.quiz.service.LeaderboardService;
import com.srm.quiz.service.PollingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(QuizProperties.class)
public class QuizLeaderboardApplication implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(QuizLeaderboardApplication.class);

    private final PollingService polling;
    private final LeaderboardService leaderboard;
    private final QuizProperties props;

    public QuizLeaderboardApplication(PollingService polling,
                                      LeaderboardService leaderboard,
                                      QuizProperties props) {
        this.polling = polling;
        this.leaderboard = leaderboard;
        this.props = props;
    }

    public static void main(String[] args) {
        SpringApplication.run(QuizLeaderboardApplication.class, args);
    }

    @Override
    public void run(String... args) {
        long start = System.currentTimeMillis();
        log.info("Starting quiz run for regNo={} baseUrl={}", props.getRegNo(), props.getBaseUrl());

        if ("REPLACE_ME".equals(props.getRegNo()) || props.getRegNo() == null || props.getRegNo().isBlank()) {
            log.error("regNo is not configured. Set QUIZ_REG_NO env var or quiz.reg-no in application.yml.");
            System.exit(2);
        }

        try {
            polling.runAllPolls();
            leaderboard.submitOnce();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            log.error("Polling interrupted", ie);
            System.exit(3);
        } catch (Exception e) {
            log.error("Run failed", e);
            System.exit(1);
        }

        log.info("Done in {}ms", System.currentTimeMillis() - start);
    }
}
