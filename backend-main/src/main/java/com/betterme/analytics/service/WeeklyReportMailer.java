package com.betterme.analytics.service;

import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/** Sends the weekly report as a text + HTML email. Uses the same mail settings as the password-reset email. */
@Service
public class WeeklyReportMailer {
    private final JavaMailSender sender;
    private final String from;

    public WeeklyReportMailer(JavaMailSender sender, @Value("${app.mail.from:}") String from) {
        this.sender = sender;
        this.from = from == null ? "" : from.strip();
    }

    /** No report is attempted until a verified sender address is configured. */
    public boolean configured() { return !from.isBlank(); }

    public void send(String to, ReportComposer.Content content) {
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            if (from.contains("@")) helper.setFrom(from, "BetterMe");
            helper.setSubject(content.subject());
            helper.setText(content.text(), content.html());
            sender.send(message);
        } catch (Exception e) {
            throw new IllegalStateException("Could not send the weekly report: " + e.getMessage(), e);
        }
    }
}
