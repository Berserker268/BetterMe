# Group challenges

Challenges are a tab on `/goals?tab=challenges`; personal goals keep their existing forms and behavior.

## Rules

- The creator chooses a 7-day or 30-day duration, a daily task, a start date, and one of five illustrated badge designs.
- Badge artwork uses BetterMe's navy/orange palette: Summit, Resolve, Purpose, Mastery and New Dawn. The creator supplies a custom badge name (up to 60 characters).
- Friends are selected through name search, with selected invitees shown as removable chips. Only accepted friends appear.
- Custom image uploads for badges are deliberately excluded.
- Only accepted friends can be invited. The creator automatically joins; invited friends must accept to participate.
- Joining closes after the first challenge day. Up to 30 members including invitations are supported.
- Each accepted member can submit once per calendar day, with a 10–500 character description and optional photo. Submissions stay pending and earn **zero points** until another accepted member approves them.
- Self-approval is prohibited, including for the creator. Each approved check-in earns **10 challenge points**, separate from global XP. Approval is peer accountability, not automated proof that the real-world work occurred.
- Dates use `betterme.challenges.zone`, default `Asia/Dhaka`. No client-supplied or backdated check-in date is accepted.
- Optional JPEG/PNG evidence is validated, stripped of metadata and re-encoded through the existing social image service. The limit is 2 MB.
- Only accepted challenge members can access evidence. Photos are stored separately from check-in metadata so rankings do not load photo bytes.
- Rankings use total check-in points. Equal points share a rank; the name order within a tie does not break the tie.
- A member earns the challenge badge only after **every day's submission is approved**. Review can occur after the challenge ends, but submissions cannot be backdated.
- Only the creator may delete a challenge, after confirming. Deletion removes its memberships, check-ins, evidence and rankings; previously earned badges remain.

## Live updates and notifications

An authenticated SSE connection at `/challenges/api/events` receives member-scoped invalidation events after transactions commit. The UI refetches rankings and challenge state, preserving unfinished check-in notes/uploads. A 30-second refresh is a fallback while the tab is visible.

The existing `CHALLENGE` notification category handles invitations, acceptance, daily reminders, overtakes, badges and final results. Existing in-app/email preferences remain authoritative. Daily processing runs hourly from 09:00 to 23:00 in the challenge timezone; a persisted per-member date prevents repeat daily reminders. Check-in and daily-processing writes lock the challenge row to prevent duplicate points and awards.

Scheduling requires the application to be running. SSE fanout is in-process, like the existing chat feature; multiple application instances would need a shared event transport.

## Badges and analytics

`/api/rewards/badges` remains an earned-only endpoint. `/api/rewards/badges/catalog` includes locked global badges, their requirements/current progress, and challenge badges visible to the current member. Existing XP/level/streak badge rules are unchanged. Progress's former **Milestones collected** heading is now **Badges**; Profile also shows earned and locked badges.

The analytics `challenges` metric now counts daily challenge check-ins and is labeled accordingly. It does not claim a single check-in is a completed challenge.

## Storage and testing

New tables: `group_challenges`, `challenge_members`, `challenge_check_ins`, `challenge_photos`. Check-ins store approval time and reviewer. Existing check-ins without approval are pending under the new rules; previously awarded badges are preserved. Existing `badges` and `user_badges` store challenge completion badges. Hibernate applies these additive schema changes on the next normal app launch.

Run `mvnw.cmd "-Dtest=ChallengeIntegrationTest" test` for isolated H2 integration checks. Email is mocked and `.env` imports are disabled.

`ChallengeBrowserFixture` starts a disposable preview on port 18083. `src/test/browser/challenges.cjs` checks two-account live behavior, evidence privacy, mobile layout, badge catalog rendering and the existing personal-goal form. Set `PLAYWRIGHT_MODULE` to an installed Playwright module if it is not on Node's normal module path. Fixture accounts and credentials are demonstration-only.
