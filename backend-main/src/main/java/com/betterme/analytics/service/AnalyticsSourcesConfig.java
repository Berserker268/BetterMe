package com.betterme.analytics.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import javax.sql.DataSource;

/**
 * Config-driven sources for features that keep their data in a table. Workouts defaults to the Fitness feature's table;
 * focus and challenges have no default and stay "not connected" until their properties are set (see ANALYTICS.md).
 */
@Configuration
public class AnalyticsSourcesConfig {
    @Bean
    MetricSource workoutsSource(DataSource dataSource, Environment env) {
        return JdbcMetricSource.from("workouts", dataSource, env,
                new JdbcMetricSource.Spec("fitness_workouts", "user_id", "performed_on", "duration_seconds", 60));
    }

    @Bean
    MetricSource focusSource(DataSource dataSource, Environment env) {
        return JdbcMetricSource.from("focus", dataSource, env, null);
    }

    @Bean
    MetricSource challengesSource(DataSource dataSource, Environment env) {
        return JdbcMetricSource.from("challenges", dataSource, env, null);
    }
}
