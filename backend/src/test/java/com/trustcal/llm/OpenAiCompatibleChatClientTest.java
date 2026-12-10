package com.trustcal.llm;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/** Failure messages must say which step failed: connecting, or waiting for the answer. */
class OpenAiCompatibleChatClientTest {

    private static final String URL = "http://host.docker.internal:11434/v1/chat/completions";

    @Test
    void timeoutMessagesSayWhichStepFailed() {
        String connect = OpenAiCompatibleChatClient.describeFailure(
                new HttpConnectTimeoutException("HTTP connect timed out"), URL, 45);
        assertTrue(connect.startsWith("Could not connect to " + URL + " within 10 s"), connect);

        String request = OpenAiCompatibleChatClient.describeFailure(
                new HttpTimeoutException("request timed out"), URL, 45);
        assertEquals("The model did not answer within 45 s", request);

        IOException refused = new ConnectException("Connection refused");
        String other = OpenAiCompatibleChatClient.describeFailure(refused, URL, 45);
        assertTrue(other.contains("Connection refused"), other);
    }

    @Test
    void onlyFailuresThatMayBeTemporaryAreRetried() {
        assertTrue(OpenAiCompatibleChatClient.isRetryable(new HttpConnectTimeoutException("connect timed out")));
        assertTrue(OpenAiCompatibleChatClient.isRetryable(new ConnectException("Connection refused")));
        assertFalse(OpenAiCompatibleChatClient.isRetryable(new HttpTimeoutException("request timed out")));
    }
}
