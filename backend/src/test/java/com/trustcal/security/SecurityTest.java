package com.trustcal.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sign-in and access rules, through the real Spring Security filter chain
 * (whole application with the in-memory H2 database; no MySQL needed).
 */
@SpringBootTest(properties = {
        "study.admin-password=admin-test-password",
        "study.viewer-password=viewer-test-password",
        "security.jwt.secret=test-secret-that-is-at-least-32-bytes-long"
})
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class SecurityTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    private String signIn(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("token").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void participantPagesStayOpenButTheDashboardNeedsAToken() throws Exception {
        mvc.perform(get("/api/study/info")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/tasks")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        for (Map<String, String> attempt : new Map[]{
                Map.of("username", "admin", "password", "wrong"),
                Map.of("username", "nobody", "password", "admin-test-password")}) {
            mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                            .content(json.writeValueAsString(attempt)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Incorrect username or password"));
        }
    }

    @Test
    void adminCanReadAndChangeData() throws Exception {
        String token = signIn("admin", "admin-test-password");
        mvc.perform(get("/api/admin/tasks").header("Authorization", bearer(token))).andExpect(status().isOk());
        mvc.perform(delete("/api/admin/simulated").header("Authorization", bearer(token))).andExpect(status().isOk());
    }

    @Test
    void viewerCanReadButNotChangeData() throws Exception {
        String token = signIn("viewer", "viewer-test-password");
        mvc.perform(get("/api/admin/tasks").header("Authorization", bearer(token))).andExpect(status().isOk());
        mvc.perform(delete("/api/admin/simulated").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void editingTheRoleInsideATokenBreaksItsSignature() throws Exception {
        // A viewer rewrites the token's payload to claim the ADMIN role but cannot re-sign it
        String[] parts = signIn("viewer", "viewer-test-password").split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.replace("VIEWER", "ADMIN").getBytes(StandardCharsets.UTF_8));
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        mvc.perform(delete("/api/admin/simulated").header("Authorization", bearer(forged)))
                .andExpect(status().isUnauthorized());
    }
}
