package com.trustcal.llm;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Connection settings for the LLM: the models that can be chosen (llm.profiles) and which one is
 * in use now. Every call reads the active profile, so a switch on the dashboard takes effect at
 * once, without a restart. API keys come from the environment (LLM_API_KEY or DEEPSEEK_API_KEY)
 * and are never written to the database, logs or API responses.
 */
@Component
public class LlmSettings {

    private final List<ModelProfile> profiles;
    private volatile ModelProfile active;

    @Value("${llm.temperature:0.7}")
    private double temperature;

    @Value("${llm.max-tokens:600}")
    private int maxTokens;

    @Value("${llm.evaluation-threads:4}")
    private int evaluationThreads;

    @Autowired
    public LlmSettings(ModelProfiles configured) {
        this.profiles = List.copyOf(configured.getProfiles());
        if (profiles.isEmpty()) {
            throw new IllegalStateException("llm.profiles in application.yml must list at least one model");
        }
        this.active = profiles.get(0);
    }

    /** For tests: one model. */
    public LlmSettings(String baseUrl, String model, String apiKey, double temperature) {
        this(List.of(new ModelProfile("main", model, baseUrl, model, apiKey, 45)), temperature);
    }

    /** For tests: several models, the first one active. */
    public LlmSettings(List<ModelProfile> profiles, double temperature) {
        this.profiles = List.copyOf(profiles);
        this.active = this.profiles.get(0);
        this.temperature = temperature;
        this.maxTokens = 600;
        this.evaluationThreads = 2;
    }

    public List<ModelProfile> getProfiles() { return profiles; }
    public ModelProfile getActiveProfile() { return active; }

    public Optional<ModelProfile> findProfile(String id) {
        return profiles.stream().filter(p -> p.getId().equals(id)).findFirst();
    }

    /** Switches every later call to this model. The caller checks that switching is allowed now. */
    public void activate(ModelProfile profile) {
        this.active = profile;
    }

    public boolean isConfigured() { return active.isConfigured(); }
    public String getBaseUrl() { return active.getBaseUrl(); }
    public String getModel() { return active.getModel(); }
    public String getApiKey() { return active.getApiKey(); }
    public int getTimeoutSeconds() { return active.getTimeoutSeconds(); }
    public double getTemperature() { return temperature; }
    public int getMaxTokens() { return maxTokens; }
    public int getEvaluationThreads() { return Math.max(1, evaluationThreads); }
}
