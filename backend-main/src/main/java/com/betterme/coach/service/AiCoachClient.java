package com.betterme.coach.service;

import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.betterme.coach.dto.CoachGoalContext;
import com.betterme.coach.model.CoachPersona;

@Component
public class AiCoachClient {

    private static final Logger log = LoggerFactory.getLogger(AiCoachClient.class);

    private final RestClient restClient;
    private final String serviceToken;

    public AiCoachClient(
            @Value("${app.ai-service.base-url:http://localhost:8000}") String baseUrl,
            @Value("${app.ai-service.token:}") String serviceToken) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(25));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.serviceToken = serviceToken != null ? serviceToken.trim() : "";
    }

    public String requestReply(CoachPersona persona,
                               String message,
                               List<HistoryPayload> history,
                               List<CoachGoalContext> goals) {
        if (serviceToken.isEmpty()) {
            log.warn("AI_SERVICE_TOKEN is not configured; cannot reach AI Coach service.");
            throw new CoachUnavailableException("AI Coach is not configured right now.");
        }

        UpstreamChatRequest payload = new UpstreamChatRequest(
                persona.name(),
                message,
                history,
                goals
        );

        try {
            UpstreamChatResponse response = restClient.post()
                    .uri("/coach/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Service-Token", serviceToken)
                    .body(payload)
                    .retrieve()
                    .body(UpstreamChatResponse.class);

            if (response == null || response.reply() == null || response.reply().isBlank()) {
                throw new CoachUnavailableException("Coach returned an empty response. Please try again.");
            }
            return response.reply().trim();
        } catch (RestClientException ex) {
            log.warn("AI Coach service call failed: {}", ex.getMessage());
            throw new CoachUnavailableException("Your coach is temporarily unavailable. Please try again in a moment.", ex);
        }
    }

    public record HistoryPayload(String role, String content) {
    }

    private record UpstreamChatRequest(
            String persona,
            String message,
            List<HistoryPayload> history,
            List<CoachGoalContext> goals
    ) {
    }

    private record UpstreamChatResponse(String reply) {
    }
}