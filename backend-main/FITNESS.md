# Fitness Tracker

Open `/fitness` from the sidebar. It uses the shared shell and the same dark cards as the Social and Prayer pages.

Java classes live under `com.betterme.fitness`: `controller` (page, JSON API, API errors), `service`
(`FitnessService`, `WgerService`, `WeatherService`, plus pure helpers `WgerCatalog`, `OutdoorAdvisor`,
`WeatherMapper`, `FitnessStatsCalculator`), `repository`, `model`, `dto`.

## Behavior

- **Exercises (wger).** The English exercise library from https://wger.de is downloaded once, kept in memory for
  12 hours, and searched locally (by name, muscle group and equipment, 12 per page). If wger can't be reached the page says
  so and nothing is invented; the last good copy is served if there is one. Exercise data and images are CC-BY-SA
  and the page credits wger.
- **Routines.** Users build routines from wger exercises (sets, reps, rest), or start from a template (full body, upper body,
  lower body and core, cardio) that the server fills with exercises from wger. A saved routine can be started: tap Rest after a
  set to run the countdown, then "Finish and log" to pre-fill a workout. Up to 20 routines of 30 exercises per user;
  names are unique per user, ignoring case.
- **Timer.** Stopwatch, countdown and work/rest intervals, run in the browser from timestamps (so a background tab doesn't drift),
  with short beeps at phase changes. "Log this workout" copies the time into the log form.
- **Log.** Title, date, minutes, optional exercises (sets, reps, kg) and notes. History is newest first, 10 per page, and
  can be deleted. Future dates are refused; dates up to 365 days back are allowed. A workout is 1 minute to 24 hours.
- **Stats.** A 7-day chart of minutes, workouts this week, last 30 days, and a streak (consecutive days with at least one workout,
  an unfinished today doesn't reset it, looked up inside the 30-day window, "30+" at the edge). A day with nothing logged is just
  "nothing logged".
- **Weather suggestion (Open-Meteo).** The city is geocoded, current conditions and the next 6 hours' rain chance are read, and
  `OutdoorAdvisor` says Indoor, Indoor or outdoor, or Outdoor, with the reasons:
  - Indoor if any of: thunderstorm, snow or freezing rain, rain now (>= 0.5 mm or a rain code), rain chance >= 60%,
    feels-like >= 38 or <= -5 C, wind >= 45 km/h.
  - "Either" (outdoors with care) if any of: rain chance 30-59%, feels-like 32-37 or -4..5 C, wind 30-44 km/h, fog, or after dark.
  - Otherwise outdoor.
  The browser can send its location with the "use my location" button; coordinates are used for that one request and never stored.
  Results are cached for 10 minutes. If Open-Meteo is down, the card says so and no suggestion is shown.
- All routines and workouts are read and written for the signed-in user only (found by `authentication.getName()`).

## Routes

| Route | Purpose |
| --- | --- |
| `GET /fitness` | the page |
| `GET /fitness/api/catalog?q=&category=&equipment=&page=` | wger exercises plus filter options |
| `GET /fitness/api/starters`, `GET /fitness/api/starters/{key}` | template list, and a routine draft built from wger |
| `GET /fitness/api/weather?city=` or `?lat=&lon=` | conditions and the indoor/outdoor suggestion |
| `GET/POST /fitness/api/routines`, `DELETE /fitness/api/routines/{id}` | personal routines |
| `GET/POST /fitness/api/workouts`, `DELETE /fitness/api/workouts/{id}` | personal workout log (history is paged) |
| `GET /fitness/api/stats?tz=` | 7-day chart data, totals, streak |

Writes need the CSRF header (the page sends it from the `csrf-token` / `csrf-header` meta tags).

## Database

`spring.jpa.hibernate.ddl-auto=update` adds four tables on the next normal startup: `fitness_workouts`,
`fitness_workout_entries`, `fitness_routines`, `fitness_routine_items`. Routine names are unique per user.
Writes that create routines take a row lock on the user (the same idea as `SocialService.requestFriend`) so two quick saves can't both pass the limit and name checks.

## Configuration (optional, shown with the built-in defaults)

```properties
betterme.fitness.default-city=Dhaka
betterme.fitness.default-zone=Asia/Dhaka
betterme.fitness.wger-base-url=https://wger.de
betterme.fitness.weather-base-url=https://api.open-meteo.com
betterme.fitness.geocoding-base-url=https://geocoding-api.open-meteo.com
```

## Tests

H2 in memory, never Supabase. wger and Open-Meteo are mocked or pointed at a closed port, so no internet is needed:

```powershell
.\mvnw.cmd '-Dtest=Fitness*Test,OutdoorAdvisorTest,Wger*Test,Weather*Test' test
```

They cover the indoor/outdoor rules and their boundaries, stats and streaks, wger parsing, filtering, paging and starter
routines, Open-Meteo parsing, validation, per-user privacy, limits, simultaneous saves, login and CSRF, and the
"service unavailable" paths.
