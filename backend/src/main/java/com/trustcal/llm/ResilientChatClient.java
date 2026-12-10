package com.trustcal.llm;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.functions.CheckedSupplier;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Wraps the real model client with Resilience4j (settings in application.yml, instance "llm"):
 * <ul>
 *   <li><b>Retry</b>: a failure marked retryable (server unreachable, HTTP 429 or 5xx) is tried once more.</li>
 *   <li><b>Circuit breaker</b>: when most recent calls failed, further calls are refused at once for a
 *       while instead of each waiting for a timeout. Participants then get the frozen or scripted
 *       answer immediately (see AdviceProvider), and the provider is not flooded while it is down.
 *       After the wait a few trial calls decide whether to close the circuit again.</li>
 * </ul>
 * Invalid model output (bad JSON, no answer) is not a failed call: it is checked later by AdviceParser.
 */
@Component
@Primary
public class ResilientChatClient implements ChatClient {

    public static final String NAME = "llm";

    private final ChatClient delegate;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    @Autowired
    public ResilientChatClient(OpenAiCompatibleChatClient delegate, CircuitBreakerRegistry circuitBreakers,
                               RetryRegistry retries) {
        this(delegate, circuitBreakers.circuitBreaker(NAME), retries.retry(NAME));
    }

    /** For tests: any client with any settings. */
    public ResilientChatClient(ChatClient delegate, CircuitBreaker circuitBreaker, Retry retry) {
        this.delegate = delegate;
        this.circuitBreaker = circuitBreaker;
        this.retry = retry;
    }

    @Override
    public Reply complete(List<Message> messages, double temperature, boolean jsonMode) throws LlmException {
        CheckedSupplier<Reply> call = () -> delegate.complete(messages, temperature, jsonMode);
        // Retry outside, circuit breaker inside: every attempt counts, and an open circuit is not retried
        CheckedSupplier<Reply> guarded = Retry.decorateCheckedSupplier(retry,
                CircuitBreaker.decorateCheckedSupplier(circuitBreaker, call));
        try {
            return guarded.get();
        } catch (CallNotPermittedException e) {
            throw new LlmException("Model calls are paused after repeated failures (circuit breaker open); "
                    + "the fallback answer is used", e);
        } catch (LlmException e) {
            throw e;
        } catch (Throwable e) {
            throw new LlmException("Unexpected error: " + e.getClass().getSimpleName(), e);
        }
    }

    /** After a switch to another model, the failures of the previous one must not keep the circuit open. */
    public void reset() {
        circuitBreaker.reset();
    }

    /** What the dashboard shows about the model connection. failureRate is -1 until enough calls were made. */
    public record Health(String state, float failureRate, int recentCalls, int recentFailures,
                         long refusedWhileOpen, long succeededAfterRetry, long failedAfterRetry) {
    }

    public Health health() {
        CircuitBreaker.Metrics cb = circuitBreaker.getMetrics();
        Retry.Metrics r = retry.getMetrics();
        return new Health(circuitBreaker.getState().name(), cb.getFailureRate(), cb.getNumberOfBufferedCalls(),
                cb.getNumberOfFailedCalls(), cb.getNumberOfNotPermittedCalls(),
                r.getNumberOfSuccessfulCallsWithRetryAttempt(), r.getNumberOfFailedCallsWithRetryAttempt());
    }
}
