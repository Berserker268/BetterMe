package com.betterme.analytics.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Scheduled for the analytics jobs only. Set betterme.analytics.scheduling.enabled=false to switch them off. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "betterme.analytics.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class AnalyticsSchedulingConfig {
}
