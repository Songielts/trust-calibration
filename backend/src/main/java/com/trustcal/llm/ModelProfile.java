package com.trustcal.llm;

/**
 * One model the researcher can choose on the dashboard: where it is (any OpenAI-compatible API)
 * and what it is called there. Listed under llm.profiles in application.yml.
 */
public class ModelProfile {

    private String id;
    private String label;
    private String baseUrl;
    private String model;
    private String apiKey;
    private int timeoutSeconds = 45;
    /** Runs on the researcher's own computer (Ollama), so it is not reachable from the cloud server. */
    private boolean local;

    public ModelProfile() {
    }

    public ModelProfile(String id, String label, String baseUrl, String model, String apiKey, int timeoutSeconds) {
        this.id = id;
        this.label = label;
        this.baseUrl = baseUrl;
        this.model = model;
        this.apiKey = apiKey;
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    public boolean isLocal() { return local; }
    public void setLocal(boolean local) { this.local = local; }
}
