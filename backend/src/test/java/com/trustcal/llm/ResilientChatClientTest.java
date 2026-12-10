package com.trustcal.llm;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Retry and circuit breaker around a fake model (no network), with small settings so the tests are fast. */
class ResilientChatClientTest {

    private static final List<ChatClient.Message> MESSAGES = List.of(new ChatClient.Message("user", "hi"));

    /** Plays back a script: an exception to throw, or null for a normal reply. */
    static class ScriptedModel implements ChatClient {
        final Deque<LlmException> script = new ArrayDeque<>();
        int calls;

        @Override
        public Reply complete(List<Message> messages, double temperature, boolean jsonMode) throws LlmException {
            calls++;
            LlmException next = script.isEmpty() ? null : script.poll();
            if (next != null) throw next;
            return new Reply("{\"answer\":\"A\"}", "fake", null);
        }
    }

    private static ResilientChatClient wrap(ChatClient model) {
        CircuitBreaker breaker = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(4).minimumNumberOfCalls(4).failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .recordExceptions(LlmException.class).build());
        Retry retry = Retry.of("test", RetryConfig.custom()
                .maxAttempts(2).waitDuration(Duration.ofMillis(1))
                .retryOnException(new RetryableFailure()).build());
        return new ResilientChatClient(model, breaker, retry);
    }

    private static LlmException unreachable() {
        return new LlmException("Could not reach the server", null, true);
    }

    private static LlmException tooSlow() {
        return new LlmException("The model did not answer within 45 s", null, false);
    }

    @Test
    void aFailureThatMayBeTemporaryIsTriedOnceMore() throws LlmException {
        ScriptedModel model = new ScriptedModel();
        model.script.add(unreachable());
        ResilientChatClient client = wrap(model);

        assertEquals("fake", client.complete(MESSAGES, 0.7, true).model());
        assertEquals(2, model.calls);
        assertEquals(1, client.health().succeededAfterRetry());
    }

    @Test
    void aTimeoutIsNotRetried() {
        ScriptedModel model = new ScriptedModel();
        model.script.add(tooSlow());

        LlmException e = assertThrows(LlmException.class, () -> wrap(model).complete(MESSAGES, 0.7, true));
        assertTrue(e.getMessage().contains("did not answer"));
        assertEquals(1, model.calls);
    }

    @Test
    void repeatedFailuresOpenTheCircuitAndLaterCallsAreRefusedAtOnce() {
        ScriptedModel model = new ScriptedModel();
        for (int i = 0; i < 4; i++) model.script.add(tooSlow());
        ResilientChatClient client = wrap(model);

        for (int i = 0; i < 4; i++) {
            assertThrows(LlmException.class, () -> client.complete(MESSAGES, 0.7, true));
        }
        assertEquals("OPEN", client.health().state());

        LlmException refused = assertThrows(LlmException.class, () -> client.complete(MESSAGES, 0.7, true));
        assertTrue(refused.getMessage().contains("circuit breaker open"), refused.getMessage());
        assertEquals(4, model.calls, "an open circuit must not call the model");
        assertEquals(1, client.health().refusedWhileOpen());
    }
}
