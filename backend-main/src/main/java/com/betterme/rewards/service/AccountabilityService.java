
package com.betterme.rewards.service;

import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipStatus;
import com.betterme.rewards.repository.AccountabilityPartnershipRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import com.betterme.rewards.dto.PartnershipResponse;
import com.betterme.rewards.dto.ActivePartnershipResponse;
import com.betterme.rewards.repository.PartnershipProgressRepository;
import java.util.List;
import java.util.ArrayList;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountabilityService {

    private final AccountabilityPartnershipRepository partnershipRepository;
    private final UserRepository userRepository;
    private final PartnershipProgressRepository partnershipProgressRepository;
    public AccountabilityService(
            AccountabilityPartnershipRepository partnershipRepository,
            UserRepository userRepository, PartnershipProgressRepository partnershipProgressRepository) {

        this.partnershipRepository = partnershipRepository;
        this.userRepository = userRepository;
        this.partnershipProgressRepository = partnershipProgressRepository;
    }

    @Transactional
    public void sendInvitation(String requesterEmail, String recipientEmail) {

        if (requesterEmail.equalsIgnoreCase(recipientEmail)) {
            throw new IllegalArgumentException(
                    "You cannot invite yourself."
            );
        }

        User requester = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Requester not found.")
                );

        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Recipient not found.")
                );

    boolean pendingForward =
        partnershipRepository.existsByRequesterIdAndRecipientIdAndStatus(
                requester.getId(), recipient.getId(), PartnershipStatus.PENDING);

boolean pendingReverse =
        partnershipRepository.existsByRequesterIdAndRecipientIdAndStatus(
                recipient.getId(), requester.getId(), PartnershipStatus.PENDING);

if (pendingForward || pendingReverse) {
    throw new IllegalArgumentException("An invitation is already pending between these users.");
}

        boolean requesterHasPartner =
        !partnershipRepository.findByRequesterIdAndStatusOrRecipientIdAndStatus(
                requester.getId(), PartnershipStatus.ACCEPTED,
                requester.getId(), PartnershipStatus.ACCEPTED
        ).isEmpty();

boolean recipientHasPartner =
        !partnershipRepository.findByRequesterIdAndStatusOrRecipientIdAndStatus(
                recipient.getId(), PartnershipStatus.ACCEPTED,
                recipient.getId(), PartnershipStatus.ACCEPTED
        ).isEmpty();

if (requesterHasPartner || recipientHasPartner) {
    throw new IllegalArgumentException(
            "One of these users already has an accountability partner."
    );
}
        AccountabilityPartnership partnership =
                new AccountabilityPartnership();

        partnership.setRequester(requester);
        partnership.setRecipient(recipient);
        partnership.setStatus(PartnershipStatus.PENDING);

        partnershipRepository.save(partnership);
    }
    @Transactional(readOnly = true)
public List<PartnershipResponse> getPendingInvitations(
        String recipientEmail) {

    User recipient = userRepository.findByEmail(recipientEmail)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    List<AccountabilityPartnership> invitations =
            partnershipRepository.findByRecipientIdAndStatus(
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

    User recipient = userRepository.findByEmail(recipientEmail)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    AccountabilityPartnership invitation =
            partnershipRepository.findByIdAndRecipientId(
                    invitationId,
                    recipient.getId()
            ).orElseThrow(() ->
                    new IllegalArgumentException("Invitation not found.")
            );

    if (invitation.getStatus() != PartnershipStatus.PENDING) {
        throw new IllegalArgumentException(
                "This invitation has already been processed."
        );
    }

    invitation.setStatus(
            accept
                    ? PartnershipStatus.ACCEPTED
                    : PartnershipStatus.REJECTED
    );

    invitation.setRespondedAt(java.time.LocalDateTime.now());

    partnershipRepository.save(invitation);
}
@Transactional(readOnly = true)
public java.util.List<ActivePartnershipResponse> getActivePartners(
        String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found.")
            );

    java.util.List<AccountabilityPartnership> partnerships =
            partnershipRepository
                    .findByRequesterIdAndStatusOrRecipientIdAndStatus(
                            user.getId(),
                            PartnershipStatus.ACCEPTED,
                            user.getId(),
                            PartnershipStatus.ACCEPTED
                    );

    java.util.List<ActivePartnershipResponse> responses =
            new java.util.ArrayList<>();

    for (AccountabilityPartnership partnership : partnerships) {

        User partner = partnership.getRequester().getId()
                .equals(user.getId())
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
public List<PartnershipResponse> getSentInvitations(String requesterEmail) {

    User requester = userRepository.findByEmail(requesterEmail)
            .orElseThrow(() -> new IllegalArgumentException("User not found."));

    List<AccountabilityPartnership> invitations =
            partnershipRepository.findByRequesterIdAndStatus(
                    requester.getId(), PartnershipStatus.PENDING
            );

    List<PartnershipResponse> responses = new ArrayList<>();

    for (AccountabilityPartnership invitation : invitations) {
        User recipient = invitation.getRecipient();

        responses.add(new PartnershipResponse(
                invitation.getId(),
                recipient.getFullName(),
                recipient.getEmail(),
                invitation.getCreatedAt()
        ));
    }

    return responses;
}
@Transactional
public void endPartnership(Long partnershipId, String email) {

    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("User not found."));

    AccountabilityPartnership partnership =
            partnershipRepository.findById(partnershipId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Partnership not found."));

    boolean isRequester =
            partnership.getRequester().getId().equals(user.getId());

    boolean isRecipient =
            partnership.getRecipient().getId().equals(user.getId());

    if (!isRequester && !isRecipient) {
        throw new IllegalArgumentException(
                "You are not part of this partnership.");
    }

    if (partnership.getStatus() != PartnershipStatus.ACCEPTED) {
        throw new IllegalArgumentException(
                "Only accepted partnerships can be ended.");
    }

    partnershipProgressRepository.deleteByPartnershipId(partnershipId);

    partnershipRepository.delete(partnership);
}
}
