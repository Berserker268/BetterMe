package com.betterme.challenge;

import com.betterme.user.*;
import com.betterme.rewards.model.*;
import com.betterme.rewards.repository.*;
import com.betterme.social.repository.FriendshipRepository;
import com.betterme.profile.service.ProfileService;
import com.betterme.notification.service.NotificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import static com.betterme.challenge.ChallengeViews.*;

@Service
@Transactional(readOnly = true)
public class ChallengeService {
    public static final int POINTS_PER_CHECK_IN = 10;
    private static final Map<String, String> ICONS = Map.of(
            "SUMMIT", "/images/challenge-badges/summit.png", "FLAME", "/images/challenge-badges/flame.png",
            "COMPASS", "/images/challenge-badges/compass.png", "LAUREL", "/images/challenge-badges/laurel.png",
            "DAWN", "/images/challenge-badges/dawn.png",
            "TROPHY", "bi-trophy-fill", "BOOK", "bi-book-fill", "FITNESS", "bi-lightning-charge-fill", "HABIT", "bi-stars");
    private final ChallengeRepository challenges;
    private final ChallengeMemberRepository members;
    private final ChallengeCheckInRepository checkIns;
    private final ChallengePhotoRepository photos;
    private final UserRepository users;
    private final FriendshipRepository friendships;
    private final BadgeRepository badges;
    private final UserBadgeRepository awards;
    private final ProfileService profiles;
    private final NotificationService notifications;
    private final ApplicationEventPublisher events;
    private final ZoneId zone;

    public ChallengeService(ChallengeRepository challenges, ChallengeMemberRepository members,
                            ChallengeCheckInRepository checkIns, ChallengePhotoRepository photos, UserRepository users,
                            FriendshipRepository friendships, BadgeRepository badges, UserBadgeRepository awards,
                            ProfileService profiles, NotificationService notifications, ApplicationEventPublisher events,
                            @Value("${betterme.challenges.zone:Asia/Dhaka}") String zone) {
        this.challenges = challenges; this.members = members; this.checkIns = checkIns; this.photos = photos; this.users = users;
        this.friendships = friendships; this.badges = badges; this.awards = awards; this.profiles = profiles;
        this.notifications = notifications; this.events = events; this.zone = ZoneId.of(zone);
    }

    LocalDate today() { return LocalDate.now(zone); }
    String timezone() { return zone.getId(); }
    User user(String email) { return users.findByEmail(email).orElseThrow(this::missing); }

    public List<Summary> list(String email) {
        User viewer = user(email);
        return challenges.forUser(viewer.getId(), PageRequest.of(0, 100)).stream()
                .map(c -> summary(c, viewer.getId(), members.findByChallengeIdAndUserId(c.id, viewer.getId()).orElseThrow())).toList();
    }

    @Transactional
    public Detail create(String email, Create input) {
        User creator = user(email);
        if (input.durationDays() != 7 && input.durationDays() != 30) throw bad("Choose a 7-day or 30-day challenge.");
        if (input.startDate().isBefore(today()) || input.startDate().isAfter(today().plusDays(90)))
            throw bad("Choose a start date within the next 90 days.");
        if (!ICONS.containsKey(input.badgeStyle())) throw bad("Choose one of the badge designs.");
        // Validate every invite before persisting the challenge or sending notifications.
        List<User> invitees = friends(creator, input.friendIds());
        GroupChallenge c = new GroupChallenge(); c.creator = creator; c.title = input.title().strip();
        c.description = input.description().strip(); c.startDate = input.startDate(); c.durationDays = input.durationDays();
        Badge badge = new Badge(); String code = "CH_" + UUID.randomUUID().toString().replace("-", "");
        badge.setCode(code); badge.setName(input.badgeName().strip() + " · " + code.substring(3, 11));
        badge.setDescription("Complete every day of " + c.title + " (" + c.durationDays + " days).");
        badge.setIcon(ICONS.get(input.badgeStyle())); badge.setRequirementType("CHALLENGE"); badge.setRequirementValue(c.durationDays);
        c.badge = badges.save(badge); challenges.save(c);
        ChallengeMember owner = new ChallengeMember(); owner.challenge = c; owner.user = creator; owner.status = "ACCEPTED";
        members.save(owner);
        for (User friend : invitees) invite(c, friend);
        changed(c);
        return detail(email, c.id);
    }

    @Transactional
    public void invite(String email, Long id, List<Long> ids) {
        User viewer = user(email); GroupChallenge c = locked(id); membership(c.id, viewer.getId(), true);
        if (!c.creator.getId().equals(viewer.getId())) throw forbidden();
        if (today().isAfter(c.startDate) || c.finished) throw bad("Invitations close after the first challenge day.");
        List<User> invitees = friends(viewer, ids);
        List<ChallengeMember> existing = members.findByChallengeIdOrderById(c.id);
        long added = invitees.stream().filter(u -> existing.stream().noneMatch(m -> m.user.getId().equals(u.getId()))).count();
        if (existing.size() + added > 30) throw bad("A challenge supports up to 30 members, including invitations.");
        for (User friend : invitees) invite(c, friend);
        changed(c);
    }

    private List<User> friends(User creator, List<Long> ids) {
        List<User> result = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(ids)) {
            if (creator.getId().equals(id)) throw bad("You are already part of your challenge.");
            var friendship = friendships.findByLowUserIdAndHighUserId(Math.min(id, creator.getId()), Math.max(id, creator.getId()));
            if (friendship.isEmpty() || !friendship.get().isAccepted()) throw bad("Invite only accepted friends.");
            result.add(users.findById(id).orElseThrow(this::missing));
        }
        return result;
    }

    private void invite(GroupChallenge c, User friend) {
        ChallengeMember member = members.findByChallengeIdAndUserId(c.id, friend.getId()).orElseGet(ChallengeMember::new);
        if (member.id != null && !member.status.equals("DECLINED")) return;
        member.challenge = c; member.user = friend; member.status = "INVITED"; members.save(member);
        alert(friend, c, c.creator.getFullName() + " invited you to “" + c.title + "”.");
    }

    @Transactional
    public void respond(String email, Long id, boolean accept) {
        User viewer = user(email); GroupChallenge c = locked(id); ChallengeMember member = membership(id, viewer.getId(), false);
        if (!member.status.equals("INVITED")) throw conflict("This invitation has already been answered.");
        if (accept && (today().isAfter(c.startDate) || c.finished)) throw conflict("This challenge has already started. Joining is closed.");
        member.status = accept ? "ACCEPTED" : "DECLINED";
        alert(c.creator, c, viewer.getFullName() + (accept ? " joined “" : " declined “") + c.title + "”.");
        changed(c);
    }

    public Detail detail(String email, Long id) {
        User viewer = user(email); GroupChallenge c = challenges.findById(id).orElseThrow(this::missing);
        ChallengeMember membership = membership(id, viewer.getId(), false);
        Summary summary = summary(c, viewer.getId(), membership);
        boolean accepted = membership.status.equals("ACCEPTED");
        List<Member> leaderboard = accepted ? leaderboard(c, viewer.getId()) : List.of();
        List<CheckIn> history = accepted ? checkIns.findByMemberChallengeIdOrderByDateDescCreatedAtDesc(id).stream()
                .map(x -> new CheckIn(x.id, x.member.user.getId(), x.member.user.getFullName(), x.date, x.note,
                        !x.hasPhoto ? null : "/challenges/api/" + id + "/check-ins/" + x.id + "/photo",
                        x.approvedAt != null, x.approvedBy == null ? null : x.approvedBy.getFullName(),
                        x.approvedAt == null && !x.member.user.getId().equals(viewer.getId()))).toList() : List.of();
        return new Detail(summary, leaderboard, history, today(), zone.getId(),
                accepted && summary.phase().equals("ACTIVE") && !summary.checkedInToday(),
                c.creator.getId().equals(viewer.getId()) && !today().isAfter(c.startDate) && !c.finished);
    }

    private Summary summary(GroupChallenge c, Long viewer, ChallengeMember member) {
        int completed = (int) checkIns.countByMemberIdAndApprovedAtIsNotNull(member.id);
        int count = (int) members.findByChallengeIdOrderById(c.id).stream().filter(m -> m.status.equals("ACCEPTED")).count();
        String phase = today().isBefore(c.startDate) ? "UPCOMING" : today().isAfter(c.endDate()) ? "FINISHED" : "ACTIVE";
        return new Summary(c.id, c.title, c.description, c.startDate, c.endDate(), c.durationDays, phase,
                member.status, c.creator.getId().equals(viewer), c.badge.getIcon(), c.badge.getDisplayName(), completed * POINTS_PER_CHECK_IN,
                completed, count, checkIns.existsByMemberIdAndDate(member.id, today()),
                checkIns.existsByMemberIdAndDateAndApprovedAtIsNotNull(member.id, today()));
    }

    private List<Member> leaderboard(GroupChallenge c, Long viewer) {
        var logs = checkIns.findByMemberChallengeIdOrderByDateDescCreatedAtDesc(c.id);
        List<ChallengeMember> accepted = members.findByChallengeIdOrderById(c.id).stream().filter(m -> m.status.equals("ACCEPTED")).toList();
        Map<Long, Set<LocalDate>> dates = new HashMap<>();
        for (var log : logs) if (log.approvedAt != null) dates.computeIfAbsent(log.member.user.getId(), k -> new HashSet<>()).add(log.date);
        List<ChallengeMember> sorted = new ArrayList<>(accepted);
        sorted.sort(Comparator.<ChallengeMember>comparingInt(m -> dates.getOrDefault(m.user.getId(), Set.of()).size()).reversed()
                .thenComparing(m -> m.user.getFullName(), String.CASE_INSENSITIVE_ORDER).thenComparing(m -> m.user.getId()));
        int elapsed = Math.max(1, Math.min(c.durationDays, (int) ChronoUnit.DAYS.between(c.startDate, today()) + 1));
        List<Member> result = new ArrayList<>(); int rank = 0, previous = -1;
        for (int i = 0; i < sorted.size(); i++) {
            var m = sorted.get(i); var days = dates.getOrDefault(m.user.getId(), Set.of()); int count = days.size();
            if (count != previous) rank = i + 1;
            previous = count;
            LocalDate cursor = today().isAfter(c.endDate()) ? c.endDate() : days.contains(today()) ? today() : today().minusDays(1);
            int streak = 0; while (days.contains(cursor)) { streak++; cursor = cursor.minusDays(1); }
            result.add(new Member(m.user.getId(), m.user.getFullName(), profiles.photoUrlFor(m.user.getId()), m.status,
                    rank, count * POINTS_PER_CHECK_IN, count, streak, count * 100 / elapsed,
                    m.user.getId().equals(viewer), days.contains(today())));
        }
        return result;
    }

    @Transactional
    public Detail checkIn(String email, Long id, String note, byte[] photo) {
        User viewer = user(email); GroupChallenge c = locked(id); ChallengeMember member = membership(id, viewer.getId(), true);
        if (today().isBefore(c.startDate) || today().isAfter(c.endDate()) || c.finished) throw conflict("Check-ins are open only during the challenge dates.");
        if (checkIns.existsByMemberIdAndDate(member.id, today())) throw conflict("You have already checked in today.");
        String cleanNote = note == null ? "" : note.strip();
        if (cleanNote.length() < 10 || cleanNote.length() > 500) throw bad("Describe what you completed using 10–500 characters so another member can review it.");
        ChallengeCheckIn log = new ChallengeCheckIn(); log.member = member; log.date = today(); log.note = cleanNote; log.hasPhoto = photo != null;
        checkIns.saveAndFlush(log);
        if (photo != null) {
            ChallengePhoto image = new ChallengePhoto(); image.checkIn = log; image.data = photo; photos.save(image);
        }
        for (var reviewer : members.findByChallengeIdOrderById(id)) {
            if (reviewer.status.equals("ACCEPTED") && !reviewer.user.getId().equals(viewer.getId()))
                alert(reviewer.user, c, viewer.getFullName() + " submitted a check-in for “" + c.title + "”. Review their note and approve it if the task was completed.");
        }
        changed(c);
        return detail(email, id);
    }

    @Transactional
    public Detail approve(String email, Long id, Long checkInId) {
        User reviewer = user(email); GroupChallenge c = locked(id); membership(id, reviewer.getId(), true);
        ChallengeCheckIn log = checkIns.findByIdAndMemberChallengeId(checkInId, id).orElseThrow(this::missing);
        if (log.member.user.getId().equals(reviewer.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot approve your own check-in.");
        if (log.approvedAt != null) throw conflict("This check-in has already been approved.");
        // Review may happen after the challenge ends; only the original dated submission is counted.
        List<Member> before = leaderboard(c, log.member.user.getId());
        log.approvedAt = Instant.now(); log.approvedBy = reviewer; checkIns.saveAndFlush(log);
        ChallengeMember member = log.member; User participant = member.user;
        int current = (int) checkIns.countByMemberIdAndApprovedAtIsNotNull(member.id);
        for (Member other : before) {
            if (!other.currentUser() && current - 1 <= other.completedDays() && current > other.completedDays())
                alert(users.findById(other.id()).orElseThrow(), c, participant.getFullName() + " moved ahead of you in “" + c.title + "”. Submit your check-in to catch up!");
        }
        if (current == c.durationDays) award(c, member);
        alert(participant, c, reviewer.getFullName() + " approved your check-in. You earned 10 challenge points.");
        changed(c);
        return detail(email, id);
    }

    @Transactional
    public void delete(String email, Long id) {
        User viewer = user(email); GroupChallenge c = locked(id); membership(id, viewer.getId(), true);
        if (!c.creator.getId().equals(viewer.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the creator can delete this challenge.");
        var participants = members.findByChallengeIdOrderById(id);
        Set<Long> recipients = new HashSet<>(); for (var m : participants) recipients.add(m.user.getId());
        var logs = checkIns.findByMemberChallengeIdOrderByDateDescCreatedAtDesc(id);
        photos.deleteAllById(logs.stream().filter(x -> x.hasPhoto).map(x -> x.id).toList()); photos.flush();
        checkIns.deleteAll(logs); checkIns.flush();
        members.deleteAll(participants); members.flush(); challenges.delete(c);
        // Award records remain as a history of earned achievements, independent of the deleted challenge.
        events.publishEvent(new Changed(Set.copyOf(recipients), id));
    }

    private void award(GroupChallenge c, ChallengeMember member) {
        if (awards.existsByUserIdAndBadgeId(member.user.getId(), c.badge.getId())) return;
        UserBadge earned = new UserBadge(); earned.setUser(member.user); earned.setBadge(c.badge); awards.save(earned);
        alert(member.user, c, "Every day completed! You earned the “" + c.badge.getDisplayName() + "” badge.");
    }

    public byte[] photo(String email, Long id, Long checkInId) {
        membership(id, user(email).getId(), true);
        ChallengeCheckIn log = checkIns.findByIdAndMemberChallengeId(checkInId, id).orElseThrow(this::missing);
        if (!log.hasPhoto) throw missing();
        return photos.findById(log.id).orElseThrow(this::missing).data;
    }

    @Transactional
    public void daily(Long id) {
        GroupChallenge c = locked(id); if (c.finished || today().isBefore(c.startDate)) return;
        for (ChallengeMember member : members.findByChallengeIdOrderById(id)) {
            if (!member.status.equals("ACCEPTED")) continue;
            if (today().isAfter(c.endDate())) {
                if (checkIns.countByMemberIdAndApprovedAtIsNotNull(member.id) == c.durationDays) award(c, member);
                alert(member.user, c, "“" + c.title + "” has finished. Your final results are ready.");
            } else if (!today().equals(member.lastReminderDate)) {
                member.lastReminderDate = today();
                if (!checkIns.existsByMemberIdAndDate(member.id, today()))
                    alert(member.user, c, "Today's “" + c.title + "” check-in is ready. Submit it for peer approval to earn 10 points.");
            }
        }
        if (today().isAfter(c.endDate())) { c.finished = true; changed(c); }
    }

    private void changed(GroupChallenge c) {
        Set<Long> recipients = new HashSet<>();
        for (var m : members.findByChallengeIdOrderById(c.id)) if (!m.status.equals("DECLINED")) recipients.add(m.user.getId());
        events.publishEvent(new Changed(Set.copyOf(recipients), c.id));
    }
    private void alert(User user, GroupChallenge c, String text) {
        notifications.createNotification(user, "CHALLENGE", text, "/goals?tab=challenges&challenge=" + c.id);
    }
    private GroupChallenge locked(Long id) { return challenges.lock(id).orElseThrow(this::missing); }
    private ChallengeMember membership(Long id, Long user, boolean accepted) {
        var m = members.findByChallengeIdAndUserId(id, user).orElseThrow(this::missing);
        if (m.status.equals("DECLINED") || (accepted && !m.status.equals("ACCEPTED"))) throw missing();
        return m;
    }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Challenge unavailable."); }
    private ResponseStatusException forbidden() { return new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the challenge creator can invite friends."); }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
}
