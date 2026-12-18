package com.betterme.analytics.model;

import com.betterme.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** A user's weekly-email setting. No row, or enabled = false, means no automatic emails. */
@Entity
@Table(name = "analytics_report_prefs",
        uniqueConstraints = @UniqueConstraint(name = "uk_analytics_report_pref_user", columnNames = "user_id"))
public class ReportPreference {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id")
    private User user;
    @Column(nullable = false)
    private boolean enabled;
    @Column(nullable = false, length = 64)
    private String timezone;
    /** Monday of the week in which the last automatic report was sent (guards against double sends). */
    @Column(name = "last_sent_week_start")
    private LocalDate lastSentWeekStart;
    @Column(name = "last_manual_sent_at")
    private Instant lastManualSentAt;

    public ReportPreference() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public LocalDate getLastSentWeekStart() { return lastSentWeekStart; }
    public void setLastSentWeekStart(LocalDate lastSentWeekStart) { this.lastSentWeekStart = lastSentWeekStart; }
    public Instant getLastManualSentAt() { return lastManualSentAt; }
}
