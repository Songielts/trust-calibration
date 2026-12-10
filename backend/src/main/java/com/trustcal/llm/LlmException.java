package com.trustcal.llm;

/**
 * The LLM call itself failed (network, HTTP error, timeout, empty reply).
 * {@code retryable} marks failures that a second attempt may fix: the server could not be
 * reached, or it answered 429 (rate limit) or 5xx. A request that timed out is not retried,
 * because a participant would then wait twice as long.
 */
public class LlmException extends Exception {

    private final boolean retryable;

    public LlmException(String message) {
        this(message, null, false);
    }

    public LlmException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public LlmException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
