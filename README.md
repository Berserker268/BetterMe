# BetterMe

BetterMe is a personal growth application built with **Java 21**, **Spring Boot 4.1.2**, **Spring Security**, **Spring Data JPA / Hibernate**, **Thymeleaf**, **JavaScript**, **CSS**, and **PostgreSQL** (Supabase).

## Features & Documentation

- **Authentication & Shell**: Registration, login, password reset, Google OAuth, shared navigation shell, and live notifications.
- **Goals & Daily Reflection Journal**: Goal tracking and private daily reflections integrated with XP rewards.
- **Rewards & Accountability Partner**: XP, levels, badges, daily personal check-ins, invitations, shared daily check-ins, streak history, and soft termination with preserved history — see [backend-main/ACCOUNTABILITY.md](backend-main/ACCOUNTABILITY.md).
- **Virtual Pet (Companion)**: Persistent XP-linked companion with non-punitive evolution stages, custom naming, and daily interactions — see [backend-main/VIRTUAL_PET.md](backend-main/VIRTUAL_PET.md).
- **Daily Dashboard (`/home`)**: Integrated daily overview across goals, journal status (privacy-preserving), rewards, companion, accountability partner, fitness, prayer, notifications, and friends activity — see [backend-main/DASHBOARD.md](backend-main/DASHBOARD.md).
- **Additional Modules**:
  - [backend-main/ANALYTICS.md](backend-main/ANALYTICS.md)
  - [backend-main/FITNESS.md](backend-main/FITNESS.md)
  - [backend-main/PRAYER.md](backend-main/PRAYER.md)
  - [backend-main/SOCIAL.md](backend-main/SOCIAL.md)

## Environment Setup

Copy `backend-main/.env.example` to `backend-main/.env` and configure your PostgreSQL credentials and optional integrations (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `REMEMBER_ME_KEY`, Google OAuth, Brevo SMTP). Never commit `.env` or secrets.

Run the application from `backend-main/`:

```powershell
.\mvnw.cmd spring-boot:run
```

> **Note on schema updates:** `spring.jpa.hibernate.ddl-auto=update` applies additive changes automatically on startup. Back up your PostgreSQL database outside Git before running against an existing database.

## Running Automated Tests

All integration tests use disposable in-memory H2 databases (`MODE=PostgreSQL`) and never touch Supabase/PostgreSQL:

```powershell
cd backend-main
.\mvnw.cmd test "-Dtest=AccountabilityIntegrationTest,VirtualPetIntegrationTest,HomeDashboardIntegrationTest,AnalyticsIntegrationTest,SocialIntegrationTest,PrayerIntegrationTest,FitnessIntegrationTest,*Test"
```

(If running offline in a restricted environment, add `-o "-Daether.syncContext.named.factory=noop"`.)

## Known Limitations

- Daily check-in boundaries for Rewards, Accountability Partner, Virtual Pet, Journal, and Home Dashboard follow `LocalDate.now()` (the server JVM timezone; verified as `Asia/Dhaka` / `UTC+06:00` during development).
- Hibernate `ddl-auto=update` cannot define PostgreSQL partial unique indexes; concurrent invite/accept uniqueness is enforced via ordered `PESSIMISTIC_WRITE` row locks.
- Pre-existing historical days before `partnership_check_ins` existed are not backfilled or fabricated.
