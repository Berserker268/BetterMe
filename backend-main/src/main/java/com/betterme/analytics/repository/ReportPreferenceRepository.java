package com.betterme.analytics.repository;

import com.betterme.analytics.model.ReportPreference;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReportPreferenceRepository extends JpaRepository<ReportPreference, Long> {
    Optional<ReportPreference> findByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    List<ReportPreference> findByEnabledTrue();

    /** Claims this week's automatic send. Returns 1 for exactly one caller, 0 if already claimed. */
    @Modifying
    @Query("update ReportPreference p set p.lastSentWeekStart = :week where p.id = :id and (p.lastSentWeekStart is null or p.lastSentWeekStart < :week)")
    int claimWeek(Long id, LocalDate week);

    /** Undoes a claim after a failed send so the next run can try again. */
    @Modifying
    @Query("update ReportPreference p set p.lastSentWeekStart = :previous where p.id = :id and p.lastSentWeekStart = :week")
    int releaseWeek(Long id, LocalDate week, LocalDate previous);

    /** Rate limit for "send now": returns 1 when allowed (and records it), 0 when sent too recently. */
    @Modifying
    @Query("update ReportPreference p set p.lastManualSentAt = :now where p.id = :id and (p.lastManualSentAt is null or p.lastManualSentAt < :cutoff)")
    int claimManualSend(Long id, Instant now, Instant cutoff);
}
