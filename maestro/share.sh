#!/usr/bin/env bash
# Sharing into the app from another one, which no flow can do. On the emulator where `run.sh <variant> widgets` has just
# passed: that leaves the app signed in, with AI data sharing allowed.
#
#   maestro/share.sh <debug|minified>
#
# Shares over Android's own Settings and compares what the server holds: a page with the app's process ended, kept in
# Knowledge; a text, kept in the Inbox; a sentence, logged. Without a connection nothing is saved and nothing is lost.
# Without AI data sharing a sentence is not read, and the window leads to that page in the app's Settings. Signed out it says so. Takes about three minutes.
set -u
variant=${1:?debug or minified}
script=share
# shellcheck source-path=SCRIPTDIR source=common/device.sh
. "$(dirname "$0")/common/device.sh"

notes() { sql "SELECT title, replace(body, E'\\n', '/') FROM documents WHERE user_id = (SELECT id FROM me) AND created_at > now() - interval '1 hour'"; }
inbox() { sql "SELECT source, replace(text, E'\\n', '/') FROM inbox_items WHERE user_id = (SELECT id FROM me)"; }
allowed() { sql "SELECT status FROM ai_consents WHERE user_id = (SELECT id FROM me)"; }
# $1 is the text and $2 the subject. Neither may hold a quote.
share() {
    "$adb" shell am start -a android.settings.SETTINGS > /dev/null
    sleep 2
    "$adb" shell "am start -a android.intent.action.SEND -t text/plain -p $app --es android.intent.extra.TEXT '$1' ${2:+--es android.intent.extra.SUBJECT '$2'}" > /dev/null
}
# The window closes by itself after a save, and the app that shared is in front again.
back_at_settings() {
    for _ in $(seq 1 15); do
        "$adb" shell dumpsys activity activities | grep -iE "ResumedActivity" | grep -q "com.android.settings" && { echo yes; return; }
        sleep 1
    done
    echo no
}

"$adb" logcat -c
"$adb" shell input keyevent HOME
sleep 2
end_app
share 'https://example.com/squat?list=1|2' 'How to squat'
expect "a page opens the window with the app closed" "$(shows 'share-knowledge' 30)" yes
expect "called by its title" "$(shows 'How to squat')" yes
press 'share-why'
"$adb" shell input text 'My%sknee'
"$adb" shell input keyevent BACK
sleep 1
"$adb" exec-out screencap -p > "$out/$variant-share.png"
press 'share-knowledge'
expect "saved, the other app is in front again" "$(back_at_settings)" yes
expect "Knowledge has it once, with why it matters" "$(notes)" \
    "How to squat https://example.com/squat?list=1|2//Why it matters: My knee"

share 'Breathe out on the way up'
press 'share-inbox'
expect "a text goes back to the other app too" "$(back_at_settings)" yes
expect "the Inbox has it once, as shared" "$(inbox)" "share Shared note//Breathe out on the way up"

offline disable
sleep 3
share 'https://example.com/plank' 'Planks'
press 'share-knowledge'
expect "without a connection it says so" "$(shows 'share-error' 30)" yes
offline enable
sleep 8
press 'share-knowledge'
expect "and it can be saved again" "$(back_at_settings)" yes
expect "once" "$(notes | grep -c Planks)" 1

share '200 g chicken breast'
press 'share-log'
expect "a sentence is read" "$(shows 'capture-log' 20)" yes
before=$(sql "SELECT count(*) FROM food_logs WHERE user_id = (SELECT id FROM me)")
press 'capture-log'
expect "and logged" "$(back_at_settings)" yes
expect "once" "$(($(sql "SELECT count(*) FROM food_logs WHERE user_id = (SELECT id FROM me)") - before))" 1

sql "UPDATE ai_consents SET status = 'declined' WHERE user_id = (SELECT id FROM me)" > /dev/null
share '200 g chicken breast'
press 'share-log'
expect "without AI data sharing it offers to review that" "$(shows 'share-consent' 20)" yes
press 'share-consent'
expect "on its page in the app" "$(shows 'ai-data-sharing-page' 30)" yes
# The switch is under the whole explanation.
for _ in 1 2 3 4; do
    [ -n "$(find_on_screen 'ai-consent-toggle')" ] && break
    "$adb" shell input swipe 500 1500 500 500 300
    sleep 1
done
press 'ai-consent-toggle'
for _ in $(seq 1 15); do [ "$(allowed)" = granted ] && break; sleep 1; done
expect "where it can be allowed again" "$(allowed)" granted

flow sign-out
expect "signing out" "$?" 0
share 'https://example.com/squat' 'How to squat'
expect "signed out it says so" "$(shows 'Sign in first' 20)" yes
"$adb" shell input keyevent BACK
expect "Back leaves it" "$(back_at_settings)" yes
expect "nothing crashed" "$("$adb" logcat -d | grep -cE "FATAL EXCEPTION|ANR in $app|StrictMode.*khepri")" 0
[ "$failed" = 0 ] && echo pass || { echo FAIL; exit 1; }
