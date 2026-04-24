package com.srm.quiz.service;

import org.springframework.stereotype.Component;

@FunctionalInterface
public interface Sleeper {

    void sleep(long millis) throws InterruptedException;

    @Component
    class DefaultSleeper implements Sleeper {
        @Override
        public void sleep(long millis) throws InterruptedException {
            Thread.sleep(millis);
        }
    }
}
