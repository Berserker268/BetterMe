package com.betterme.journal.service;
import com.betterme.rewards.service.XpService;
import com.betterme.journal.dto.JournalEntryForm;
import com.betterme.journal.model.JournalEntry;
import com.betterme.journal.repository.JournalEntryRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class JournalService {

    public static final List<String> MOODS = List.of(
            "Great",
            "Calm",
            "Thoughtful",
            "Tired",
            "Motivated"
    );

    private final JournalEntryRepository journalEntryRepository;
    private final UserRepository userRepository;
    private final XpService xpService;

   public JournalService(
        JournalEntryRepository journalEntryRepository,
        UserRepository userRepository,
        XpService xpService) {

    this.journalEntryRepository = journalEntryRepository;
    this.userRepository = userRepository;
    this.xpService = xpService;
}

    public Optional<JournalEntry> getEntry(String email, LocalDate date) {
        User user = getUser(email);
        return journalEntryRepository.findByUserIdAndEntryDate(user.getId(), date);
    }
    @Transactional
    public JournalEntry saveTodayEntry(String email, JournalEntryForm form) {
        User user = getUser(email);
        LocalDate today = LocalDate.now();
        String text = clean(form.getText());

        if (text.isBlank()) {
            throw new IllegalArgumentException("Reflection text is required");
        }

       Optional<JournalEntry> existingEntry =
        journalEntryRepository.findByUserIdAndEntryDate(
                user.getId(), today
        );

boolean isNewEntry = existingEntry.isEmpty();

JournalEntry entry = existingEntry.orElseGet(JournalEntry::new);

        entry.setUser(user);
        entry.setEntryDate(today);
        entry.setTitle(resolveTitle(form.getTitle()));
        entry.setText(text);
        entry.setMood(resolveMood(form.getMood()));
        entry.setPrivateNote(form.isPrivateNote());

       JournalEntry savedEntry = journalEntryRepository.save(entry);

if (isNewEntry) {
    xpService.awardXp(
            email,
            "JOURNAL_ENTRY",
            "JOURNAL_" + savedEntry.getId(),
            15
    );
}

return savedEntry;
    }

    public Page<JournalEntry> getHistory(String email, LocalDate date, int page) {
        User user = getUser(email);
        var pageable = PageRequest.of(Math.max(0, page), 10, Sort.by("entryDate").descending());
        return date == null
                ? journalEntryRepository.findByUserId(user.getId(), pageable)
                : journalEntryRepository.findByUserIdAndEntryDate(user.getId(), date, pageable);
    }

    @Transactional
    public void deleteEntry(String email, Long entryId) {
        User user = getUser(email);
        JournalEntry entry = journalEntryRepository.findByIdAndUserId(entryId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entry not found"));
        journalEntryRepository.delete(entry);
    }

    public JournalEntryForm toForm(Optional<JournalEntry> entry) {
        JournalEntryForm form = new JournalEntryForm();

        entry.ifPresent(journalEntry -> {
            form.setTitle(journalEntry.getTitle());
            form.setText(journalEntry.getText());
            form.setMood(journalEntry.getMood());
            form.setPrivateNote(journalEntry.isPrivateNote());
        });

        return form;
    }

    private String resolveTitle(String title) {
        String cleanedTitle = clean(title);
        return cleanedTitle.isBlank() ? "Today's Reflection" : cleanedTitle;
    }

    private String resolveMood(String mood) {
        String cleanedMood = clean(mood);
        return MOODS.contains(cleanedMood) ? cleanedMood : "Calm";
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}
