#!/usr/bin/env bash
# The workout reminder with the app closed, which no flow can show. On the emulator where `run.sh <variant> reminder` has
# just passed: that leaves a session at 07:00 in the account's zone in two days, and the phone reminding 30 minutes before.
#
#   maestro/reminder.sh <debug|minified>
#
# Ends the app's process, restarts the phone and takes it to another zone. Then it moves the clock on: an hour before the
# time the app may be woken, and must say nothing; at the time it must remind, with the account's hour, and the app never
# opened. Last it presses Start Workout on the reminder. Takes about two minutes.
set -u
variant=${1:?debug or minified}
app=com.fernandocorreia.khepri.$variant
adb=${ADB:-adb}
maestro=${MAESTRO:-maestro}
sdk=$("$adb" shell getprop ro.build.version.sdk | tr -d '\r')
home=$("$adb" shell getprop persist.sys.timezone | tr -d '\r')
hours=$("$adb" shell settings get system time_12_24 | tr -d '\r')
failed=0

expect() { if [ "$2" = "$3" ]; then echo "ok: $1"; else echo "FAIL: $1 (expected '$3', found '$2')"; failed=1; fi; }
clock() { "$adb" shell cmd alarm set-time $(($1 * 1000)) > /dev/null; }
# Android 9 has no command for it, and its alarm service takes the call only from the system: root is the emulator's.
zone() {
    "$adb" shell cmd alarm set-timezone "$1" > /dev/null 2>&1
    [ "$("$adb" shell getprop persist.sys.timezone | tr -d '\r')" = "$1" ] || "$adb" shell su 0 setprop persist.sys.timezone "$1"
}
alarms() { "$adb" shell dumpsys alarm | tr -d '\r' | grep -cE "^ *(RTC|RTC_WAKEUP) #.* $app\}?"; }
# What the reminder says: its title and its text.
words() {
    "$adb" shell dumpsys notification --noredact | tr -d '\r' | awk -v p="pkg=$app " '
        /NotificationRecord\(/ { mine = index($0, p) && / id=61 / }
        mine && /android\.(title|text)=/ { sub(/^[^(]*\(/, ""); sub(/\)$/, ""); print }' | sort -u | paste -sd '|' -
}
restore() {
    clock "$(date +%s)"
    zone "$home"
    if [ "$hours" = null ]; then "$adb" shell settings delete system time_12_24; else "$adb" shell settings put system time_12_24 "$hours"; fi
} > /dev/null
trap restore EXIT

at=$(python3 -c '
import datetime, zoneinfo
london = zoneinfo.ZoneInfo("Europe/London")
day = datetime.datetime.now(london).date() + datetime.timedelta(days=2)
print(int(datetime.datetime.combine(day, datetime.time(6, 30), london).timestamp()))')
"$adb" shell settings put system time_12_24 24
"$adb" shell input keyevent HOME
sleep 2
"$adb" shell am kill "$app"
sleep 1
expect "the app's process has ended" "$("$adb" shell pidof "$app" | tr -d '\r')" ""
expect "an alarm is set" "$([ "$(alarms)" -ge 1 ] && echo yes)" yes

"$adb" reboot
sleep 5
"$adb" wait-for-device
for _ in $(seq 1 60); do
    [ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break
    sleep 2
done
for _ in $(seq 1 45); do
    [ "$(alarms)" -ge 1 ] && break
    sleep 2
done
# Not before the restart: an emulator starts in the computer's zone.
zone Asia/Tokyo
expect "the phone is in Tokyo" "$("$adb" shell getprop persist.sys.timezone | tr -d '\r')" Asia/Tokyo
expect "the restart set the alarm again" "$([ "$(alarms)" -ge 1 ] && echo yes)" yes
# An emulator that restarts soon after an install forgets that the app was used, and then gives it no second alarm.
[ "$sdk" -lt 31 ] || "$adb" shell am set-standby-bucket "$app" working_set
"$adb" logcat -c

clock $((at - 3540))
sleep 8
expect "an hour before, nothing is said" "$(words)" ""
expect "and an alarm is still set" "$([ "$(alarms)" -ge 1 ] && echo yes)" yes
# From Android 12 the app is woken before the time and not after; until then the alarm is exact.
if [ "$sdk" -ge 31 ]; then clock $((at - 20)); else clock $((at + 1)); fi
for _ in $(seq 1 30); do
    [ -n "$(words)" ] && break
    sleep 1
done
expect "at the time, it reminds" "$(words)" "Pull at 07:00|Starts in 30 minutes."
expect "the app was never opened" "$("$adb" logcat -d | grep -c "START u0.*$app/")" 0

clock "$(date +%s)"
MAESTRO_CLI_NO_ANALYTICS=1 "$maestro" test -e APP_ID="$app" "$(dirname "$0")/common/start-from-reminder.yaml" > /dev/null
expect "Start Workout starts one" "$?" 0
expect "and takes the reminder away" "$(words)" ""
expect "nothing crashed" "$("$adb" logcat -d | grep -cE "FATAL EXCEPTION|StrictMode.*khepri")" 0
[ "$failed" = 0 ] && echo pass || { echo FAIL; exit 1; }
