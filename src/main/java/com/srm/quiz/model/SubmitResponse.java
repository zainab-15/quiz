package com.srm.quiz.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SubmitResponse {

    @JsonProperty("isCorrect")
    private boolean isCorrect;

    @JsonProperty("isIdempotent")
    private boolean isIdempotent;

    private int submittedTotal;
    private int expectedTotal;
    private String message;

    public SubmitResponse() {
    }

    public boolean isCorrect() {
        return isCorrect;
    }

    public void setCorrect(boolean correct) {
        this.isCorrect = correct;
    }

    public boolean isIdempotent() {
        return isIdempotent;
    }

    public void setIdempotent(boolean idempotent) {
        this.isIdempotent = idempotent;
    }

    public int getSubmittedTotal() {
        return submittedTotal;
    }

    public void setSubmittedTotal(int submittedTotal) {
        this.submittedTotal = submittedTotal;
    }

    public int getExpectedTotal() {
        return expectedTotal;
    }

    public void setExpectedTotal(int expectedTotal) {
        this.expectedTotal = expectedTotal;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
