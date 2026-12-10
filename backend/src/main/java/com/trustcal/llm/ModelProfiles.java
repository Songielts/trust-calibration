package com.trustcal.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** The list llm.profiles from application.yml, bound by Spring Boot. */
@Component
@ConfigurationProperties(prefix = "llm")
public class ModelProfiles {

    private List<ModelProfile> profiles = new ArrayList<>();

    public List<ModelProfile> getProfiles() { return profiles; }
    public void setProfiles(List<ModelProfile> profiles) { this.profiles = profiles; }
}
