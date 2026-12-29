# Analytics & Weekly Report

Open **Profile** from the top-right account menu. The weekly overview appears under the profile cards; **Explore your progress** expands the detailed charts, and **Weekly email report** expands the email settings, preview and send controls. `/analytics` redirects to `/profile#insights` for older links. There is no separate Analytics sidebar item.

Java classes live under `com.betterme.analytics`: `controller` (page, JSON API, API errors), `service`
(`AnalyticsService`, `GoalSnapshotService`, `ReportPrefsService`, `WeeklyReportMailer`, `WeeklyReportScheduler`, the metric sources,
and pure helpers `WeeklyComparator` and `ReportComposer`), `repository`, `model`, `dto`.
Charts use Chart.js 4.4.1 (MIT), vendored in `static/js/vendor/` so the page doesn't depend on a CDN.

## What the page shows

- Five cards, one per area: **goal progress, focus time, workouts, prayers, challenges**. Each shows this week so far, the same
  days last week, and the change. Click a card (or a pill) to chart that area.
- **This week vs last week**: bars for Monday to Sunday, with a "View the numbers" table underneath.
- **Trend**: daily values over 14, 30 or 90 days with a 7-day average line.
- **Change vs same days last week**: percent change per area.
- **Progress across goals**: each goal's progress, coloured by status, plus status counts.
- **Weekly report by email**: switch it on or off, preview it, or send last week's report now.

Weeks run Monday to Sunday. A week in progress is compared with the **same days** of last week (3 days done means the first 3 days
of last week), so a half-finished week is never measured against a finished one. A day with nothing logged counts as 0 for
totals and is never described as a failure. When last week had nothing, the percentage is left out ("new this week").

## Where each number comes from

| Area | Source | Unit |
| --- | --- | --- |
| Goal progress | Daily snapshots of the average progress of the user's goals (`analytics_goal_snapshots`) | % (a level: the week is summed up by where it ended; the change is in points) |
| Prayers | `prayer_logs`: prayers marked per day (35 is a full week) | prayers |
| Workouts | `fitness_workouts` (Fitness feature), minutes per day | min |
| Focus time | not connected until configured (see below) | min |
| Challenge check-ins | `challenge_check_ins`, scoped through the user's membership | check-ins |

**Why snapshots for goals?** A goal only stores its current progress, not its history. The page saves today's average on every visit
and a nightly job (23:30) saves it for everyone, so "this week vs last week" for goals builds up from the first day. Before then the
card says there is no earlier week to compare yet.

### Connecting Focus or other sources

A metric that isn't connected shows "Not connected yet" and nothing breaks. Two ways to connect it:

1. **With properties only** (when the feature keeps its data in a table). Example for a focus timer table:
   ```properties
   betterme.analytics.sources.focus.table=focus_sessions
   betterme.analytics.sources.focus.user-column=user_id        # default user_id
   betterme.analytics.sources.focus.date-column=started_at     # a date or timestamp column
   betterme.analytics.sources.focus.value-column=duration_seconds   # leave out to count rows per day
   betterme.analytics.sources.focus.divisor=60                 # e.g. 60 when the column stores seconds (the page shows minutes)
   ```
   Challenges already uses `ChallengeMetricSource` to count daily check-ins. Its Java source takes precedence over `betterme.analytics.sources.challenges.*`.
   The same keys can override Fitness (`...sources.workouts.*`; it defaults to `fitness_workouts`). Table and column names may only
   contain letters, digits and underscores. If the table can't be read (for example it doesn't exist yet) the card shows "not connected"
   and the app retries every five minutes. Timestamps are cut to a date by the database, so they use the database's time zone.
2. **With a few lines of Java.** Add a bean that implements `MetricSource` with the metric's key (`"focus"`, `"challenges"`, ...).
   A hand-written source always replaces the property-driven one for the same key:
   ```java
   @Component
   class FocusMetricSource implements MetricSource {
       public String key() { return "focus"; }
       public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) { /* minutes per day */ }
   }
   ```

## Weekly email

- **Opt-in.** Nothing is sent unless the user switches it on. Switching it on skips the current week, so the first automatic report
  is the next scheduled one.
- Sent every `betterme.analytics.report.day` (default Monday) after `betterme.analytics.report.hour` (default 08:00) in the user's own
  time zone (their browser's, saved when they switch it on). It covers the last finished Monday to Sunday against the week before.
  It is checked hourly, so a missed run is picked up later in the week.
- Each person gets at most one automatic report per week, even with several servers (a database update claims the week; a failed
  send releases the claim so the next hourly run retries).
- "Send last week's report now" sends the same email, at most once every 5 minutes per person.
- Uses the existing mail settings (`MAIL_USERNAME` / `MAIL_PASSWORD`, `app.base-url` for the link). If `MAIL_USERNAME` is empty the page says
  email isn't set up, switching it on is refused, and nothing is attempted. Preview always works.
- The email is HTML with a plain-text part. Everything that came from a user (name, goal titles) is escaped, and the preview runs in a sandboxed iframe.
- To switch off the timers (for example in tests): `betterme.analytics.scheduling.enabled=false`.

## Routes

| Route | Purpose |
| --- | --- |
| `GET /analytics` | redirects to the Profile insights section |
| `GET /analytics/api/overview?range=14\|30\|90&tz=` | cards, week-vs-week series, trends, goals (also saves today's goal snapshot) |
| `GET/PUT /analytics/api/report` | read or change the weekly-email setting (`{enabled, tz}`) |
| `GET /analytics/api/report/preview` | the email as `{subject, text, html}` |
| `POST /analytics/api/report/send` | send last week's report to the signed-in user now |

Everything is for the signed-in user (`authentication.getName()`); writes need the CSRF header.

## Database

`ddl-auto=update` adds two tables on the next normal startup: `analytics_goal_snapshots` (unique per user and day) and
`analytics_report_prefs` (one row per user: enabled, time zone, last sent week). Nothing in existing tables changes.

## Tests

H2 in memory, never Supabase; the mail sender is mocked, so nothing is ever sent:

```powershell
.\mvnw.cmd "-Dtest=Analytics*Test,WeeklyComparatorTest,ReportComposerTest,JdbcMetricSourceTest,MetricSourceSelectionTest" test
```

They cover the week maths (same-days comparison, level vs sum, empty weeks, series), the email wording and escaping, reading
real tables safely, plugging in a hand-written source, goal snapshots, per-user privacy, switching the email on and off, rate limiting,
the once-per-week schedule with retries, and login/CSRF.
