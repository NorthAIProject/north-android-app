# shellcheck shell=bash
# What the scripts share that do what no flow can. Sourced with $variant, and $script: what its files are called.
app=com.fernandocorreia.khepri.$variant
adb=${ADB:-adb}
maestro=${MAESTRO:-maestro}
here=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
failed=0

out=$here/../build/maestro
mkdir -p "$out"
rm -f "$out/$variant-$script-"*.png "$out/$variant-$script-"[0-9]*.log
# With a picture of the screen as it was, and the system log: whether a tap reached the app (`am_proc_start`, when its process
# had ended) tells an app that was slow from a tap that the launcher lost.
fail() {
    failed=$((failed + 1))
    "$adb" exec-out screencap -p > "$out/$variant-$script-$failed.png"
    "$adb" logcat -b all -d > "$out/$variant-$script-$failed.log"
    echo "FAIL: $1"
}
expect() { if [ "$2" = "$3" ]; then echo "ok: $1"; else fail "$1 (expected '$3', found '$2')"; fi; }
sql() {
    docker exec "${KHEPRI_DB_CONTAINER:-north-client-pinned-postgres-1}" psql -U north -d north -v ON_ERROR_STOP=1 -tA -F ' ' -c "
        WITH me AS (SELECT id FROM users WHERE email LIKE '%-widgets.$variant@example.test' ORDER BY created_at DESC LIMIT 1) $1"
}
clock() { "$adb" shell cmd alarm set-time $(($1 * 1000)) > /dev/null; }
offline() { "$adb" shell svc wifi "$1" && "$adb" shell svc data "$1"; }
restore() {
    clock "$(date +%s)"
    offline enable
} > /dev/null 2>&1
trap restore EXIT

# The middle of what on the screen reads, is called, or is tagged exactly $1 (a regular expression), or nothing.
find_on_screen() {
    "$adb" shell 'rm -f /sdcard/khepri-widgets.xml; uiautomator dump /sdcard/khepri-widgets.xml > /dev/null 2>&1; cat /sdcard/khepri-widgets.xml' | python3 -c '
import re, sys, xml.etree.ElementTree as tree
wanted = re.compile(sys.argv[1], re.I)
try:
    nodes = tree.fromstring(sys.stdin.read()).iter("node")
except tree.ParseError:
    nodes = []
for node in nodes:
    if any(wanted.fullmatch(node.get(name, "")) for name in ("text", "content-desc", "resource-id")):
        left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
        print((left + right) // 2, (top + bottom) // 2)
        break' "$1"
}
# Waits up to $2 seconds (10) for $1.
shows() {
    for _ in $(seq 1 "${2:-10}"); do
        [ -n "$(find_on_screen "$1")" ] && { echo yes; return; }
        sleep 1
    done
    echo no
}
press() {
    for _ in $(seq 1 10); do
        at=$(find_on_screen "$1")
        # shellcheck disable=SC2086 # two numbers
        [ -n "$at" ] && { "$adb" shell input tap $at; return 0; }
        sleep 1
    done
    fail "'$1' is not on the screen"
}
# Never a forced stop, which also takes the widgets' updates away. Android does not end what it holds as recent: on an
# emulator with root that is done for it, on the others this waits until it lets go, a minute or so after the last use.
end_app() {
    for _ in $(seq 1 45); do
        "$adb" shell am kill "$app"
        pid=$("$adb" shell pidof "$app" | tr -d '\r')
        [ -n "$pid" ] || break
        "$adb" shell su 0 kill -9 "$pid" > /dev/null 2>&1
        sleep 2
    done
    expect "the app's process has ended" "$("$adb" shell pidof "$app" | tr -d '\r')" ""
}
flow() { MAESTRO_CLI_NO_ANALYTICS=1 "$maestro" test -e APP_ID="$app" "$here/common/$1.yaml" > "$out/$variant-$script-$1.log" 2>&1; }
