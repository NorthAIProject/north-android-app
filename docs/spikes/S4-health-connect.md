# S4: Health Connect

- **Date:** started 2026-12-30
- **Device / emulator, Android version:** not run yet
- **Library versions used:** `androidx.health.connect:connect-client` 1.1.0 (the newest stable; 1.2.0 is an alpha), `androidx.work` 2.12.0. Two throwaway apps in `spikes/`, `health-seeder` and `health-reader`.

## Question

A table of iOS metric → Health Connect record → decision, and a working background read. Fallback: foreground-only sync and a shorter backfill.

## What was tried

The plan and its checks are in `docs/plans/phase-4-s4-health-connect.md`.

## Result

**Not run yet.** The table below comes from reading the code and the library, not from a device.

## iOS metric → Health Connect

From what `HealthPayload.swift` sends, not from what the app asks permission for. "Total" and "average" are Health Connect's own, which count a step once when two apps recorded it. "By hand" means there is no built-in figure in 1.1.0: read the records and work it out per day, as `HealthKitSource.swift` does for sleep.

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
| `mindful_minutes` | `MindfulnessSessionRecord`, total | Send where the feature is there |
| `respiratory_rate` | `RespiratoryRateRecord`, average by hand | Send |
| `spo2` | `OxygenSaturationRecord`, average by hand | Send. Already a percentage here; iOS multiplies a fraction |
| `bp_systolic`, `bp_diastolic` | `BloodPressureRecord` | Send each reading at its instant |
| Workout: energy, distance, heart rate, climb | Totals over the session's own time and app | Send |
| Workout: `indoor` | No flag | True for the treadmill and the stationary bike, otherwise left out |
| Workout: `externalId` | The record's id | Send |

iOS also asks to read caffeine and body mass index, and sends neither. Android does not ask for them.

**HRV.** Apple records SDNN, Health Connect RMSSD: two measures in the same unit that cannot be compared. The backend only ever sets HRV against the person's own usual, but it reads by metric and not by source, so one name for both would mix the two scales for anyone who has used an iPhone and an Android phone. Until the backend reads `hrv_rmssd`, HRV sent from Android is stored and not shown.

**Activities** that `HealthActivityMapping.swift` knows and Health Connect has no type for: jump rope, kickboxing, step and water aerobics, horse riding, cross-country skiing (it has one type for all skiing). The other way round, types North has no code for are left out, as on iOS: badminton, squash, rugby, skating and the like.

## Follow-ups

- **Backend, its own pull request:** read `hrv_rmssd` wherever `hrv_sdnn` is read: `internal/day/service.go`, `internal/health/summary.go`, `internal/insights/metric.go`, `internal/stats/service.go`.
