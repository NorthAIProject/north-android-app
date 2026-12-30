#!/usr/bin/env bash
# What becomes of a workout under way when the system, and not the person, starts the app's process. On the emulator where
# `run.sh <variant> workout-health` has just passed: that leaves a plan's day open and the health sync on.
#
#   maestro/workout-return.sh <debug|minified>
#
# Starts the workout and crashes the app from outside: Android starts the workout's service again, which must bring the
# workout back into the shade by itself. Then restarts the device and has the system run the hourly health sync: that must
# leave the workout alone, and opening the app must bring it back. Takes about two minutes, and leaves the workout open.
set -u
variant=${1:?debug or minified}
app=com.fernandocorreia.khepri.$variant
adb=${ADB:-adb}
maestro=${MAESTRO:-maestro}
space=androidx.work.systemjobscheduler
failed=0

shade() { "$adb" shell dumpsys notification --noredact | grep "NotificationRecord(" | grep -c "pkg=$app"; }
words() { "$adb" shell dumpsys notification --noredact | tr -d '\r' | grep -A40 "NotificationRecord(.*pkg=$app" | grep -c "android.text=.*Set 1 of"; }
process() { "$adb" shell pidof "$app" | tr -d '\r'; }
expect() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected $3, found $2)"; failed=1; fi; }
trap '"$adb" shell cmd alarm set-time $(($(date +%s) * 1000)) > /dev/null' EXIT

MAESTRO_CLI_NO_ANALYTICS=1 "$maestro" test -e APP_ID="$app" "$(dirname "$0")/common/start-workout.yaml" > /dev/null ||
    { echo "FAIL (no workout could be started)"; exit 1; }
"$adb" shell input keyevent HOME
sleep 3
expect "a workout under way is in the shade" "$(words)" 1

before=$(process)
"$adb" shell am crash "$app"
for _ in $(seq 1 20); do
    sleep 2
    after=$(process)
    [ -n "$after" ] && [ "$after" != "$before" ] && [ "$(words)" = 1 ] && break
done
expect "the process is a new one" "$([ -n "$after" ] && [ "$after" != "$before" ] && echo yes)" yes
expect "its service brought the workout back" "$(words)" 1

"$adb" reboot
sleep 5
"$adb" wait-for-device
for _ in $(seq 1 60); do
    [ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break
    sleep 2
done
# WorkManager puts its work back on the system's schedule once the start is over.
for _ in $(seq 1 45); do
    id=$("$adb" shell dumpsys jobscheduler | tr -d '\r' | sed -nE "s/^ *JOB $space:u0a[0-9]+\/([0-9]+): .*@$app\/androidx.*/\1/p" | head -1)
    [ -n "$id" ] && break
    sleep 2
done
expect "the hourly work is back on the schedule" "$([ -n "$id" ] && echo yes)" yes
"$adb" logcat -c
"$adb" shell cmd alarm set-time $((($(date +%s) + 10800) * 1000)) > /dev/null
"$adb" shell cmd jobscheduler run -f -n "$space" "$app" "${id:-none}" > /dev/null
for _ in $(seq 1 20); do
    ran=$("$adb" logcat -d | grep -c "Worker result SUCCESS.*HealthSyncWorker")
    [ "$ran" -ge 1 ] && break
    sleep 1
done
sleep 5
expect "the hourly work ran" "$([ "$ran" -ge 1 ] && echo yes)" yes
expect "it left the workout alone" "$(shade)" 0

"$adb" shell cmd alarm set-time $(($(date +%s) * 1000)) > /dev/null
"$adb" shell am start -n "$app/com.fernandocorreia.khepri.MainActivity" > /dev/null 2>&1
for _ in $(seq 1 20); do
    [ "$(words)" = 1 ] && break
    sleep 1
done
expect "opening the app brings it back" "$(words)" 1
expect "nothing crashed since" "$("$adb" logcat -d | grep -c "FATAL EXCEPTION")" 0
[ "$failed" = 0 ] && echo pass || { echo FAIL; exit 1; }
