# Accountability Partner

The Accountability Partner feature lives inside `com.betterme.rewards` and is surfaced on the **Progress** page (`/rewards#accountability-hub`) with a quick-status card on the **Daily Dashboard** (`/home`).

## Workflow & Lifecycle

1. **Invite**: A signed-in user sends an invitation by exact trimmed email (`POST /api/rewards/partnerships/invite`). Self-invites, duplicate pending invitations in either direction, and invitations involving anyone already in an active partnership are rejected.
2. **Competing invitations**: Users see incoming invitations under **Received invitations** and outgoing invitations under **Sent invitations**. When an invitation is accepted, all other `PENDING` invitations involving either participant are automatically transitioned to `REJECTED` and preserved (never deleted).
3. **Rejection & re-invitation**: Rejected invitations remain stored with `status = REJECTED` and `respondedAt`. Users may send a new invitation later.
4. **Shared daily check-ins & review**: Both partners check in once per calendar day (`POST /api/rewards/partnerships/{partnershipId}/check-in`). Duplicate check-ins on the same day return `409 Conflict`. The shared streak increments by 1 (or resets to 1 if a day was missed) only once both partners have checked in for that day. Partners can **Confirm** or **Question** each other's check-ins (`POST /api/rewards/partnerships/{partnershipId}/check-ins/{checkInId}/review`), sending a notification to the partner. Shared check-ins are completely separate from personal XP check-ins (`XpService.recordDailyCheckIn`) and award no extra XP.
5. **Missed check-in alerts**: `PartnerMissedCheckInScheduler` runs hourly (`20:15`–`23:15` server time) and notifies a partner (once per day) when the other user has not completed today's shared check-in.
6. **Friends leaderboard**: `GET /api/rewards/leaderboard` ranks the authenticated user and accepted friends by total XP, current streak, and name.
7. **History**: Every check-in is stored as an immutable row in `partnership_check_ins`. History is grouped by date descending (`GET /api/rewards/partnerships/{partnershipId}/check-ins?limit=60`). Historical days before `partnership_check_ins` was introduced are never fabricated.
8. **Soft termination**: Either partner can end an active partnership (`DELETE /api/rewards/partnerships/{partnershipId}`). Instead of deleting records, the row is updated to `status = ENDED` with `ended_at` and `ended_by_id`. The partnership's `partnership_progress` summary and all `partnership_check_ins` rows remain preserved and readable by both former partners under **Past partnerships & preserved history**.

## API Endpoints (`/api/rewards`)

All endpoints require authentication (unauthenticated calls redirect to `/`) and mutating requests (`POST`, `DELETE`) require a valid Spring Security CSRF token. Errors return JSON `{ "message": "..." }`.

| Method | Path | Purpose | Key Status Codes |
|---|---|---|---|
| `POST` | `/partnerships/invite` | Send invitation (`{ "recipientEmail": "..." }`, trimmed exact match) | `200`, `400`, `403`, `404`, `409` |
| `GET` | `/partnerships/invitations` | List received `PENDING` invitations (`PartnershipResponse[]`) | `200` |
| `GET` | `/partnerships/sent` | List sent `PENDING` invitations (`SentInvitationResponse[]`) | `200` |
| `POST` | `/partnerships/{invitationId}/respond` | Accept or reject (`{ "accept": true/false }`, `@NotNull`) | `200`, `400`, `403`, `404`, `409` |
| `GET` | `/partnerships/active` | List active partnership (`ActivePartnershipResponse[]`) | `200` |
| `GET` | `/partnerships/past` | List `ENDED` partnerships with final/best streak (`PartnershipSummaryResponse[]`) | `200` |
| `GET` | `/partnerships/{partnershipId}/check-in` | Caller-relative daily status & streak (`SharedCheckInResponse`) for `ACCEPTED`/`ENDED` | `200`, `403`, `404`, `409` |
| `POST` | `/partnerships/{partnershipId}/check-in` | Record today's shared check-in for caller | `200`, `403`, `404`, `409` |
| `GET` | `/partnerships/{partnershipId}/check-ins?limit=60` | Grouped daily check-in history (`limit` clamped `1..180`) | `200`, `403`, `404`, `409` |
| `POST` | `/partnerships/{partnershipId}/check-ins/{checkInId}/review` | Confirm or question partner's check-in (`{ "action": "CONFIRM" \| "QUESTION", "note" }`) | `200`, `400`, `403`, `404`, `409` |
| `GET` | `/leaderboard` | Friends leaderboard ranked by XP and streak | `200` |
| `DELETE` | `/partnerships/{partnershipId}` | Soft-terminate active partnership (`ENDED`) | `204`, `403`, `404`, `409` |

## Database Entities & Constraints

- **`accountability_partnerships`**:
  - `status` (`VARCHAR(20)`): `PENDING`, `ACCEPTED`, `REJECTED`, `ENDED`.
  - `ended_at` (`TIMESTAMP`, nullable): populated on termination.
  - `ended_by_id` (`BIGINT`, nullable FK -> `users.id`): user who ended the partnership.
- **`partnership_progress`**: 1:1 streak summary per partnership (`UNIQUE (partnership_id)`). Preserved on termination.
- **`partnership_check_ins`**: immutable per-user-per-day records.
  - `UNIQUE (partnership_id, user_id, check_in_date)` (`uk_partnership_checkin_user_day`).
  - Index on `(partnership_id, check_in_date)` (`idx_partnership_checkins_partnership_date`).

## Concurrency & Authorization

- Membership (`403 Forbidden`) is verified before partnership status (`409 Conflict`) so unrelated users cannot infer partnership state.
- Invite and accept flows lock both `User` rows in ascending `id` order (`PESSIMISTIC_WRITE`) before locking partnership rows to prevent races and deadlocks.
- Shared check-in and termination lock the partnership row (`findByIdForUpdate`).

## Known Limitations

- **Timezone**: Daily boundaries use `LocalDate.now()` (JVM default timezone), matching `XpService`, `HomeService`, `JournalService`, and schedulers. In UTC-hosted deployments or across partners in different timezones, reset follows the server's clock.
- **Sent invitation cancellation**: Intentionally excluded in Phase 1 (sent invitations are read-only).
- **Exact email casing**: Email lookup uses exact trimmed matching, consistent with `AuthController`.
- **PostgreSQL partial unique indexes**: Hibernate `ddl-auto=update` cannot declare partial unique indexes (`WHERE status = 'ACCEPTED'`). Application-level pessimistic locking enforces the invariant; optional partial indexes can be added manually in PostgreSQL later.
