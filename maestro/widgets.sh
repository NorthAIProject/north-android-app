#!/usr/bin/env bash
# The widgets on the home screen with the app closed, which no flow can show. On the emulator where
# `run.sh <variant> widgets` has just passed: that leaves the app signed in, with a plan and nothing logged today.
#
#   maestro/widgets.sh <debug|minified>
#
# Places both widgets and compares what the server holds. With the app's process ended: a glass is logged once; a picked
# mood lapses; a check-in made elsewhere is not written over. Then: two taps file one; with no connection the widget says it
# did not save, and after midnight does not show the old numbers; a workout finished today is shown with its length; signed
# out it says so. Takes four to seven minutes. Places widgets on the emulator's home screen and leaves them there.
set -u
variant=${1:?debug or minified}
script=widgets
# shellcheck source-path=SCRIPTDIR source=common/device.sh
. "$(dirname "$0")/common/device.sh"

glasses() { sql "SELECT count(*) FROM hydration_logs WHERE amount_ml = 250 AND user_id = (SELECT id FROM me)"; }
filed() { sql "SELECT mood, energy, source, notes FROM check_ins WHERE user_id = (SELECT id FROM me) AND created_at > now() - interval '1 hour'"; }
# Twice: the first takes the home screen forward, the second its first page. The widgets may be on a later one.
home_with() {
    "$adb" shell input keyevent HOME; sleep 1
    "$adb" shell input keyevent HOME; sleep 1
    for _ in 1 2 3 4; do
        [ -n "$(find_on_screen "$1")" ] && return 0
        "$adb" shell input swipe 900 1300 150 1300 200
        sleep 1
    done
    fail "'$1' is on no page of the home screen"
    return 1
}
# Has the system run the app's waiting work: a clock moved on does not. WorkManager then runs what is due by that clock.
run_work() {
    "$adb" shell dumpsys jobscheduler | tr -d '\r' | grep -E "^ *JOB .*$app/androidx.work" |
        sed -nE 's/^ *JOB ([^ :#]+:)?#?u0a[0-9]+\/([0-9]+): .*/\1 \2/p' | sort -u | while read -r space id; do
        [ -n "$id" ] || { id=$space; space=; }
        # shellcheck disable=SC2086 # an option with its value, or nothing
        "$adb" shell cmd jobscheduler run -f ${space:+-n ${space%:}} "$app" "$id" < /dev/null > /dev/null
    done
}
place() {
    "$adb" shell am start -n "$app/com.fernandocorreia.khepri.demo.PlaceWidgetActivity" --es widget "$1" > /dev/null
    sleep 3
    # Android 9 has the later versions' words for this button as the dialog's title.
    if [ -n "$(find_on_screen 'add automatically')" ]; then press 'add automatically'; else press 'add to home screen'; fi
    sleep 3
}

# The launcher can still hold the resources of a version uninstalled before this one, and then draws no widget at all.
launcher=$("$adb" shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME |
    tr -d '\r' | tail -1 | cut -d/ -f1)
"$adb" shell su 0 pkill -f "$launcher" > /dev/null 2>&1 || "$adb" shell am force-stop "$launcher"
sleep 4
"$adb" shell input keyevent HOME
"$adb" logcat -c
place TodayWidgetReceiver
place CheckInWidgetReceiver
# By its spoken name: once a glass is logged, the amount reads "250 ml" too.
today='Log Water, 250 ml'
home_with "$today" || exit 1
expect "Today shows the plan's next session" "$(shows 'Push')" yes

end_app
before=$(glasses)
press "$today"
for _ in $(seq 1 15); do [ "$(glasses)" != "$before" ] && break; sleep 1; done
sleep 3
expect "a glass with the app closed is logged once" "$(($(glasses) - before))" 1
expect "and shown" "$(shows 'Water, 250 of [0-9]+ ml')" yes

home_with "How.s today\?" || exit 1
end_app
press 'Good'
expect "a mood turns the widget to energy" "$(shows 'And your energy\?')" yes
clock $(($(date +%s) + 660))
run_work
expect "after ten minutes it asks for the mood again" "$(shows 'How.s today\?' 60)" yes
clock "$(date +%s)"
expect "and nothing was filed" "$(filed)" ""

press 'Good'
shows 'And your energy\?' > /dev/null
sql "INSERT INTO check_ins (user_id, local_date, mood, energy, notes, source)
    SELECT me.id, (now() AT TIME ZONE coalesce(nullif(users.timezone, ''), 'UTC'))::date, 5, 5, 'from the web', 'web' FROM me JOIN users USING (id)" > /dev/null
end_app
press 'Drained'
expect "a check-in made elsewhere is found" "$(shows 'Checked in' 15)" yes
expect "and not written over" "$(filed)" "5 5 web from the web"

sql "DELETE FROM check_ins WHERE user_id = (SELECT id FROM me) AND source = 'web'" > /dev/null
"$adb" shell am start -n "$app/com.fernandocorreia.khepri.MainActivity" > /dev/null
sleep 6
home_with "How.s today\?"
expect "leaving the app reads the day again" "$(shows 'How.s today\?' 20)" yes
press 'Good'
shows 'And your energy\?' > /dev/null
press 'Drained'
expect "two taps check in" "$(shows 'Checked in' 15)" yes
expect "once, with what was tapped" "$(filed)" "4 2 widget "

home_with "$today"
before=$(glasses)
offline disable
sleep 3
press "$today"
expect "without a connection it says it did not save" "$(shows 'That did not save' 30)" yes
clock $(($(date +%s) + 86400))
run_work
expect "after midnight it does not show these numbers, and nobody tapped" "$(shows 'Rumosol could not be reached\.' 30)" yes
clock "$(date +%s)"
offline enable
sleep 8
expect "the tap is not made again by itself" "$(($(glasses) - before))" 0

flow finish-todays-workout
expect "finishing today's workout" "$?" 0
home_with "$today"
expect "a finished workout is shown" "$(shows 'TODAY . DONE' 20)" yes
sql "UPDATE activity_sessions SET started_at = ended_at - interval '1 hour 52 minutes', total_paused_seconds = 0
    WHERE user_id = (SELECT id FROM me) AND status = 'completed'" > /dev/null
"$adb" shell am start -n "$app/com.fernandocorreia.khepri.MainActivity" > /dev/null
sleep 6
home_with "$today"
expect "with how long it took" "$(shows 'Push . 1h 52m' 20)" yes
"$adb" exec-out screencap -p > "$out/$variant-widgets.png"

flow sign-out
expect "signing out" "$?" 0
"$adb" shell input keyevent HOME; sleep 1
"$adb" shell input keyevent HOME; sleep 1
for _ in 1 2 3; do
    [ "$(shows 'Open Rumosol to sign in\.' 3)" = yes ] && break
    "$adb" shell input swipe 900 1300 150 1300 200
done
expect "signed out, the widgets say so" "$(shows 'Open Rumosol to sign in\.')" yes
expect "nothing crashed" "$("$adb" logcat -d | grep -cE "FATAL EXCEPTION|ANR in $app|StrictMode.*khepri")" 0
[ "$failed" = 0 ] && echo pass || { echo FAIL; exit 1; }
