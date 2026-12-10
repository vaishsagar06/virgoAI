package com.virgoai.pipeline.diagnosis;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Creates issues in Jira Cloud with the REST API v3, using an email and a classic API token. */
@Component
public class JiraClient {

    private final String baseUrl;
    private final RestClient http;

    public JiraClient(@Value("${jira.base-url:}") String baseUrl,
            @Value("${jira.email:}") String email,
            @Value("${jira.api-token:}") String apiToken) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        if (this.baseUrl.isBlank() || email.isBlank() || apiToken.isBlank()) {
            this.http = null;
            return;
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(20));
        String basic = Base64.getEncoder()
                .encodeToString((email + ":" + apiToken).getBytes(StandardCharsets.UTF_8));
        this.http = RestClient.builder()
                .baseUrl(this.baseUrl)
                .requestFactory(factory)
                .defaultHeader("Authorization", "Basic " + basic)
                .defaultHeader("Accept", "application/json")
                .build();
    }

    public boolean configured() {
        return http != null;
    }

    /** Returns the new issue's key, such as OPS-12. */
    @SuppressWarnings("unchecked")
    public String createIssue(Map<String, Object> body) {
        if (http == null) {
            throw new IllegalStateException(
                    "Jira is not configured: set jira.base-url, jira.email and jira.api-token in secrets.properties");
        }
        Map<String, Object> response = http.post()
                .uri("/rest/api/3/issue")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        return response == null ? null : String.valueOf(response.get("key"));
    }

    public String browseUrl(String issueKey) {
        return baseUrl + "/browse/" + issueKey;
    }
}
