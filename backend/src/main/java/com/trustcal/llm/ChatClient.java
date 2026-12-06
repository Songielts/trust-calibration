package com.trustcal.llm;

import java.util.List;

/** A single model call: messages in, the reply out. Implemented over HTTP; faked in tests. */
public interface ChatClient {

    record Message(String role, String content) {
    }

    /** The reply text, plus what the provider says about the model it actually used (null if not sent). */
    record Reply(String content, String model, String systemFingerprint) {
    }

    /**
     * @param jsonMode ask the provider to return a JSON object (OpenAI-compatible response_format)
     * @return the content of the first choice, with the model name and fingerprint the provider returned
     */
    Reply complete(List<Message> messages, double temperature, boolean jsonMode) throws LlmException;
}