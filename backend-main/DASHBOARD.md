# Daily Dashboard (`/home`)

The Daily Dashboard extends the existing `HomeController` / `HomeService` / `home.html` / `home-dashboard.js` / `app.css` implementation — no competing homepage was introduced.

## Data Aggregated by `HomeService.dashboard(email)`

Every query runs inside `@Transactional(readOnly = true)` and is strictly scoped to the authenticated user:

| Section | Source | Notes / Privacy |
|---|---|---|
| Goal progress ring & completed count | `GoalRepository.findByUserId` | Computes average progress, completed count, and top 3 priority goals (nearest deadline first, overdue flagged) in a single query. |
| Better Than Yesterday score & checklist | `XpService`, `JournalEntryRepository`, `WorkoutRepository`, `PrayerLogRepository`, `AccountabilityService` / `SharedCheckInService` | Compares today vs yesterday across 4 daily pillars (`25` pts each, `0–100`), displays delta (`+X vs yesterday`), and lists today's tasks. |
| Streak, Level, Badges & Quick Check-in | `XpService`, `BadgeService` | Reuses personal Rewards totals, displays up to 3 recent badges, and provides a CSRF-protected `Check in (+5 XP)` button calling `POST /api/rewards/check-in`. |
| Your Companion | `VirtualPetService.getPetSnapshot` | Read-only snapshot with inline SVG emblem, mood aura, evolution progress bar, and link to `/pet`. |
| Accountability Partner | `AccountabilityService`, `SharedCheckInService` | Shows active partner, shared streak, dual today status, pending invite counts when unpartnered, and a CSRF-protected quick `Shared check-in` button calling `POST /api/rewards/partnerships/{id}/check-in`. |
| Daily Snapshot | `JournalEntryRepository`, `WorkoutRepository`, `PrayerLogRepository`, `NotificationRepository` | Journal displays **only** `writtenToday` and `totalEntries` (never reads or returns titles, body text, or mood). Fitness shows 7-day workout count and minutes. Prayer shows count logged today. Notifications shows unread count. |
| Recent Activity | `XpTransactionRepository`, `WorkoutRepository`, `PrayerLogRepository` | Latest 4 combined items ordered newest first. |
| Prayer (next prayer) | `home-prayer.js` -> `GET /prayer/api/day` | Loaded asynchronously using saved browser location preferences and browser timezone. |
| Friends Activity | `SocialPostRepository`, `ProfileService` | Latest 2 friend posts from Social. |

## API Endpoints

- `GET /home` — server-rendered Thymeleaf view with `_csrf` meta tags.
- `GET /home/api` — returns `HomeService.Dashboard` JSON, refreshed every 30 seconds while visible and on window focus.

## Design & Accessibility

- Uses BetterMe's existing shell palette (`#0D1215` / `#10171A` / `#141B1F` / `#E8955A` / `#F3EDE8`), `Inter` and `Playfair Display`.
- Responsive grid breakpoints collapse cleanly across desktop, tablet (`<=1100px`), and mobile (`<=700px`).
- All progress indicators include `role="progressbar"` with `aria-valuemin`, `aria-valuemax`, and `aria-valuenow`. Live feedback banners use `role="status"` and `aria-live="polite"`.
