#!/bin/bash
# Runs flows on the emulator against the local backend, each on a new throwaway account:
#
#   maestro/run.sh <debug|minified> <flow>...        e.g. maestro/run.sh minified daily-loop my-day
#
# Only the two local builds are accepted. Both point at 10.0.2.2:8090 (or KHEPRI_API_PORT); a flow signs in, files check-ins
# and answers the AI question, so it must never run against the release build, which talks to production.
# Prints one line per flow and exits non-zero if any flow failed, logged a StrictMode violation, a crash
# or an ANR, or (for the flows that kill the app) did not start a second process.
set -u
cd "$(dirname "$0")/.." || exit 2

variant=${1:-}
shift || true
case $variant in
debug | minified) ;;
*)
    echo "refused: '$variant' is not a local build; use debug or minified" >&2
    exit 2
    ;;
esac
[ $# -gt 0 ] || {
    echo "usage: maestro/run.sh <debug|minified> <flow>..." >&2
    exit 2
}

app=com.fernandocorreia.khepri.$variant
adb=${ADB:-adb}
maestro=${MAESTRO:-maestro}
out=${MAESTRO_OUT:-build/maestro}
"$adb" shell pm path "$app" > /dev/null 2>&1 || {
    echo "refused: $app is not installed on the device" >&2
    exit 2
}
# With both builds installed, a khepri:// link opens the app chooser and the flow stalls on it.
other=com.fernandocorreia.khepri.$([ "$variant" = debug ] && echo minified || echo debug)
"$adb" shell pm path "$other" > /dev/null 2>&1 && {
    echo "refused: $other is installed too, so khepri:// links open a chooser; uninstall it first" >&2
    exit 2
}
# Maestro picks its own device and prefers a booted iOS simulator, where it hangs; pin it to adb's.
serial=${ANDROID_SERIAL:-$("$adb" get-serialno)}
sdk=$("$adb" shell getprop ro.build.version.sdk | tr -d '\r')

secrets=$(mktemp -d)
trap 'rm -rf "$secrets"' EXIT
mkdir -p "$out"
run=$(date +%s)
failed=0

# Has MediaStore list the files pushed. Android 9 has no scan_volume: it answers the call with an error and exit code 0.
index() {
    if [ "$sdk" -ge 29 ]; then
        "$adb" shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
        return
    fi
    for file in "$@"; do
        "$adb" shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file://$file" > /dev/null || return 1
    done
    for _ in $(seq 1 20); do
        "$adb" shell content query --uri content://media/external/file --projection _data |
            tr -d '\r' | grep -q "/${file#/sdcard/}$" && return
        sleep 0.5
    done
    return 1
}

# What the server holds of an account after a health flow, against the fixture of that name: source, name, value, unit and
# the hours from yesterday's midnight on the device to its start. health-connect: the seeder's one day, so nothing is
# there twice after four syncs, and all of it is still there after Stop Syncing. health-connect-delete: the workouts,
# which stay as on the iPhone, and what an iPhone had sent (--history). fitness-health-connect: nothing.
health() {
    case $1 in
    onboarding-health | health-background) fixture=health-connect ;;
    *) fixture=$1 ;;
    esac
    rows="$out/$variant-$1.rows"
    zone=$("$adb" shell getprop persist.sys.timezone | tr -d '\r')
    docker exec "${KHEPRI_DB_CONTAINER:-north-client-pinned-postgres-1}" psql -U north -d north -v ON_ERROR_STOP=1 -tA -F ' ' -c "
        WITH sent AS (
            SELECT user_id, source, metric AS name, value, unit, started_at FROM health_metrics
            UNION ALL
            SELECT user_id, source, activity_code, distance_m / 1000, 'workout', started_at FROM activity_sessions
        )
        SELECT source, name, round(value::numeric, 1), unit,
            round(extract(epoch FROM started_at - (date_trunc('day', now() AT TIME ZONE '$zone') - interval '1 day')
                AT TIME ZONE '$zone') / 3600, 1) AS hours
        FROM sent WHERE user_id = (SELECT id FROM users WHERE email = '$2') ORDER BY 1, 2, 5" > "$rows" || return 1
    diff "maestro/fixtures/$fixture.txt" "$rows"
}

# How many sessions the server holds of an account, and how many of them came through Health Connect.
sessions() {
    docker exec "${KHEPRI_DB_CONTAINER:-north-client-pinned-postgres-1}" psql -U north -d north -v ON_ERROR_STOP=1 -tA -F ' ' -c "
        SELECT count(*), count(*) FILTER (WHERE source = 'health_connect') FROM activity_sessions
        WHERE user_id = (SELECT id FROM users WHERE email = '$1')"
}

for flow in "$@"; do
    case $flow in
    daily-loop) seed=(--past-days 6 --briefing) ;;
    my-day) seed=(--consented --past-days 1) ;;
    ai-consent) seed=() ;;
    ai-off) seed=(--declined) ;;
    memories) seed=(--consented --memories) ;;
    decisions) seed=(--consented --decision) ;;
    training | workout | workout-health | reminder | widgets) seed=(--consented --plan --biometrics) ;;
    insights) seed=(--consented --history 14 --past-days 6 --checked-in --plan --biometrics) ;;
    horizon) seed=(--consented --history 25 --lifts 10 --plan) ;;
    progress-check) seed=(--consented --progress-check) ;;
    reports) seed=(--consented --reports) ;;
    weekly-review) seed=(--consented --reports --goals) ;;
    recap) seed=(--consented --history 14 --past-days 4 --checked-in --private) ;;
    nutrition | meal-import) seed=(--consented --biometrics) ;;
    check-ins) seed=(--consented --past-days 2 --inbox) ;;
    nudges) seed=(--consented --nudges) ;;
    daily-post) seed=(--consented --daily-post) ;;
    awards) seed=(--consented --plan --biometrics --friend --unseen-award) ;;
    friends) seed=(--consented --social) ;;
    crews) seed=(--consented --crew --links) ;;
    crew-chat) seed=(--consented --chat) ;;
    waiting-links | waiting-link-consent) seed=(--links) ;;
    first-week) seed=(--consented --first-week 7) ;;
    today-cards) seed=(--consented --plan --missed-session --low-morning --news --goals) ;;
    body | fitness) seed=(--consented --biometrics) ;;
    health-connect-delete) seed=(--consented --history 3) ;;
    onboarding | onboarding-resume | onboarding-health) seed=(--not-onboarded --consented) ;;
    *) seed=(--consented) ;;
    esac
    # Flows that kill the app must see it start again, or they passed on a warm app.
    case $flow in
    check-in-draft | crew-chat | offline-today | onboarding-resume | settings | language | waiting-links | workout) starts=2 ;;
    training | awards) starts=3 ;;
    *) starts=1 ;;
    esac
    [ -f "maestro/flows/$flow.yaml" ] || {
        echo "$flow: no such flow"
        failed=1
        continue
    }
    email="r$run-$flow.$variant@example.test"
    if ! python3 maestro/new-account.py "$email" "$secrets/$flow" ${seed[@]+"${seed[@]}"} > /dev/null; then
        echo "$flow ($variant): seeding the account failed"
        failed=1
        continue
    fi
    if [ "$flow" = coach-attach ]; then
        # The pickers list what MediaStore knows: push the files, date them now, and index them.
        "$adb" push maestro/fixtures/khepri-attach-notes.txt /sdcard/Download/ > /dev/null &&
            { [ "$sdk" -ge 33 ] || "$adb" push maestro/fixtures/khepri-attach-photo.jpg /sdcard/Download/ > /dev/null; } &&
            { [ "$sdk" -ge 33 ] || "$adb" shell touch /sdcard/Download/khepri-attach-photo.jpg; } &&
            "$adb" push maestro/fixtures/khepri-attach-photo.jpg /sdcard/Pictures/ > /dev/null &&
            "$adb" shell "head -c 9000000 /dev/zero > /sdcard/Download/khepri-attach-large.pdf" &&
            "$adb" shell touch /sdcard/Download/khepri-attach-notes.txt /sdcard/Pictures/khepri-attach-photo.jpg &&
            index /sdcard/Download/khepri-attach-notes.txt /sdcard/Download/khepri-attach-large.pdf \
                /sdcard/Download/khepri-attach-photo.jpg /sdcard/Pictures/khepri-attach-photo.jpg || {
            echo "$flow ($variant): pushing the files failed"
            failed=1
            continue
        }
    fi
    if [ "$flow" = progress-check ]; then
        # The backend signs photo links for its own storage address, which the app then opens on the device.
        "$adb" reverse tcp:9100 tcp:9100 > /dev/null &&
            "$adb" push maestro/fixtures/khepri-attach-photo.jpg /sdcard/Pictures/ > /dev/null &&
            "$adb" shell touch /sdcard/Pictures/khepri-attach-photo.jpg &&
            { [ "$sdk" -ge 33 ] || "$adb" push maestro/fixtures/khepri-attach-photo.jpg /sdcard/Download/ > /dev/null; } &&
            { [ "$sdk" -ge 33 ] || "$adb" shell touch /sdcard/Download/khepri-attach-photo.jpg; } &&
            index /sdcard/Download/khepri-attach-photo.jpg /sdcard/Pictures/khepri-attach-photo.jpg || {
            echo "$flow ($variant): pushing the photo failed"
            failed=1
            continue
        }
    fi
    [ "$flow" = export ] && "$adb" shell "rm -f /sdcard/Download/khepri-export*.zip"
    if [ "$flow" = plan-import ]; then
        "$adb" push maestro/fixtures/khepri-import-plan.csv /sdcard/Download/ > /dev/null &&
            "$adb" shell touch /sdcard/Download/khepri-import-plan.csv &&
            index /sdcard/Download/khepri-import-plan.csv || {
            echo "$flow ($variant): pushing the file failed"
            failed=1
            continue
        }
    fi
    if [ "$flow" = meal-import ]; then
        "$adb" push maestro/fixtures/khepri-import-meals.csv /sdcard/Download/ > /dev/null &&
            "$adb" shell touch /sdcard/Download/khepri-import-meals.csv &&
            index /sdcard/Download/khepri-import-meals.csv || {
            echo "$flow ($variant): pushing the file failed"
            failed=1
            continue
        }
    fi
    if [ "$flow" = knowledge ]; then
        "$adb" push maestro/fixtures/khepri-knee-plan.md /sdcard/Download/ > /dev/null &&
            "$adb" shell touch /sdcard/Download/khepri-knee-plan.md &&
            index /sdcard/Download/khepri-knee-plan.md || {
            echo "$flow ($variant): pushing the file failed"
            failed=1
            continue
        }
    fi
    # A flow that failed in the notification shade leaves it open, over the next one.
    "$adb" shell cmd statusbar collapse
    "$adb" logcat -c
    MAESTRO_CLI_NO_ANALYTICS=1 "$maestro" --device "$serial" test \
        -e APP_ID="$app" -e SDK="$sdk" -e EMAIL="$email" -e PASSWORD="$(cat "$secrets/$flow")" \
        -e INVITE="$(cat "$secrets/$flow.invite" 2> /dev/null)" \
        -e CREW="$(cat "$secrets/$flow.crew" 2> /dev/null)" \
        -e CHAT_URL="$(cat "$secrets/$flow.chat" 2> /dev/null)" \
        -e CHAT_TOKEN="$(cat "$secrets/$flow.chat-token" 2> /dev/null)" \
        -e DECISION="$(cat "$secrets/$flow.decision" 2> /dev/null)" \
        --test-output-dir "$out/$variant-$flow" \
        "maestro/flows/$flow.yaml" > "$out/$variant-$flow.log" 2>&1
    code=$?
    "$adb" logcat -d > "$out/$variant-$flow.logcat"
    # StrictMode speaks for every process on the device: only the app's own count.
    pids=$(sed -nE "s/.*Start proc ([0-9]+):$app\/.*/\1/p" "$out/$variant-$flow.logcat" | paste -sd '|' -)
    bad=$(awk -v pids="^(${pids:-none})\$" '
        /ANR in com\.fernandocorreia/ || ($3 ~ pids && /StrictMode[: ]|FATAL EXCEPTION/) { n++ }
        END { print n + 0 }' "$out/$variant-$flow.logcat")
    started=$(grep -cE "Start proc [0-9]+:$app/" "$out/$variant-$flow.logcat")
    verdict=pass
    # The last one wins: a flow that stops early also starts the app too few times, which is not the reason it failed.
    [ "$started" -ge "$starts" ] || verdict="FAIL (the app started $started times, expected $starts or more)"
    [ "$code" -eq 0 ] || verdict="FAIL (maestro exit $code, see $out/$variant-$flow.log)"
    [ "$bad" -eq 0 ] || verdict="FAIL ($bad StrictMode, crash or ANR lines)"
    case $flow in
    health-connect | health-connect-delete | fitness-health-connect | onboarding-health | health-background)
        [ "$code" -ne 0 ] || health "$flow" "$email" || verdict="FAIL (what the server holds is not what was seeded, see above)"
        ;;
    esac
    if [ "$flow" = workout-health ] && [ "$code" -eq 0 ]; then
        held=$(sessions "$email")
        [ "$held" = "3 2" ] || verdict="FAIL (the server holds '$held' sessions, all and from Health Connect, expected '3 2')"
    fi
    if [ "$flow" = export ]; then
        "$adb" pull /sdcard/Download/khepri-export.zip "$out/$variant-export.zip" > /dev/null 2>&1
        python3 -m zipfile -t "$out/$variant-export.zip" > /dev/null 2>&1 ||
            verdict="FAIL (no whole zip in the device's Downloads)"
    fi
    echo "$flow ($variant): $verdict"
    [ "$verdict" = pass ] || failed=1
done
exit $failed
