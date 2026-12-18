package com.betterme.fitness.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static com.betterme.fitness.dto.FitnessViews.*;

/**
 * wger exercise library (https://wger.de). The English catalogue is downloaded once, kept in memory for 12 hours
 * and then searched/filtered locally, so browsing is fast and doesn't hit wger on every keystroke.
 * If wger can't be reached, the app says so (and serves the last good copy if it has one).
 */
@Service
public class WgerService {
    private static final Logger log = LoggerFactory.getLogger(WgerService.class);
    private static final Duration CACHE_TTL = Duration.ofHours(12);
    private static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(1);
    private static final int PAGE_LIMIT = 100;
    private static final int MAX_PAGES = 30;
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};

    private record Loaded(List<Exercise> items, Instant expiresAt) {}

    private final RestClient client;
    private final String baseUrl;
    private volatile Loaded cache;
    private volatile Instant retryNotBefore = Instant.EPOCH;

    public WgerService(@Value("${betterme.fitness.wger-base-url:https://wger.de}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.client = RestClient.builder().requestFactory(factory)
                .defaultHeader("User-Agent", "BetterMe/1.0 (student project)").build();
    }

    public Catalog catalog(Long categoryId, Long equipmentId, String q, int page) {
        List<Exercise> all = all();
        if (all == null) {
            return new Catalog(false, "The exercise library is unavailable right now. Try again in a minute.",
                    List.of(), List.of(), List.of(), 0, false, 0);
        }
        return WgerCatalog.query(all, categoryId, equipmentId, q, page);
    }

    public List<StarterInfo> starters() { return WgerCatalog.starters(); }

    /** @return null when the key is unknown or the library is unavailable */
    public Draft starter(String key, int seed) {
        WgerCatalog.Template template = WgerCatalog.template(key);
        List<Exercise> all = all();
        if (template == null || all == null) return null;
        return WgerCatalog.buildStarter(all, template, seed);
    }

    public boolean knowsStarter(String key) { return WgerCatalog.template(key) != null; }

    private List<Exercise> all() {
        Loaded current = cache;
        if (current != null && current.expiresAt().isAfter(Instant.now())) return current.items();
        synchronized (this) {
            current = cache;
            if (current != null && current.expiresAt().isAfter(Instant.now())) return current.items();
            if (Instant.now().isBefore(retryNotBefore)) return current == null ? null : current.items();
            try {
                List<Exercise> fresh = download();
                if (!fresh.isEmpty()) {
                    cache = new Loaded(fresh, Instant.now().plus(CACHE_TTL));
                    return fresh;
                }
            } catch (Exception e) {
                log.warn("wger download failed: {}", e.toString());
            }
            retryNotBefore = Instant.now().plus(RETRY_AFTER_FAILURE);
            return current == null ? null : current.items();
        }
    }

    private List<Exercise> download() {
        List<Exercise> out = new ArrayList<>();
        int offset = 0;
        for (int page = 0; page < MAX_PAGES; page++) {
            Map<String, Object> body = client.get()
                    .uri(baseUrl + "/api/v2/exerciseinfo/?limit=" + PAGE_LIMIT + "&offset=" + offset)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JSON_MAP);
            if (body == null || !(body.get("results") instanceof List<?> results) || results.isEmpty()) break;
            for (Object item : results) {
                if (item instanceof Map<?, ?> raw) {
                    @SuppressWarnings("unchecked") Exercise e = WgerCatalog.parseExercise((Map<String, Object>) raw);
                    if (e != null) out.add(e);
                }
            }
            offset += results.size();
            if (body.get("count") instanceof Number count && offset >= count.intValue()) break;
        }
        return out;
    }
}
