package com.betterme.analytics.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static com.betterme.analytics.dto.AnalyticsViews.*;

/**
 * Builds the weekly email (subject, plain text and HTML) from already-computed numbers. Pure and safe to unit test.
 * Everything that came from a user (names, goal titles) is HTML-escaped. The tone is encouraging: dips are
 * "a place to start", never a failure.
 */
public final class ReportComposer {
    public record Content(String subject, String text, String html) {}

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final int TOP_GOALS = 3;

    private ReportComposer() {}

    public static Content compose(String name, LocalDate weekStart, List<Card> cards, GoalSummary goals, String baseUrl) {
        LocalDate weekEnd = weekStart.plusDays(6);
        String range = SHORT.format(weekStart) + " - " + SHORT.format(weekEnd);
        String subject = "Your BetterMe week: " + range;
        String first = firstName(name);
        String link = trimSlash(baseUrl) + "/profile#insights";
        List<String> lines = new ArrayList<>();
        for (Card c : cards) lines.add(describe(c));
        List<String> highlights = highlights(cards);
        List<String> goalLines = goalLines(goals);

        StringBuilder text = new StringBuilder();
        text.append("Hi ").append(first).append(",\n\n")
                .append("Here is your BetterMe week, ").append(range).append(", compared with the week before.\n\n");
        for (String l : lines) text.append(l).append('\n');
        if (!goalLines.isEmpty()) { text.append('\n'); for (String l : goalLines) text.append(l).append('\n'); }
        text.append('\n');
        for (String h : highlights) text.append(h).append('\n');
        text.append("\nOpen your full analytics: ").append(link).append('\n')
                .append("You can turn this weekly email off on the Analytics page.\n");

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><body style=\"margin:0;background:#f4f1ee;font-family:Arial,Helvetica,sans-serif;color:#1d2a2c\">")
                .append("<div style=\"max-width:620px;margin:0 auto;padding:24px\">")
                .append("<div style=\"background:#ffffff;border-radius:12px;padding:24px\">")
                .append("<p style=\"margin:0 0 4px;font-size:12px;letter-spacing:.12em;text-transform:uppercase;color:#a8693f\">Weekly report</p>")
                .append("<h1 style=\"margin:0 0 12px;font-size:22px\">").append(esc(range)).append("</h1>")
                .append("<p style=\"margin:0 0 16px;line-height:1.5\">Hi ").append(esc(first))
                .append(", here is your week compared with the week before.</p>")
                .append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:14px\">")
                .append("<tr style=\"text-align:left;color:#5b6a6d\"><th style=\"padding:8px 0\">Area</th><th>This week</th><th>Last week</th><th>Change</th></tr>");
        for (Card c : cards) {
            html.append("<tr style=\"border-top:1px solid #e6e1dc\"><td style=\"padding:10px 0\"><b>").append(esc(c.label())).append("</b></td>");
            if (!c.connected()) {
                html.append("<td colspan=\"3\" style=\"color:#5b6a6d\">Not connected yet</td></tr>");
            } else {
                html.append("<td>").append(esc(value(c, c.current()))).append("</td><td>").append(esc(value(c, c.previous())))
                        .append("</td><td style=\"color:").append(color(c)).append("\">").append(esc(changeShort(c))).append("</td></tr>");
            }
        }
        html.append("</table>");
        if (!goalLines.isEmpty()) {
            html.append("<h2 style=\"font-size:16px;margin:20px 0 6px\">Goals</h2><ul style=\"margin:0;padding-left:18px;line-height:1.6\">");
            for (String l : goalLines) html.append("<li>").append(esc(l.startsWith("- ") ? l.substring(2) : l)).append("</li>");
            html.append("</ul>");
        }
        html.append("<h2 style=\"font-size:16px;margin:20px 0 6px\">Highlights</h2><ul style=\"margin:0;padding-left:18px;line-height:1.6\">");
        for (String h : highlights) html.append("<li>").append(esc(h.startsWith("- ") ? h.substring(2) : h)).append("</li>");
        html.append("</ul>")
                .append("<p style=\"margin:24px 0 0\"><a href=\"").append(esc(link))
                .append("\" style=\"background:#cf9d7b;color:#151719;text-decoration:none;padding:10px 18px;border-radius:8px;font-weight:bold;display:inline-block\">Open your analytics</a></p>")
                .append("<p style=\"margin:20px 0 0;font-size:12px;color:#5b6a6d\">You can turn this weekly email off on the Analytics page.</p>")
                .append("</div></div></body></html>");
        return new Content(subject, text.toString(), html.toString());
    }

    // ---------- wording ----------
    static String describe(Card c) {
        if (!c.connected()) return c.label() + ": not connected yet";
        if (c.level()) {
            if (c.current() == null) return c.label() + ": no data yet";
            String base = c.label() + ": " + num(c.current()) + "%";
            return c.change() == null ? base + " (no earlier week to compare yet)"
                    : base + " (" + signed(c.change()) + " points vs the week before)";
        }
        return c.label() + ": " + num(c.current()) + " " + c.unit() + " (last week " + num(c.previous()) + ", " + changeWords(c) + ")";
    }

    static List<String> highlights(List<Card> cards) {
        Card best = null, lowest = null;
        boolean anyActivity = false;
        for (Card c : cards) {
            if (!c.connected() || c.level()) continue;
            if (c.current() != null && c.current() > 0) anyActivity = true;
            if (c.changePercent() == null) continue;
            if (c.changePercent() > 0 && (best == null || c.changePercent() > best.changePercent())) best = c;
            if (c.changePercent() < 0 && (lowest == null || c.changePercent() < lowest.changePercent())) lowest = c;
        }
        List<String> out = new ArrayList<>();
        if (best != null) out.add("- Biggest improvement: " + best.label() + " (" + signed(best.changePercent()) + "%).");
        if (lowest != null) out.add("- A good place to start next week: " + lowest.label() + " (" + signed(lowest.changePercent()) + "%).");
        if (out.isEmpty()) {
            out.add(anyActivity ? "- A steady week. Small, regular steps add up."
                    : "- A quiet week. One small action on Monday is a good restart.");
        }
        return out;
    }

    static List<String> goalLines(GoalSummary g) {
        List<String> out = new ArrayList<>();
        if (g == null || g.goals().isEmpty()) return out;
        out.add("Goals: " + g.goals().size() + (g.goals().size() == 1 ? " goal" : " goals") + ", average progress "
                + num(g.averageProgress() == null ? 0 : g.averageProgress()) + "%, " + g.completed() + " completed.");
        int shown = 0;
        for (GoalItem item : g.goals()) {
            if ("COMPLETED".equals(item.status())) continue;
            out.add("- " + item.title() + ": " + item.progress() + "%");
            if (++shown >= TOP_GOALS) break;
        }
        return out;
    }

    private static String changeWords(Card c) {
        if (c.changePercent() != null) return signed(c.changePercent()) + "%";
        if (c.current() != null && c.current() > 0 && (c.previous() == null || c.previous() == 0)) return "new this week";
        if (c.change() != null && c.change() == 0) return c.current() != null && c.current() == 0 ? "nothing logged either week" : "no change";
        return "no change";
    }

    private static String changeShort(Card c) {
        if (c.level()) return c.change() == null ? "-" : signed(c.change()) + " pts";
        if (c.changePercent() != null) return signed(c.changePercent()) + "%";
        if (c.current() != null && c.current() > 0 && (c.previous() == null || c.previous() == 0)) return "new";
        return "-";
    }

    private static String value(Card c, Double v) {
        if (v == null) return "-";
        return c.level() ? num(v) + "%" : num(v) + " " + c.unit();
    }

    private static String color(Card c) {
        return "UP".equals(c.direction()) ? "#2e7d5b" : "DOWN".equals(c.direction()) ? "#a8693f" : "#5b6a6d";
    }

    // ---------- small helpers ----------
    static String num(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v); }
    static String signed(double v) { return (v > 0 ? "+" : "") + num(v); }

    static String firstName(String full) {
        if (full == null || full.isBlank()) return "there";
        String first = full.strip().split("\\s+")[0];
        return first.length() > 40 ? first.substring(0, 40) : first;
    }

    private static String trimSlash(String url) {
        String u = url == null ? "" : url.strip();
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 16);
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(ch);
            }
        }
        return out.toString();
    }
}
