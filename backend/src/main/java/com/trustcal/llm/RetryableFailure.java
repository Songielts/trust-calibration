package com.trustcal.llm;

import java.util.function.Predicate;

/** Tells Resilience4j which failures to retry (named in application.yml: resilience4j.retry). */
public class RetryableFailure implements Predicate<Throwable> {
    @Override
    public boolean test(Throwable t) {
        return t instanceof LlmException e && e.isRetryable();
    }
}
