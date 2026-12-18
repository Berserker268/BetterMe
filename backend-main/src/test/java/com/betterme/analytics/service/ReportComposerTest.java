package com.betterme.analytics.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.betterme.analytics.dto.AnalyticsViews.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportComposerTest {
    private static final LocalDate WEEK = LocalDate.of(2026, 11, 16); // Monday

    private static Card sum(String key, String label, String unit, double cur, double prev, Double change, Double percent, String dir) {
        return new Card(key, label, unit, false, true, cur, prev, change, percent, dir, null);
    }

    private static Card goals(Double cur, Double prev, Double change) {
        return new Card("goals", "Goal progress", "%", true, true, cur, prev, change, null,
                change == null ? "NONE" : change > 0 ? "UP" : change < 0 ? "DOWN" : "SAME", null);
    }

    private static Card off(String key, String label) {
        return new Card(key, label, "min", false, false, null, null, null, null, "NONE", "hint");
    }

    private static List<Card> cards() {
        return List.of(
                goals(64.0, 58.0, 6.0),
                off("focus", "Focus time"),
                sum("workouts", "Workouts", "min", 95, 60, 35.0, 58.3, "UP"),
                sum("prayers", "Prayers", "prayers", 28, 31, -3.0, -9.7, "DOWN"),
                sum("challenges", "Challenges", "completed", 2, 0, 2.0, null, "UP"));
    }

    private static GoalSummary goalSummary() {
        return new GoalSummary(List.of(
                new GoalItem(1L, "Run a <b>5k</b> & \"win\"", 40, "IN_PROGRESS", null),
                new GoalItem(2L, "Read more", 80, "IN_PROGRESS", null),
                new GoalItem(3L, "Done goal", 100, "COMPLETED", null)), 0, 2, 1, 73.3);
    }

    @Test
    void subjectNamesTheWeek() {
        ReportComposer.Content c = ReportComposer.compose("Alice Rahman", WEEK, cards(), goalSummary(), "https://betterme.test/");
        assertEquals("Your BetterMe week: 16 Nov - 22 Nov", c.subject());
    }

    @Test
    void plainTextHasEveryAreaAndTheLink() {
        String t = ReportComposer.compose("Alice Rahman", WEEK, cards(), goalSummary(), "https://betterme.test/").text();
        assertTrue(t.startsWith("Hi Alice,"));
        assertTrue(t.contains("Goal progress: 64% (+6 points vs the week before)"));
        assertTrue(t.contains("Focus time: not connected yet"));
        assertTrue(t.contains("Workouts: 95 min (last week 60, +58.3%)"));
        assertTrue(t.contains("Prayers: 28 prayers (last week 31, -9.7%)"));
        assertTrue(t.contains("Challenges: 2 completed (last week 0, new this week)"));
        assertTrue(t.contains("Open your full analytics: https://betterme.test/analytics"));
        assertTrue(t.contains("turn this weekly email off"));
    }

    @Test
    void highlightsNameTheBestAndTheLowest() {
        List<String> h = ReportComposer.highlights(cards());
        assertEquals(2, h.size());
        assertEquals("- Biggest improvement: Workouts (+58.3%).", h.get(0));
        assertEquals("- A good place to start next week: Prayers (-9.7%).", h.get(1));
    }

    @Test
    void quietAndSteadyWeeksGetKindWording() {
        List<Card> quiet = List.of(sum("workouts", "Workouts", "min", 0, 0, 0.0, null, "NONE"));
        assertEquals("- A quiet week. One small action on Monday is a good restart.", ReportComposer.highlights(quiet).get(0));
        List<Card> steady = List.of(sum("workouts", "Workouts", "min", 30, 0, 30.0, null, "UP"));
        assertEquals("- A steady week. Small, regular steps add up.", ReportComposer.highlights(steady).get(0));
    }

    @Test
    void theToneNeverShames() {
        ReportComposer.Content c = ReportComposer.compose("Alice", WEEK, cards(), goalSummary(), "https://x.test");
        String all = (c.text() + c.html()).toLowerCase();
        for (String bad : new String[]{"failed", "missed", "behind", "lazy", "disappoint"}) assertFalse(all.contains(bad));
    }

    @Test
    void userTextIsEscapedInTheHtml() {
        ReportComposer.Content c = ReportComposer.compose("<script>alert(1)</script> Bob", WEEK, cards(), goalSummary(), "https://x.test");
        assertFalse(c.html().contains("<script>"));
        assertFalse(c.html().contains("<b>5k"));
        assertTrue(c.html().contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(c.html().contains("Run a &lt;b&gt;5k&lt;/b&gt; &amp; &quot;win&quot;"));
    }

    @Test
    void htmlHasTheTableAndTheLink() {
        String html = ReportComposer.compose("Alice", WEEK, cards(), goalSummary(), "https://betterme.test").html();
        assertTrue(html.contains("<table"));
        assertTrue(html.contains("Not connected yet"));
        assertTrue(html.contains("href=\"https://betterme.test/analytics\""));
        assertTrue(html.contains("+58.3%"));
        assertTrue(html.contains("+6 pts"));
    }

    @Test
    void goalLinesListOpenGoalsOnly() {
        List<String> lines = ReportComposer.goalLines(goalSummary());
        assertEquals("Goals: 3 goals, average progress 73.3%, 1 completed.", lines.get(0));
        assertEquals(3, lines.size());              // summary + the two goals still open
        assertTrue(lines.get(2).contains("Read more"));
        assertEquals(0, ReportComposer.goalLines(new GoalSummary(List.of(), 0, 0, 0, null)).size());
    }

    @Test
    void numbersAndNamesAreFormattedSimply() {
        assertEquals("5", ReportComposer.num(5.0));
        assertEquals("5.5", ReportComposer.num(5.5));
        assertEquals("+2", ReportComposer.signed(2.0));
        assertEquals("-2.5", ReportComposer.signed(-2.5));
        assertEquals("there", ReportComposer.firstName("  "));
        assertEquals("there", ReportComposer.firstName(null));
        assertEquals("Alice", ReportComposer.firstName("Alice Rahman"));
        assertEquals("a&amp;b", ReportComposer.esc("a&b"));
    }
}
