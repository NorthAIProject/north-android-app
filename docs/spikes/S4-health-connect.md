# S4: Health Connect

- **Date:** 2026-12-30
- **Device / emulator, Android version:** emulators, Android 17 (API 37), Android 14 (API 34, image revision 14 with an early Health Connect, module 340818080, "the early Android 14" below) and Android 9 (API 28, status only). No phone yet.
- **Library versions used:** `androidx.health.connect:connect-client` 1.1.0 (the newest stable; 1.2.0 is an alpha), `androidx.work` 2.12.0. Two throwaway apps in `spikes/`, `health-seeder` and `health-reader`.

## Question

A table of iOS metric → Health Connect record → decision, and a working background read. Fallback: foreground-only sync and a shorter backfill.

## What was tried

The plan and its checks are in `docs/plans/phase-4-s4-health-connect.md`.

## Result

**Pass.** A worker read health data in a process the system had started in the background, and the table is below.

| Check, Android 17 | Without | With |
|---|---|---|
| History permission, data 5, 45 and 80 days old | Only the last 30 days: steps, sleep, workouts and HRV alike. No error, the older days are just missing | All of it |
| Background permission, a periodic worker after Home and `am kill`, process importance 400 | Every read and every changes token refused with a `SecurityException` | All of it, and the token named the one new record |

**Availability.** Android 17: there, with background, history and mindfulness. The early Android 14: there, with none of the three. Google's guide says an update may bring a missing feature. Android 9: `getSdkStatus` is 2, "install or update", and every call throws `IllegalStateException`.

**On the early Android 14 a read in the background does not fail.** The same worker, at importance 400, got 0 steps, 0 nights and 0 HRV readings, and only the workout the app had written itself. With the app in front it got them all. Only the changes token was refused. A sync that believed this would send nothing, move its "last sync" on, and lose those days.

**The system decides when the worker runs.** One job waited more than two minutes with every condition met; the likely reason is that the system runs such jobs together, but the machine was also under heavy load. It was then started through `cmd jobscheduler run -s`, which respects every condition. Another run started by itself on time. After `am kill`, WorkManager took the app for force-stopped and started its own job again; once that left the work without a job, and the system froze the process half way until the app was next opened. An ordinary run may never do this, but a sync has to be safe to stop anywhere and to run twice.

**Days.** For steps:

| Record | `aggregateGroupByPeriod`, local time | `aggregate`, from one midnight on the phone to the next |
|---|---|---|
| The 25-hour day, 00:30 and 23:30 | One day, right | One day, right |
| 05:00 in Tokyo, 20:00 the evening before in Lisbon | The day in Tokyo | The day in Lisbon |

The first goes by the time zone in the record, the second by the phone's. iOS uses the phone's too: every caller of `syncIfEnabled` leaves its calendar at `.current`, though a comment in `HealthPayload.swift` says the account's.

**Totals can be empty although there are records.** On a new Android 17 emulator, with the writer allowed by `adb`, the raw records were all there and every total was empty. Allowing the writer on Health Connect's own screen, and changing nothing else, filled them. The likely reason is Health Connect's list of apps whose data it adds up, which an app joins on that screen; the list itself was not looked at. This hit steps, distance, climb and energy, not heart rate. The early Android 14 added them up with the writer allowed by `adb` alone.

**Totals and the history permission.** On Android 17 totals stop at 30 days without it, like records. On the early Android 14 the totals went back 80 days, while records stopped at 30.

**Changes token.** One per type. It says that something is new, not what the day adds up to. A made-up token comes back as expired, not as an error. With the permission for a type taken away, that type's token is refused and the others work.

**Workouts.** The app's own session reads back with its own package name, so it can be left out of the upload. Saving it twice under the same `clientRecordId` keeps one record. Heart rate, distance, climb and energy added up over a session's time and app are that session's.

**The permission screen** is two screens. The first has "Allow all" and one switch per type. The second asks for past data and background access, both off, and a person can refuse them and keep the rest.

## iOS metric → Health Connect

From what `HealthPayload.swift` sends, not from what the app asks permission for. "Total" and "average" are Health Connect's own, which, by its documentation, count a step once when two apps recorded it; that was not tried. "By hand" means there is no built-in figure in 1.1.0: read the records and work it out per day, as `HealthKitSource.swift` does for sleep.

In the trial only steps, sleep, HRV, workouts, and a workout's heart rate, distance, climb and energy ran on a device. Track H ran every row on Android 17 on 2026-12-30 (`maestro/flows/health-connect.yaml`). One was wrong: 1.1.0 names a total for mindfulness and then throws `Unsupported aggregation type` when Android is asked for it.

| Sent as | Health Connect | Decision |
|---|---|---|
| `steps` | `StepsRecord`, total | Send |
| `active_calories` | `ActiveCaloriesBurnedRecord`, total | Send |
| `resting_heart_rate` | `RestingHeartRateRecord`, average | Send |
| `hrv_sdnn` | `HeartRateVariabilityRmssdRecord`, by hand | Send as **`hrv_rmssd`**, never as `hrv_sdnn`, see below |
| `vo2max` | `Vo2MaxRecord`, average by hand | Send |
| `sleep_asleep` | `SleepSessionRecord`, by hand | Send. Its stages without the time awake, overlaps merged; a session with no stages counts whole. Keyed by the day the night ends |
| `sleep_deep`, `_rem`, `_core`, `_awake` | The session's stages | Send. Light is `core`; awake and awake in bed are `awake`; the rest is left out. The app with the most staged time wins the night |
| `exercise_minutes` | None in 1.1.0 | Drop. 1.2.0 adds `ActivityIntensityRecord`: look again when it is stable |
| `stand_hours`, `time_in_daylight`, `walking_hr_avg` | None | Drop |
| `dietary_water` | `HydrationRecord`, total | Send |
| `dietary_energy`, `_protein`, `_carbs`, `_fat` | `NutritionRecord`, totals | Send. The app writes none, so there is nothing of its own to leave out |
| `dietary_vitamin_a`, `_c`, `_d` | `NutritionRecord`, totals | Send |
| `body_mass` | `WeightRecord`, by hand | Send the day's last. The built-in figures are average, lowest and highest |
| `distance_walking_running` | `DistanceRecord`, total | Send, **less** the distance of sessions on a bike, in water and the like. Health Connect keeps one distance for every sport |
| `flights_climbed` | `FloorsClimbedRecord`, total | Send |
| `mindful_minutes` | `MindfulnessSessionRecord`, by hand | Send where the feature is there. Overlaps merged, on the day a session began |
| `respiratory_rate` | `RespiratoryRateRecord`, average by hand | Send |
| `spo2` | `OxygenSaturationRecord`, average by hand | Send. Already a percentage here; iOS multiplies a fraction |
| `bp_systolic`, `bp_diastolic` | `BloodPressureRecord` | Send each reading at its instant |
| Workout: energy, distance, heart rate, climb | Totals over the session's own time and app | Send |
| Workout: `indoor` | No flag | True for the treadmill and the stationary bike, otherwise left out |
| Workout: `externalId` | The record's id | Send |

iOS also asks to read caffeine and body mass index, and sends neither. Android does not ask for them.

**HRV.** Apple records SDNN, Health Connect RMSSD: two measures in the same unit that cannot be compared. The backend only ever sets HRV against the person's own usual, but it reads by metric and not by source, so one name for both would mix the two scales for anyone who has used an iPhone and an Android phone. The backend reads both since `north-client` #205 and never mixes them: after a change of phone, a chart shows the new phone's days only, and there is no usual until it has enough of them.

**Activities** that `HealthActivityMapping.swift` knows and Health Connect has no type for: jump rope, kickboxing, step and water aerobics, horse riding, cross-country skiing (it has one type for all skiing). The other way round, types North has no code for are left out, as on iOS: badminton, squash, rugby, skating and the like.

## Decision

1. **Library:** `connect-client` 1.1.0, with Guava raised, see below.
2. **Sync** reads the window again and sends whole days, as iOS does: 30 days first, then from two days before the last sync. A changes token only answers "is there anything new?", so that a background run with nothing new stops there. An expired token means "yes".
3. **A day** runs from midnight to midnight on the phone, with `aggregate` between the two instants, never `aggregateGroupByPeriod`.
4. **Background:** a periodic worker that checks, on every run, that the feature is there and the permission given, and does nothing otherwise: an empty answer in the background proves nothing. Without them the app syncs when it is opened. The app never promises a time.
5. **90 days** only with the history permission. Without it the backfill is 30 days, and no error says so: the app asks `getGrantedPermissions`.
6. **Refused types** are left out of a request before it is sent. A read of one refused type throws; a request for several totals with one of them refused was not tried.
7. **No total although there are records:** open question for Track H, whether to add the records up by hand or to point to Health Connect's settings.
8. **Android 13 and below** without the Health Connect app: the row offers to install it.

## Not tested

- Android 9 to 13 with the Health Connect app from the Play Store. Needs a phone.
- What a real watch or phone writes, a long run in the background, and phone makers' battery savers.
- Health Connect's limits on calls. A day at a time is one call per day, so a 90-day backfill makes 90; the documentation says background limits are stricter and gives no numbers.
- Play's health declaration.

## Follow-ups

- **Backend, its own pull request (done, `north-client` #205):** read `hrv_rmssd` wherever `hrv_sdnn` is read: `internal/day/service.go`, `internal/health/summary.go`, `internal/insights/metric.go`, `internal/stats/service.go`.
- **Before Track H adds the library to the app:** it asks for Guava 31.1, which has known vulnerabilities (the dependency checker rates the worst one 8.2). The trial apps build and run with 33.8.0 forced. With that, no package the reader app resolves to has a known vulnerability. The checker also names CVE-2026-135284 (8.1) below 1.1.0; it is in none of them, so it can only sit in an older version that is replaced. Ask again with the app's own list.
- **Track H:** the health permissions, `health-reader`'s `VIEW_PERMISSION_USAGE` alias (from Android 14 the request is refused without it) and a privacy policy page behind it.
