package com.srm.quiz.client;

import com.srm.quiz.config.QuizProperties;
import com.srm.quiz.model.PollResponse;
import com.srm.quiz.model.SubmitRequest;
import com.srm.quiz.model.SubmitResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.function.Supplier;

@Component
public class QuizApiClient {

    private static final Logger log = LoggerFactory.getLogger(QuizApiClient.class);
    private static final long RETRY_BACKOFF_MS = 1000L;

    private final RestTemplate restTemplate;
    private final QuizProperties props;

    public QuizApiClient(RestTemplate restTemplate, QuizProperties props) {
        this.restTemplate = restTemplate;
        this.props = props;
    }

    public PollResponse pollMessages(String regNo, int pollIndex) {
        String url = UriComponentsBuilder
                .fromHttpUrl(props.getBaseUrl() + "/quiz/messages")
                .queryParam("regNo", regNo)
                .queryParam("poll", pollIndex)
                .toUriString();
        return executeWithRetry(
                () -> restTemplate.getForObject(url, PollResponse.class),
                "pollMessages(poll=" + pollIndex + ")");
    }

    public SubmitResponse submit(SubmitRequest request) {
        String url = props.getBaseUrl() + "/quiz/submit";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<SubmitRequest> entity = new HttpEntity<>(request, headers);
        ResponseEntity<SubmitResponse> resp = restTemplate.postForEntity(url, entity, SubmitResponse.class);
        return resp.getBody();
    }

    private <T> T executeWithRetry(Supplier<T> call, String label) {
        try {
            return call.get();
        } catch (HttpServerErrorException e) {
            log.warn("{} got 5xx ({}), retrying once after {}ms...", label, e.getStatusCode(), RETRY_BACKOFF_MS);
            try {
                Thread.sleep(RETRY_BACKOFF_MS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Interrupted during retry backoff for " + label, ie);
            }
            return call.get();
        }
    }
}
