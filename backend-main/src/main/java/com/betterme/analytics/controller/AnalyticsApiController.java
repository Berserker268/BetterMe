package com.betterme.analytics.controller;

import com.betterme.analytics.service.AnalyticsService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import static com.betterme.analytics.dto.AnalyticsViews.*;

@RestController
@RequestMapping("/analytics/api")
public class AnalyticsApiController {
    private final AnalyticsService analytics;
    public AnalyticsApiController(AnalyticsService analytics) { this.analytics = analytics; }

    public record PrefsInput(Boolean enabled, String tz) {}
    public record SendInput(String tz) {}

    @GetMapping("/overview")
    public Overview overview(Authentication auth,
                             @RequestParam(name = "tz", required = false) String tz,
                             @RequestParam(name = "range", required = false) Integer range) {
        return analytics.overview(auth.getName(), tz, range);
    }

    @GetMapping("/report")
    public ReportPrefs report(Authentication auth, @RequestParam(name = "tz", required = false) String tz) {
        return analytics.prefs(auth.getName(), tz);
    }

    @PutMapping("/report")
    public ReportPrefs updateReport(Authentication auth, @RequestBody PrefsInput input) {
        return analytics.updatePrefs(auth.getName(), input.enabled(), input.tz());
    }

    @GetMapping("/report/preview")
    public ReportPreview preview(Authentication auth, @RequestParam(name = "tz", required = false) String tz) {
        return analytics.preview(auth.getName(), tz);
    }

    @PostMapping("/report/send")
    public Map<String, String> send(Authentication auth, @RequestBody(required = false) SendInput input) {
        return Map.of("message", analytics.sendNow(auth.getName(), input == null ? null : input.tz()));
    }
}
