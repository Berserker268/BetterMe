package com.betterme.analytics.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Reads one metric straight from a table, so a feature can be connected with a few properties instead of code:
 *
 *   betterme.analytics.sources.focus.table=focus_sessions
 *   betterme.analytics.sources.focus.user-column=user_id        (default user_id)
 *   betterme.analytics.sources.focus.date-column=started_at     (a date or timestamp column)
 *   betterme.analytics.sources.focus.value-column=minutes       (leave out to count rows per day)
 *   betterme.analytics.sources.focus.divisor=1                  (e.g. 60 when the column stores seconds)
 *
 * Names are checked against a strict pattern before they go into SQL. If the query fails (for example the table doesn't
 * exist yet) the source backs off for five minutes and the page shows the metric as "not connected yet".
 */
public class JdbcMetricSource implements MetricSource {
    private static final Logger log = LoggerFactory.getLogger(JdbcMetricSource.class);
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,62}");
    private static final Duration BACKOFF = Duration.ofMinutes(5);

    public record Spec(String table, String userColumn, String dateColumn, String valueColumn, double divisor) {}

    private final String key;
    private final JdbcTemplate jdbc;
    private final String sql;
    private final double divisor;
    private volatile Instant retryAfter = Instant.EPOCH;

    JdbcMetricSource(String key, JdbcTemplate jdbc, Spec spec) {
        this.key = key;
        this.jdbc = jdbc;
        if (spec == null) {
            this.sql = null;
            this.divisor = 1;
            return;
        }
        String date = "cast(" + spec.dateColumn() + " as date)";
        String value = spec.valueColumn() == null || spec.valueColumn().isBlank() ? "count(*)" : "sum(" + spec.valueColumn() + ")";
        this.sql = "select " + date + " as d, " + value + " as v from " + spec.table()
                + " where " + spec.userColumn() + " = ? and " + date + " >= ? and " + date + " <= ? group by " + date;
        this.divisor = spec.divisor() > 0 ? spec.divisor() : 1;
    }

    /** Builds a source for {@code key} from properties, using {@code defaults} (may be null) for anything not set. */
    public static JdbcMetricSource from(String key, DataSource dataSource, Environment env, Spec defaults) {
        String prefix = "betterme.analytics.sources." + key + ".";
        String table = env.getProperty(prefix + "table", defaults == null ? "" : defaults.table());
        String user = env.getProperty(prefix + "user-column", defaults == null ? "user_id" : defaults.userColumn());
        String date = env.getProperty(prefix + "date-column", defaults == null ? "" : defaults.dateColumn());
        String valueColumn = env.getProperty(prefix + "value-column", defaults == null ? "" : defaults.valueColumn());
        double divisor = env.getProperty(prefix + "divisor", Double.class, defaults == null ? 1.0 : defaults.divisor());
        Spec spec = null;
        if (!blank(table) && !blank(date) && !blank(user)) {
            if (IDENTIFIER.matcher(table).matches() && IDENTIFIER.matcher(user).matches() && IDENTIFIER.matcher(date).matches()
                    && (blank(valueColumn) || IDENTIFIER.matcher(valueColumn).matches())) {
                spec = new Spec(table, user, date, valueColumn, divisor);
            } else {
                log.warn("Ignoring betterme.analytics.sources.{}.*: table and column names may only contain letters, digits and underscores.", key);
            }
        }
        return new JdbcMetricSource(key, new JdbcTemplate(dataSource), spec);
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    @Override public String key() { return key; }
    @Override public boolean configured() { return sql != null; }
    @Override public boolean available() { return Instant.now().isAfter(retryAfter); }
    @Override public boolean fallback() { return true; }

    @Override
    public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) {
        Map<LocalDate, Double> out = new HashMap<>();
        try {
            jdbc.query(sql, (rs, row) -> {
                LocalDate day = rs.getObject(1, LocalDate.class);
                if (day != null) out.put(day, rs.getDouble(2) / divisor);
                return null;
            }, userId, from, to);
            return out;
        } catch (DataAccessException e) {
            retryAfter = Instant.now().plus(BACKOFF);
            log.info("Analytics source '{}' isn't readable yet ({}). Retrying in {} minutes.", key, e.getMostSpecificCause().getMessage(), BACKOFF.toMinutes());
            throw e;
        }
    }
}
