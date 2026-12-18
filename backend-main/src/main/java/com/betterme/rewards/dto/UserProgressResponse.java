
package com.betterme.rewards.dto;
import java.time.LocalDate;
public class UserProgressResponse {

    private Integer totalXp;
    private Integer level;
    private Integer currentStreak;
    private Integer longestStreak;
    private LocalDate lastCheckInDate;

 public UserProgressResponse(
        Integer totalXp,
        Integer level,
        Integer currentStreak,
        Integer longestStreak,
        LocalDate lastCheckInDate) {

        this.totalXp = totalXp;
        this.level = level;
        this.currentStreak = currentStreak;
        this.longestStreak = longestStreak;
        this.lastCheckInDate = lastCheckInDate;
    }

    public Integer getTotalXp() {
        return totalXp;
    }

    public Integer getLevel() {
        return level;
    }

    public Integer getCurrentStreak() {
        return currentStreak;
    }

    public Integer getLongestStreak() {
        return longestStreak;
    }
    public LocalDate getLastCheckInDate() {
    return lastCheckInDate;
}
}
