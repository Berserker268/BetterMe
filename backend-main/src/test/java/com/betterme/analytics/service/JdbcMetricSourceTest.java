package com.betterme.analytics.service;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Reads real (in-memory H2) tables the way a connected feature would be read. */
class JdbcMetricSourceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 23);
    private final JdbcDataSource dataSource = new JdbcDataSource();
    private final JdbcTemplate jdbc;

    JdbcMetricSourceTest() {
        dataSource.setURL("jdbc:h2:mem:an_jdbc_source;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("drop table if exists t_workouts");
        jdbc.execute("drop table if exists t_challenges");
        jdbc.execute("create table t_workouts (id bigint auto_increment primary key, user_id bigint not null, performed_on date not null, duration_seconds int not null)");
        jdbc.execute("create table t_challenges (id bigint auto_increment primary key, user_id bigint not null, done_at timestamp not null)");
    }

    private void workout(long user, LocalDate day, int seconds) {
        jdbc.update("insert into t_workouts (user_id, performed_on, duration_seconds) values (?, ?, ?)", user, Date.valueOf(day), seconds);
    }

    private MockEnvironment env(String key, String... pairs) {
        MockEnvironment env = new MockEnvironment();
        for (int i = 0; i < pairs.length; i += 2) env.setProperty("betterme.analytics.sources." + key + "." + pairs[i], pairs[i + 1]);
        return env;
    }

    @Test
    void sumsAValueColumnPerDayAndAppliesTheDivisor() {
        workout(1, DAY, 1800);
        workout(1, DAY, 600);
        workout(1, DAY.plusDays(1), 300);
        workout(1, DAY.minusDays(1), 7777);   // outside the range
        workout(2, DAY, 9999);                // another user
        JdbcMetricSource source = JdbcMetricSource.from("workouts", dataSource,
                env("workouts", "table", "t_workouts", "date-column", "performed_on", "value-column", "duration_seconds", "divisor", "60"), null);
        assertTrue(source.configured());
        Map<LocalDate, Double> values = source.daily(1L, DAY, DAY.plusDays(1));
        assertEquals(2, values.size());
        assertEquals(40.0, values.get(DAY), 0.0001);
        assertEquals(5.0, values.get(DAY.plusDays(1)), 0.0001);
    }

    @Test
    void countsRowsWhenThereIsNoValueColumnAndAcceptsTimestamps() {
        jdbc.update("insert into t_challenges (user_id, done_at) values (?, ?)", 1L, Timestamp.valueOf(LocalDateTime.of(DAY, java.time.LocalTime.of(9, 30))));
        jdbc.update("insert into t_challenges (user_id, done_at) values (?, ?)", 1L, Timestamp.valueOf(LocalDateTime.of(DAY, java.time.LocalTime.of(21, 5))));
        JdbcMetricSource source = JdbcMetricSource.from("challenges", dataSource,
                env("challenges", "table", "t_challenges", "date-column", "done_at"), null);
        Map<LocalDate, Double> values = source.daily(1L, DAY, DAY);
        assertEquals(2.0, values.get(DAY), 0.0001);
    }

    @Test
    void usesTheDefaultsWhenNothingIsSet() {
        workout(1, DAY, 600);
        JdbcMetricSource.Spec defaults = new JdbcMetricSource.Spec("t_workouts", "user_id", "performed_on", "duration_seconds", 60);
        JdbcMetricSource source = JdbcMetricSource.from("workouts", dataSource, new MockEnvironment(), defaults);
        assertEquals(10.0, source.daily(1L, DAY, DAY).get(DAY), 0.0001);
    }

    @Test
    void isNotConfiguredWithoutATable() {
        JdbcMetricSource source = JdbcMetricSource.from("focus", dataSource, new MockEnvironment(), null);
        assertFalse(source.configured());
        assertTrue(source.fallback());
    }

    @Test
    void refusesUnsafeTableOrColumnNames() {
        assertFalse(JdbcMetricSource.from("focus", dataSource,
                env("focus", "table", "t_workouts; drop table users", "date-column", "performed_on"), null).configured());
        assertFalse(JdbcMetricSource.from("focus", dataSource,
                env("focus", "table", "t_workouts", "date-column", "performed_on", "value-column", "1) or (1=1"), null).configured());
        assertFalse(JdbcMetricSource.from("focus", dataSource,
                env("focus", "table", "t_workouts", "user-column", "user_id or 1=1", "date-column", "performed_on"), null).configured());
    }

    @Test
    void aMissingTableMakesTheSourceBackOffInsteadOfBreakingThePage() {
        JdbcMetricSource source = JdbcMetricSource.from("focus", dataSource,
                env("focus", "table", "no_such_table", "date-column", "started_on", "value-column", "minutes"), null);
        assertTrue(source.configured());
        assertTrue(source.available());
        assertThrows(DataAccessException.class, () -> source.daily(1L, DAY, DAY));
        assertFalse(source.available());
    }
}
