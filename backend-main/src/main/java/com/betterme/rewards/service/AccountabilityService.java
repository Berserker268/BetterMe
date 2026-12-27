package com.betterme.rewards.service;

import com.betterme.rewards.dto.ActivePartnershipResponse;
import com.betterme.rewards.dto.PartnershipResponse;
import com.betterme.rewards.dto.PartnershipSummaryResponse;
import com.betterme.rewards.dto.SentInvitationResponse;
import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipProgress;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import com.betterme.rewards.repository.PartnershipProgressRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class AccountabilityService {

    private final AccountabilityPartnershipRepository partnershipRepository;
    private final UserRepository userRepository;
    private final PartnershipProgressRepository partnershipProgressRepository;
    private final EntityManager entityManager;

    public AccountabilityService(
            AccountabilityPartnershipRepository partnershipRepository,
            UserRepository userRepository,
            PartnershipProgressRepository partnershipProgressRepository,
            EntityManager entityManager) {

        this.partnershipRepository = partnershipRepository;
        this.userRepository = userRepository;
        this.partnershipProgressRepository = partnershipProgressRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public void sendInvitation(String requesterEmail, String recipientEmail) {
        String trimmedRecipient = recipientEmail == null ? "" : recipientEmail.trim();
        if (trimmedRecipient.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter your partner's email."
            );
        }

        User requester = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Requester not found.")
                );

        if (requesterEmail.equalsIgnoreCase(trimmedRecipient)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot invite yourself."
            );
        }

        // Exact trimmed email match, consistent with AuthController / UserRepository.
        User recipient = userRepository.findByEmail(trimmedRecipient)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient not found.")
                );

        if (requester.getId().equals(recipient.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot invite yourself."
            );
        }

        // Global lock ordering: lock User rows in ascending id order to prevent deadlocks.
        lockUsersInOrder(requester, recipient);

        boolean pendingForward =
                partnershipRepository.existsByRequesterIdAndRecipientIdAndStatus(
                        requester.getId(), recipient.getId(), PartnershipStatus.PENDING);

        boolean pendingReverse =
                partnershipRepository.existsByRequesterIdAndRecipientIdAndStatus(
                        recipient.getId(), requester.getId(), PartnershipStatus.PENDING);

        if (pendingForward || pendingReverse) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An invitation is already pending between these users."
            );
        }

        if (partnershipRepository.hasAcceptedPartnership(requester.getId())
                || partnershipRepository.hasAcceptedPartnership(recipient.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "One of these users already has an accountability partner."
            );
        }

        AccountabilityPartnership partnership = new AccountabilityPartnership();
        partnership.setRequester(requester);
        partnership.setRecipient(recipient);
        partnership.setStatus(PartnershipStatus.PENDING);

        partnershipRepository.save(partnership);
    }

    @Transactional(readOnly = true)
    public List<PartnershipResponse> getPendingInvitations(String recipientEmail) {
        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
                );

        List<AccountabilityPartnership> invitations =
                partnershipRepository.findByRecipientIdAndStatusOrderByCreatedAtDescIdDesc(
                        recipient.getId(),
                        PartnershipStatus.PENDING
                );

        List<PartnershipResponse> responses = new ArrayList<>();
        for (AccountabilityPartnership invitation : invitations) {
            User requester = invitation.getRequester();
            responses.add(new PartnershipResponse(
                    invitation.getId(),
                    requester.getFullName(),
                    requester.getEmail(),
                    invitation.getCreatedAt()
            ));
        }
        return responses;
    }

    @Transactional
    public void respondToInvitation(
            String recipientEmail,
            Long invitationId,
            boolean accept) {

        User caller = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
                );

        AccountabilityPartnership invitation =
                partnershipRepository.findById(invitationId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found.")
                        );

        if (!invitation.getRecipient().getId().equals(caller.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to respond to this invitation."
            );
        }

        if (accept) {
            // Acquire User locks in ascending id order before locking the partnership row
            // so concurrent accepts/auto-rejections cannot deadlock.
            lockUsersInOrder(invitation.getRequester(), caller);
        }

        entityManager.refresh(invitation, LockModeType.PESSIMISTIC_WRITE);

        if (!invitation.getRecipient().getId().equals(caller.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to respond to this invitation."
            );
        }

        if (invitation.getStatus() != PartnershipStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This invitation has already been processed."
            );
        }

        LocalDateTime now = LocalDateTime.now();

        if (!accept) {
            invitation.setStatus(PartnershipStatus.REJECTED);
            invitation.setRespondedAt(now);
            partnershipRepository.save(invitation);
            return;
        }

        Long requesterId = invitation.getRequester().getId();
        Long recipientId = caller.getId();

        if (partnershipRepository.hasAcceptedPartnership(requesterId)
                || partnershipRepository.hasAcceptedPartnership(recipientId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "One of these users already has an accountability partner."
            );
        }

        invitation.setStatus(PartnershipStatus.ACCEPTED);
        invitation.setRespondedAt(now);
        partnershipRepository.save(invitation);

        // Preserve competing pending invitations by transitioning them to REJECTED.
        List<AccountabilityPartnership> otherPending =
                partnershipRepository.findOtherPendingForUsers(
                        invitation.getId(),
                        List.of(requesterId, recipientId)
                );

        for (AccountabilityPartnership other : otherPending) {
            other.setStatus(PartnershipStatus.REJECTED);
            other.setRespondedAt(now);
        }
        if (!otherPending.isEmpty()) {
            partnershipRepository.saveAll(otherPending);
        }
    }

    @Transactional(readOnly = true)
    public List<ActivePartnershipResponse> getActivePartners(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
                );

        List<AccountabilityPartnership> partnerships =
                partnershipRepository.findByRequesterIdAndStatusOrRecipientIdAndStatus(
                        user.getId(),
                        PartnershipStatus.ACCEPTED,
                        user.getId(),
                        PartnershipStatus.ACCEPTED
                );

        partnerships.sort(Comparator
                .comparing(AccountabilityPartnership::getRespondedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AccountabilityPartnership::getId, Comparator.reverseOrder()));

        List<ActivePartnershipResponse> responses = new ArrayList<>();
        for (AccountabilityPartnership partnership : partnerships) {
            User partner = partnership.getRequester().getId().equals(user.getId())
                    ? partnership.getRecipient()
                    : partnership.getRequester();

            responses.add(new ActivePartnershipResponse(
                    partnership.getId(),
                    partner.getFullName(),
                    partner.getEmail(),
                    partnership.getRespondedAt()
            ));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<SentInvitationResponse> getSentInvitations(String requesterEmail) {
        User requester = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
                );

        List<AccountabilityPartnership> invitations =
                partnershipRepository.findByRequesterIdAndStatusOrderByCreatedAtDescIdDesc(
                        requester.getId(),
                        PartnershipStatus.PENDING
                );

        List<SentInvitationResponse> responses = new ArrayList<>();
        for (AccountabilityPartnership invitation : invitations) {
            User recipient = invitation.getRecipient();
            responses.add(new SentInvitationResponse(
                    invitation.getId(),
                    recipient.getFullName(),
                    recipient.getEmail(),
                    invitation.getStatus().name(),
                    invitation.getCreatedAt()
            ));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<PartnershipSummaryResponse> getPastPartnerships(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
                );

        List<AccountabilityPartnership> endedPartnerships =
                partnershipRepository.findByUserAndStatusOrderByEndedAtDesc(
                        user.getId(),
                        PartnershipStatus.ENDED
                );

        List<PartnershipSummaryResponse> responses = new ArrayList<>();
        for (AccountabilityPartnership partnership : endedPartnerships) {
            User partner = partnership.getRequester().getId().equals(user.getId())
                    ? partnership.getRecipient()
                    : partnership.getRequester();

            PartnershipProgress progress =
                    partnershipProgressRepository.findByPartnershipId(partnership.getId())
                            .orElse(null);

            int currentStreak = progress == null || progress.getCurrentStreak() == null
                    ? 0
                    : progress.getCurrentStreak();
            int longestStreak = progress == null || progress.getLongestStreak() == null
                    ? 0
                    : progress.getLongestStreak();

            boolean endedByCurrentUser = partnership.getEndedBy() != null
                    && partnership.getEndedBy().getId().equals(user.getId());

            responses.add(new PartnershipSummaryResponse(
                    partnership.getId(),
                    partner.getFullName(),
                    partner.getEmail(),
                    partnership.getStatus().name(),
                    partnership.getRespondedAt(),
                    partnership.getEndedAt(),
                    endedByCurrentUser,
                    currentStreak,
                    longestStreak,
                    progress == null ? null : progress.getLastCheckInDate()
            ));
        }
        return responses;
    }

    @Transactional
    public void endPartnership(Long partnershipId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")
                );

        AccountabilityPartnership partnership =
                partnershipRepository.findByIdForUpdate(partnershipId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Partnership not found.")
                        );

        boolean isRequester = partnership.getRequester().getId().equals(user.getId());
        boolean isRecipient = partnership.getRecipient().getId().equals(user.getId());

        if (!isRequester && !isRecipient) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not part of this partnership."
            );
        }

        if (partnership.getStatus() != PartnershipStatus.ACCEPTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only accepted partnerships can be ended."
            );
        }

        // Soft termination preserves partnership_progress and all partnership_check_ins records.
        partnership.setStatus(PartnershipStatus.ENDED);
        partnership.setEndedAt(LocalDateTime.now());
        partnership.setEndedBy(user);
        partnershipRepository.save(partnership);
    }

    private void lockUsersInOrder(User first, User second) {
        User low = first.getId() <= second.getId() ? first : second;
        User high = first.getId() <= second.getId() ? second : first;
        entityManager.lock(low, LockModeType.PESSIMISTIC_WRITE);
        if (!low.getId().equals(high.getId())) {
            entityManager.lock(high, LockModeType.PESSIMISTIC_WRITE);
        }
    }
}
