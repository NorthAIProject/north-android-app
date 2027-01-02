#!/usr/bin/env bash
# The launcher's shortcuts, by a long press on the app's icon, which no flow can do. On the emulator where
# `run.sh <variant> widgets` has just passed: that leaves the app signed in, with a session in the plan for today.
#
#   maestro/shortcuts.sh <debug|minified>
#
# With the app's process ended, Log Water logs one glass and leaves the home screen in front. Capture opens Quick Add, Check
# In the check-in, and Start Workout today's workout. An exercise that was opened becomes a shortcut too, and opens again.
# Signed out there are none. Takes about three minutes.
set -u
variant=${1:?debug or minified}
script=shortcuts
# shellcheck source-path=SCRIPTDIR source=common/device.sh
. "$(dirname "$0")/common/device.sh"

glasses() { sql "SELECT count(*) FROM hydration_logs WHERE amount_ml = 250 AND user_id = (SELECT id FROM me)"; }
# How many the launcher can offer.
offered() { "$adb" shell dumpsys shortcut | tr -d '\r' | sed -n "/Package: $app /,/Package: /p" | grep -c "ShortcutInfo {id="; }
# Long-presses the app's icon among all apps, and taps the shortcut called $1.
shortcut() {
    "$adb" shell input keyevent HOME; sleep 1
    "$adb" shell input keyevent HOME; sleep 1
    "$adb" shell input swipe 540 1900 540 500 250
    sleep 2
    at=
    for _ in 1 2 3 4 5 6; do
        at=$(find_on_screen 'Rumosol')
        [ -n "$at" ] && break
        "$adb" shell input swipe 540 1700 540 900 400
        sleep 1
    done
    [ -n "$at" ] || { fail "the app is not among all apps"; return; }
    # shellcheck disable=SC2086 # two numbers, twice
    "$adb" shell input swipe $at $at 900
    sleep 1
    [ -f "$out/$variant-shortcuts.png" ] || "$adb" exec-out screencap -p > "$out/$variant-shortcuts.png"
    press "$1"
}

rm -f "$out/$variant-shortcuts.png"
"$adb" logcat -c
"$adb" shell input keyevent HOME
sleep 2
expect "four are offered" "$(offered)" 4

end_app
before=$(glasses)
shortcut 'Log Water'
for _ in $(seq 1 20); do [ "$(glasses)" != "$before" ] && break; sleep 1; done
sleep 4
expect "a glass is logged once with the app closed" "$(($(glasses) - before))" 1
expect "and the app did not open" "$("$adb" shell dumpsys activity activities | grep -i ResumedActivity | grep -c "$app")" 0

end_app
shortcut 'Capture'
expect "Capture opens Quick Add with the app closed" "$(shows 'capture-text' 30)" yes
shortcut 'Check In'
expect "Check In opens the check-in" "$(shows 'check-in-sheet' 20)" yes

"$adb" shell am start -a android.intent.action.VIEW -d 'khepri://exercises/goblet-squat' -p "$app" > /dev/null
expect "an exercise is opened" "$(shows 'exercise-sheet' 20)" yes
sleep 2
expect "and is offered as the fifth" "$(offered)" 5

shortcut 'Start Workout'
expect "Start Workout starts today's" "$(shows 'workout-exercise' 30)" yes

flow sign-out
expect "signing out" "$?" 0
expect "signed out there are none" "$(offered)" 0
expect "nothing crashed" "$("$adb" logcat -d | grep -cE "FATAL EXCEPTION|ANR in $app|StrictMode.*khepri")" 0
[ "$failed" = 0 ] && echo pass || { echo FAIL; exit 1; }
