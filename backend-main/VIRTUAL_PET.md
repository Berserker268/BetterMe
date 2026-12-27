# Virtual Pet (Companion)

The Virtual Pet feature (`com.betterme.pet`) gives every authenticated BetterMe user a persistent companion rendered with lightweight inline SVGs (no external assets or paid dependencies).

- **Page**: `GET /pet` (`templates/pet.html`, `static/js/pet.js`, `static/css/pet.css`)
- **API**: `/api/pet` (`PetApiController`, errors formatted via `PetApiErrors` as `{ "message": "..." }`)
- **Profile & Dashboard integration**: Displayed on `/profile` (`ProfileService.PetCard`) so friends/users can view companion stage and health, and on `/home` (`HomeService.PetSummary`).

## Progression & Evolution Rules

Your companion evolves deterministically using **existing BetterMe total XP** from `XpService`. It does **not** create a second XP economy or award duplicate XP.

| Order | Enum | Display Title | Minimum Total XP | Tagline |
|---|---|---|---|---|
| 0 | `EGG` | Ember Egg | `0` | Warm and waiting to hatch. |
| 1 | `HATCHLING` | Spark Sprout | `50` | Freshly awakened by your first steps. |
| 2 | `COMPANION` | Kindled Kit | `200` | Growing steady alongside your habits. |
| 3 | `GUARDIAN` | Lantern Fox | `500` | Bright, focused, and proud of your consistency. |
| 4 | `ASCENDANT` | Dawn Phoenix | `1000` | Radiant proof of sustained effort. |

### Health & Mood Rules
- **Evolution never regresses**: `highest_stage` is persisted monotonically (`PetStage.max(stored, forXp(totalXp))`) and companions never die.
- **Health (15%–100%)**: Stays high (`90%–100%`) when the user is active (check-in, journal, workout, or pet visit), and declines by `15%` per missed full day (floored at `15%`). Any daily activity or companion interaction restores health immediately.
- **Mood aura**:
  - `THRIVING` ("Thriving"): `health >= 85` and checked in today **and** wrote a journal entry or logged a workout today.
  - `HAPPY` ("Healthy"): `health >= 65` and active today or streak >= 3.
  - `COZY` ("Resting"): `health >= 65` with no activity today yet.
  - `NEEDS_CARE` ("Needs care"): `health < 65` after missed days.
- **Daily interactions (anti-farming)**: Users can pick one interaction per calendar day (`PAT`, `PLAY`, or `ENCOURAGE`). Repeated requests on the same day return `409 Conflict`. Interactions increment `total_interactions` and award **zero** XP.

## API Endpoints (`/api/pet`)

All endpoints require authentication; `PUT` and `POST` require a valid CSRF token.

| Method | Path | Body | Purpose | Status Codes |
|---|---|---|---|---|
| `GET` | `/api/pet` | — | Fetch (or initialize) authenticated user's companion and promote `highestStage` if eligible | `200` |
| `PUT` | `/api/pet/name` | `{ "name": "..." }` (1–30 chars, trimmed/collapsed) | Rename companion | `200`, `400`, `403` |
| `POST` | `/api/pet/interact` | `{ "type": "PAT" \| "PLAY" \| "ENCOURAGE" }` | Record one daily interaction (no XP awarded) | `200`, `400`, `403`, `409` |

## Database Schema

- **`virtual_pets`**:
  - `id` (`BIGSERIAL` PK)
  - `user_id` (`BIGINT`, NOT NULL, `UNIQUE` FK -> `users.id`, constraint `uk_virtual_pet_user`)
  - `name` (`VARCHAR(30)`, NOT NULL, default `'Ember'`)
  - `highest_stage` (`VARCHAR(20)`, NOT NULL, enum string)
  - `total_interactions` (`INTEGER`, NOT NULL, default `0`)
  - `last_interacted_date` (`DATE`, nullable)
  - `last_interaction_type` (`VARCHAR(20)`, nullable)
  - `last_interacted_at` (`TIMESTAMP`, nullable)
  - `created_at` / `updated_at` (`TIMESTAMP`, NOT NULL)

## Security & Concurrency

- Every endpoint resolves the companion strictly from `Authentication.getName()`; there is no user-ID or pet-ID parameter that another user could tamper with.
- First-time pet creation locks the `User` row (`PESSIMISTIC_WRITE`), and mutations lock the `VirtualPet` row (`findByUserIdForUpdate`) so concurrent requests cannot duplicate rows or bypass the daily interaction cap.
- Validation enforces name length and safe character patterns; frontend updates always use `textContent` (never interpolating user input into HTML).
- Daily dashboard calls `VirtualPetService.getPetSnapshot(...)` (read-only) so loading `/home` never performs database writes.
