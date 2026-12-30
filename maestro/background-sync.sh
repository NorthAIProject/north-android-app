#!/usr/bin/env bash
# The health sync with the app closed, on the device where `run.sh <variant> health-background` has just passed: that
# leaves the app signed in, everything allowed, and one sync done.
#
#   maestro/background-sync.sh <debug|minified> [refused]
#
# Ends the app's process, has the seeder write 77 steps, moves the device's clock on by an hour, which is when the work is
# due, and lets the system run it. The server must then hold those steps, and the app must never have been opened. With
# `refused` the background permission is taken away first, and the server must hold what it held.
set -u
variant=${1:?debug or minified}
refused=${2:-}
app=com.fernandocorreia.khepri.$variant
adb=${ADB:-adb}
seeder=com.fernandocorreia.khepri.spike.health.seeder

steps() {
    docker exec "${KHEPRI_DB_CONTAINER:-north-client-pinned-postgres-1}" psql -U north -d north -v ON_ERROR_STOP=1 -tA -c "
        SELECT coalesce(sum(value), 0)::int FROM health_metrics WHERE metric = 'steps' AND source = 'health_connect'
        AND user_id = (SELECT id FROM users WHERE email LIKE '%-health-background.$variant@example.test' ORDER BY created_at DESC LIMIT 1)"
}
job() { "$adb" shell dumpsys jobscheduler | tr -d '\r' | sed -nE "s/.*JOB #u0a[0-9]+\/([0-9]+): .* $app\/androidx\.work.*/\1/p" | head -1; }

before=$(steps)
"$adb" shell input keyevent HOME
if [ "$refused" = refused ]; then
    "$adb" shell pm revoke "$app" android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND
fi
"$adb" shell am start -n "$seeder/.SeederActivity" --es run steps > /dev/null
sleep 4
"$adb" shell input keyevent HOME
sleep 2
"$adb" shell am kill "$app"
[ -z "$("$adb" shell pidof "$app")" ] || { echo "FAIL (the app's process is still there)"; exit 1; }
id=$(job)
[ -n "$id" ] || { echo "FAIL (no work is scheduled)"; exit 1; }
"$adb" logcat -c
now=$("$adb" shell date +%s | tr -d '\r')
"$adb" shell cmd alarm set-time $(((now + 3720) * 1000)) > /dev/null
"$adb" shell cmd jobscheduler run -f "$app" "$id" > /dev/null
after=$before
for _ in $(seq 1 25); do
    after=$(steps)
    [ "$after" != "$before" ] && break
    sleep 1
done
ran=$("$adb" logcat -d | grep -c "Worker result SUCCESS.*HealthSyncWorker")
opened=$("$adb" logcat -d | grep -c "START u0.*$app/")
"$adb" shell cmd alarm set-time $(($(date +%s) * 1000)) > /dev/null
echo "steps on the server: $before, then $after; worker runs that ended: $ran; app opened: $opened"
if [ "$refused" = refused ]; then want=$before; else want=$((before + 77)); fi
[ "$after" = "$want" ] && [ "$opened" = 0 ] && [ "$ran" -ge 1 ] && echo pass || { echo FAIL; exit 1; }
