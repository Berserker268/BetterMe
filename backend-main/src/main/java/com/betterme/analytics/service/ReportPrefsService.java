package com.betterme.analytics.service;

import com.betterme.analytics.model.ReportPreference;
import com.betterme.analytics.repository.ReportPreferenceRepository;
import com.betterme.user.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.LocalDate;

/** Small write operations on a user's weekly-email setting, each in its own transaction. */
@Service
public class ReportPrefsService {
    private final ReportPreferenceRepository prefs;
    private final EntityManager entityManager;

    public ReportPrefsService(ReportPreferenceRepository prefs, EntityManager entityManager) {
        this.prefs = prefs;
        this.entityManager = entityManager;
    }

    /**
     * Finds or creates the row. When emails are switched on, this week is marked as already handled so the first
     * automatic report is the next one, not an immediate one.
     */
    @Transactional
    public ReportPreference upsert(User user, Boolean enabled, String timezone, LocalDate currentWeekStart) {
        entityManager.find(User.class, user.getId(), LockModeType.PESSIMISTIC_WRITE); // so two first-time saves can't both insert
        ReportPreference p = prefs.findByUserId(user.getId()).orElse(null);
        boolean wasEnabled = p != null && p.isEnabled();
        if (p == null) {
            p = new ReportPreference();
            p.setUser(user);
            p.setEnabled(false);
            p.setTimezone(timezone);
        }
        if (timezone != null) p.setTimezone(timezone);
        if (enabled != null) {
            p.setEnabled(enabled);
            if (enabled && !wasEnabled && currentWeekStart != null) p.setLastSentWeekStart(currentWeekStart);
        }
        return prefs.save(p);
    }

    @Transactional
    public boolean claimWeek(Long id, LocalDate week) { return prefs.claimWeek(id, week) == 1; }

    @Transactional
    public void releaseWeek(Long id, LocalDate week, LocalDate previous) { prefs.releaseWeek(id, week, previous); }

    @Transactional
    public boolean claimManualSend(Long id, Instant now, Instant cutoff) { return prefs.claimManualSend(id, now, cutoff) == 1; }
}
