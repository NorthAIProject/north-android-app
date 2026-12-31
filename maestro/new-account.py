#!/usr/bin/env python3
"""Creates a throwaway account for the device flows, seeded with what each flow needs.

  maestro/new-account.py <email> <password-file> [--checked-in] [--consented] [--past-days N] [--briefing]
                         [--not-onboarded] [--friend] [--crew] [--plan] [--biometrics] [--history N]
                         [--declined] [--conversation] [--reflection] [--memories] [--decision] [--inbox]
                         [--nudges] [--daily-post] [--lifts N] [--progress-check]
                         [--reports] [--goals] [--private] [--social] [--links]
                         [--chat]
                         [--first-week N] [--missed-session] [--low-morning] [--news]
                         [--db-container NAME] [--base URL]

Use a new email on every run: sign-up refuses an address that exists. The password is
generated into the file (mode 600) and never printed. The account has finished
onboarding unless --not-onboarded. It is created on a local backend only: any other
host is refused.

--friend signs up a second account (the email with "+friend" before the @, same
password, always onboarded) and the two follow each other; both handles are printed.
--crew starts a crew and implies --friend, who joins it. --plan saves a three-day
training plan from an import draft (no model), training today and two and four days
from now. --biometrics records the measurements an activity's calories need.
--history N (25 at most) sends N past days of weight and steps through the health sync,
as the iPhone does, with a run every other day as a synced workout (after the
biometrics its calories need), and logs each night's sleep with a date through the
capture commit.

--lifts N imports N past weeks of a heavier squat and bench press twice a week, as a Hevy
export, which is what a forecast is made from.

--progress-check saves one progress check 40 days ago, a front photo and a waist, with a monthly reminder, so one is due
(needs local storage).

--declined answers Decline to AI data sharing (the Coach tab shows AI is off).
--conversation sends "How do I squat?" in a new chat and keeps the coach's answer
(needs --consented and maestro/stub-ai.py, which answers with an exercise card).
--reflection starts a reflection. --memories adds a pinned memory through the API and
two proposals waiting for a verdict (proposals come only from the coach, so they are
written to the database). --decision records one decision and writes its id to
<password-file>.decision. --inbox saves something with the coach's suggestion for it
(a worker makes suggestions, so it is written to the database).
--nudges files three unread nudges in place of the account's own, the newest first: a missed check-in, a goal's deadline
and a report. --daily-post files today's post and yesterday's; a post is the same for
everyone, so a day that has one keeps it.

--reports files two weekly reports, one for the week the weekly review looks back on (the worker writes reports,
so they are written to the database). --goals adds two goals to the one onboarding made.
--private shares nothing with friends; a new account shares its training.
--social implies --friend, who shares a finished workout with two exercises and an achieved goal, and whom the account
follows without sharing its XP. It also signs up Zoe ("+zoe", nobody's friend yet) and writes her invite code to
<password-file>.invite.
--links signs up Kai ("+kai", nobody's friend yet), who starts a crew, and writes the crew's join code to
<password-file>.crew and Kai's invite code to <password-file>.invite.
--chat implies --crew: the friend accepts the crew rules, which the account has not, and writes twice in #general and twice
in a second channel, #legs. For what is said while a flow runs, where #general's messages are posted goes to
<password-file>.chat, and the friend's token to <password-file>.chat-token (local and thrown away, as the account is).

--first-week N (1 to 7) is a first week on its day N, with the days before it done.
--missed-session files the coach's message about yesterday's session. --low-morning sends 28 usual days of heart rate
variability and resting heart rate and a poor today, so the coach offers a lighter day (needs --plan for a session today,
and --missed-session: with no message yet, the worker lightens a low morning itself). --news files two headlines, the
same for everyone (the backend needs FEEDS_BASE_URL, or it has no news).

The API files check-ins for today only and the worker writes briefings, so
--past-days and --briefing write to the local database container directly. With 6
past days, today's check-in is the seventh in a row, which earns a moment card and a
rest day. Days are counted in the account's zone, Europe/London.
"""

import argparse
import datetime
import json
import os
import secrets
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zoneinfo

PHOTO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fixtures", "khepri-attach-photo.jpg")
LOCAL = {"localhost", "127.0.0.1"}
ZONE = zoneinfo.ZoneInfo("Europe/London")
WEEKDAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]
SESSIONS = [
    ("Push", 0, ["Bench press", "Overhead press"]),
    ("Pull", 2, ["Barbell row", "Pull-up"]),
    ("Legs", 4, ["Back squat", "Romanian deadlift"]),
]
NUDGES = [
    ("missed_checkin", "No check-in for three days", "Thirty seconds keeps the thread.", "/app/check-ins"),
    ("goal_deadline", "Your 10k is two weeks away", "Have a look at the plan.", "/app/goals"),
    ("report_ready", "Your week is ready", "Four sessions, and steadier sleep.", "/app/reports"),
]
POSTS = [
    ("Water before meals", "A glass of water before you eat is easy to keep.\n\nPut one by the plate."),
    ("A steadier bedtime", "Going to bed at the same hour helps more than a late Sunday."),
]
WEEKLY = """## What went well

You trained **four times** and slept more than the week before.

## What to try

- A walk after lunch
- Water before coffee"""
BIOMETRICS = {"weightKg": 72.0, "heightCm": 178, "dateOfBirth": "1990-04-12", "sex": "male"}
HEADLINES = [
    ("Sleep and strength, a new look", "https://example.test/sleep-and-strength"),
    ("Walking after meals", "https://example.test/walking-after-meals"),
]
GOALS = [("Sleep by eleven", "health"), ("Squat 100 kg", "fitness")]
CHAT = [
    ("general", "Who is in for 5k?"),
    ("general", "Bring water"),
    ("legs", "Squats tomorrow"),
    ("legs", "Then a rest day"),
]
BRIEFING = "You slept well. A short run before lunch fits today."


def plan(today: datetime.date) -> dict:
    """Push today, Pull in two days, Legs in four, so a flow always has a session today."""
    days = [
        {
            "label": label,
            "weekday": WEEKDAYS[(today.weekday() + offset) % 7],
            "exercises": [
                {"name": name, "sets": 3, "reps": "8", "load": "", "restSeconds": 90, "notes": ""} for name in names
            ],
        }
        for label, offset, names in SESSIONS
    ]
    return {"name": "Three-day strength", "unparsed": [], "days": days}


def stamp(day: datetime.date, hour: int, minutes: int = 0) -> str:
    local = datetime.datetime.combine(day, datetime.time(hour, minutes), ZONE)
    return local.astimezone(datetime.timezone.utc).isoformat().replace("+00:00", "Z")


def history(today: datetime.date, days: int) -> tuple[dict, dict]:
    """The N days before today: the health sync's weight, steps and a run every other day, and the nights' sleep."""
    readings, workouts, nights = [], [], []
    for d in range(1, days + 1):
        day = today - datetime.timedelta(days=d)
        morning = stamp(day, 7)
        readings += [
            {"metric": "body_mass", "value": round(72.0 + d * 0.05, 2), "unit": "kg", "startedAt": morning},
            {"metric": "steps", "value": 7000 + (d % 4) * 1000, "unit": "count", "startedAt": morning},
        ]
        if d % 2 == 0:
            workouts.append(
                {
                    "activityCode": "running_9_8kmh",
                    "externalId": f"seed-run-{uuid.uuid4()}",  # unique per (source, id) across all accounts
                    "startedAt": stamp(day, 18),
                    "endedAt": stamp(day, 18, 35),
                    "distanceM": 6000,
                }
            )
        sleep = {"minutes": 430 + (d % 3) * 10, "date": day.isoformat() + "T00:00:00Z", "quality": 4}
        nights.append({"kind": "sleep", "source": "seed", "sleep": sleep})
    return {"readings": readings, "workouts": workouts}, {"items": nights}


def low_morning(today: datetime.date) -> dict:
    """28 days around 55 ms and 53 bpm, then a morning well off both."""
    readings = []
    for d in range(28, -1, -1):
        morning = stamp(today - datetime.timedelta(days=d), 0, 5)
        variability, pulse = (55 + d % 5 - 2, 53 + d % 3 - 1) if d else (38, 62)
        readings += [
            {"metric": "hrv_sdnn", "value": variability, "unit": "ms", "startedAt": morning},
            {"metric": "resting_heart_rate", "value": pulse, "unit": "count/min", "startedAt": morning},
        ]
    return {"readings": readings, "workouts": []}


def hevy_export(today: datetime.date, weeks: int) -> str:
    """Two sessions a week over the N weeks before today, three sets each, a little heavier every week.

    Under 100 kg: a heavier set earns a medal.
    """
    rows = ['"title","start_time","end_time","exercise_title","set_index","set_type","weight_kg","reps"']
    for d in range(weeks * 7, 0, -1):
        day = today - datetime.timedelta(days=d)
        if d % 7 not in (2, 5):
            continue
        written = f"{day.day} {day:%b %Y}"
        for name, start, gain in [("Squat (Barbell)", 80, 1.25), ("Bench Press (Barbell)", 60, 0.5)]:
            weight = start + (weeks - d // 7) * gain
            for index in range(3):
                times = f'"{written}, 18:00","{written}, 19:00"'
                rows.append(f'"Full body",{times},"{name}",{index},"normal",{weight},5')
    return "\n".join(rows) + "\n"


def multipart(*parts: tuple[str, bytes]) -> tuple[bytes, str]:
    """A form of (the headers after "form-data; ", content) parts, and its content type."""
    edge = secrets.token_hex(16)
    body = b"".join(
        f"--{edge}\r\nContent-Disposition: form-data; {head}\r\n\r\n".encode() + content + b"\r\n"
        for head, content in parts
    )
    return body + f"--{edge}--\r\n".encode(), f"multipart/form-data; boundary={edge}"


def count(text: str) -> int:
    value = int(text)
    if value < 0:
        raise argparse.ArgumentTypeError("must be 0 or more")
    return value


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("email")
    parser.add_argument("password_file")
    parser.add_argument("--checked-in", action="store_true", help="file today's check-in, with no coach note")
    parser.add_argument("--consented", action="store_true", help="answer Allow to the AI data sharing question")
    parser.add_argument("--past-days", type=count, default=0, help="file a check-in on each of the N days before today")
    parser.add_argument("--briefing", action="store_true", help="file this morning's briefing from the coach")
    parser.add_argument("--not-onboarded", action="store_true", help="stop after sign-up, before onboarding")
    parser.add_argument("--friend", action="store_true", help="a second account; the two follow each other")
    parser.add_argument("--crew", action="store_true", help="a crew this account owns, joined by the friend")
    parser.add_argument("--chat", action="store_true", help="that crew talking, in two channels")
    parser.add_argument("--plan", action="store_true", help="a three-day training plan with a session today")
    parser.add_argument("--biometrics", action="store_true", help="weight, height, date of birth and sex")
    parser.add_argument("--declined", action="store_true", help="answer Decline to the AI data sharing question")
    parser.add_argument("--conversation", action="store_true", help="a chat with one exchange (needs --consented)")
    parser.add_argument("--reflection", action="store_true", help="a reflection conversation")
    parser.add_argument("--memories", action="store_true", help="a pinned memory and two proposals awaiting a verdict")
    parser.add_argument("--decision", action="store_true", help="one recorded decision")
    parser.add_argument("--inbox", action="store_true", help="an inbox item with the coach's suggestion")
    parser.add_argument("--nudges", action="store_true", help="three unread nudges")
    parser.add_argument("--daily-post", action="store_true", help="today's post and yesterday's")
    parser.add_argument("--progress-check", action="store_true", help="one progress check, 40 days ago")
    parser.add_argument("--reports", action="store_true", help="the last two weekly reports")
    parser.add_argument("--goals", action="store_true", help="two goals beside the one onboarding made")
    parser.add_argument("--social", action="store_true", help="a friend with something to show, and an invite link")
    parser.add_argument("--links", action="store_true", help="somebody else's crew and invite, as links to open")
    parser.add_argument("--private", action="store_true", help="nothing shared with friends")
    parser.add_argument("--unseen-award", action="store_true", help="one award no device has celebrated")
    parser.add_argument("--first-week", type=int, choices=range(1, 8), help="a first week on its day N")
    parser.add_argument("--missed-session", action="store_true", help="the coach's message about a missed session")
    parser.add_argument("--low-morning", action="store_true", help="a poor recovery today, with a lighter day offered")
    parser.add_argument("--news", action="store_true", help="two headlines")
    parser.add_argument("--history", type=count, default=0, help="N past days of weight, steps, runs and sleep")
    parser.add_argument("--lifts", type=count, default=0, help="N past weeks of squats and bench presses")
    # The backend's Postgres container; KHEPRI_DB_CONTAINER points the seeding at another one.
    parser.add_argument("--db-container", default=os.environ.get("KHEPRI_DB_CONTAINER", "north-client-pinned-postgres-1"))
    parser.add_argument("--base", default=f"http://localhost:{os.environ.get('KHEPRI_API_PORT', '8090')}")
    args = parser.parse_args()

    args.crew = args.crew or args.chat
    if args.consented and args.declined:
        sys.exit("--consented and --declined are two answers to one question")
    if args.conversation and not args.consented:
        sys.exit("--conversation needs --consented: the coach answers only with consent")
    if args.low_morning and not (args.plan and args.missed_session):
        sys.exit("--low-morning needs --plan and --missed-session")
    if urllib.parse.urlsplit(args.base).hostname not in LOCAL:
        sys.exit("refused: throwaway accounts are for a local backend only")
    if not os.path.exists(args.password_file):
        with os.fdopen(os.open(args.password_file, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w") as f:
            f.write(secrets.token_urlsafe(18) + "-9a")
    with open(args.password_file) as f:
        password = f.read().strip()
    today = datetime.datetime.now(ZONE).date()

    def call(
        method: str, path: str, body: dict | bytes | None, token: str | None = None, kind: str = "application/json"
    ) -> dict:
        headers = {"Content-Type": kind}
        if token:
            headers["Authorization"] = "Bearer " + token
        request = urllib.request.Request(
            args.base + "/api/v1" + path,
            method=method,
            data=json.dumps(body).encode() if isinstance(body, dict) else body,
            headers=headers,
        )
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                raw = response.read().decode()
        except urllib.error.HTTPError as e:
            sys.exit(f"{method} {path}: {e.code} {e.read().decode()[:200]}")
        print(f"ok   {method} {path}")
        return json.loads(raw) if raw.strip().startswith("{") else {}

    def signup(email: str, name: str, onboard: bool) -> str:
        body = {
            "email": email,
            "password": password,
            "passwordConfirmation": password,
            "displayName": name,
            "timezone": "Europe/London",
        }
        token = call("POST", "/auth/signup", body)["token"]
        if onboard:
            onboarding = {"focusAreas": ["fitness", "sleep"], "coachingStyle": "supportive", "nearTermGoal": "Run a 10k"}
            call("POST", "/onboarding", onboarding, token)
        return token

    def handle(token: str, prefix: str) -> str:
        name = prefix + secrets.token_hex(3)
        call("PUT", "/social/handle", {"handle": name}, token)
        print(f"     handle {name}")
        return name

    token = signup(args.email, "Alex", onboard=not args.not_onboarded)
    friend = None
    if args.friend or args.crew or args.social:
        local, _, domain = args.email.partition("@")
        friend = signup(f"{local}+friend@{domain}", "Sam", onboard=True)
        mine, theirs = handle(token, "alex_"), handle(friend, "sam_")
        call("POST", "/follows", {"handle": theirs}, token)
        call("POST", "/follows", {"handle": mine}, friend)
    if args.social and friend:
        call("PUT", "/calculator/biometrics", BIOMETRICS, friend)
        start = datetime.datetime.now(datetime.timezone.utc).replace(microsecond=0) - datetime.timedelta(hours=2)
        workout = {"activityCode": "strength_training", "startedAt": start.isoformat(), "durationMinutes": 45}
        session = call("POST", "/activity/log", workout, friend)["id"]
        for number, (exercise, kilos, reps) in enumerate([("Bench press", 62.5, 5), ("Bench press", 65, 5), ("Barbell row", 50, 8)]):
            lift = {
                "exerciseName": exercise,
                "setNumber": number + 1,
                "weightKg": kilos,
                "reps": reps,
                "performedAt": (start + datetime.timedelta(minutes=10 * (number + 1))).isoformat(),
                "activitySessionId": session,
            }
            call("POST", "/lifts/sets", lift, friend)
        sharing = {"training": True, "streaks": True, "goals": True, "xp": True, "awards": True}
        call("PUT", "/social/sharing", sharing, friend)
        call("PUT", "/social/sharing", {"training": True, "streaks": False, "goals": False, "xp": False}, token)
        goal = {"title": "Run a half marathon", "motivation": "To finish one", "success": "21 km", "category": "health"}
        made = call("POST", "/goals", goal, friend)
        call("PUT", f"/goals/{made['id']}/status", {"status": "achieved"}, friend)
        zoe = signup(f"{local}+zoe@{domain}", "Zoe", onboard=True)
        code = call("GET", "/social", None, zoe)["invite"]["code"]
        with open(args.password_file + ".invite", "w") as f:
            f.write(code)
        shown = [item["title"] for item in call("GET", "/feed", None, token)["items"]]
        if not any("Strength" in title for title in shown) or not any("half marathon" in title for title in shown):
            sys.exit(f"the friend's moments did not reach the feed: {shown}")
    if args.crew and friend:
        crew = call("POST", "/crews", {"name": "Morning runners"}, token)
        call("POST", "/crews/join/" + crew["joinUrl"].rstrip("/").rsplit("/", 1)[-1], None, friend)
    if args.chat and friend:
        call("POST", f"/crews/{crew['id']}/channels", {"name": "legs"}, token)
        call("POST", "/moderation/terms", None, friend)
        channels = {c["name"]: c["id"] for c in call("GET", f"/crews/{crew['id']}/space", None, token)["channels"]}
        for name, body in CHAT:
            message = {"body": body, "clientId": str(uuid.uuid4())}
            call("POST", f"/crews/{crew['id']}/channels/{channels[name]}/messages", message, friend)
        if call("GET", "/crews/unread", None, token)["total"] < len(CHAT):
            sys.exit("the friend's messages did not count as unread")
        for name, text in {
            "chat": f"{args.base}/api/v1/crews/{crew['id']}/channels/{channels['general']}/messages",
            "chat-token": friend,
        }.items():
            with os.fdopen(os.open(f"{args.password_file}.{name}", os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "w") as f:
                f.write(text)
    if args.links:
        kai = signup("{0}+kai@{1}".format(*args.email.split("@", 1)), "Kai", onboard=True)
        links = {
            "crew": call("POST", "/crews", {"name": "Evening lifters"}, kai)["joinUrl"].rstrip("/").rsplit("/", 1)[-1],
            "invite": call("GET", "/social", None, kai)["invite"]["code"],
        }
        if call("GET", "/crews/join/" + links["crew"], None, token)["name"] != "Evening lifters":
            sys.exit("the crew's link did not read back")
        for name, code in links.items():
            with open(f"{args.password_file}.{name}", "w") as f:
                f.write(code)
    if args.plan:
        call("POST", "/training/import", plan(today), token)
    if args.biometrics or args.history:
        call("PUT", "/calculator/biometrics", BIOMETRICS, token)
    if args.history:
        samples, nights = history(today, args.history)
        call("POST", "/health/samples", samples, token)
        call("POST", "/capture/commit", nights, token)
    if args.lifts:
        head = 'name="file"; filename="hevy.csv"\r\nContent-Type: text/csv'
        form, kind = multipart((head, hevy_export(today, args.lifts).encode()))
        call("POST", "/lifts/import/hevy", form, token, kind)
        if call("GET", "/horizon", None, token)["status"] != "ready":
            sys.exit("the forecast did not become ready")
    if args.progress_check:
        check = {"measuredOn": (today - datetime.timedelta(days=40)).isoformat(), "waistCm": 88, "cadence": "monthly"}
        with open(PHOTO, "rb") as f:
            photo = f.read()
        form, kind = multipart(
            ('name="check"', json.dumps(check).encode()),
            ('name="front"; filename="front.jpg"\r\nContent-Type: image/jpeg', photo),
        )
        call("POST", "/progress/checks", form, token, kind)
        saved = call("GET", "/progress/checks", None, token)
        if not saved["schedule"]["due"] or not saved["checks"][0]["photos"]:
            sys.exit("the progress check did not read back")
    if args.consented:
        call("PUT", "/ai-consent", {"decision": "granted"}, token)
    if args.declined:
        call("PUT", "/ai-consent", {"decision": "declined"}, token)
        if call("GET", "/ai-consent", None, token)["status"] != "declined":
            sys.exit("the declined answer did not read back")
    if args.conversation:
        chat = call("POST", "/conversations", {"kind": "chat"}, token)["id"]
        call("POST", f"/conversations/{chat}/reply", {"text": "How do I squat?"}, token)
        answer = call("GET", f"/conversations/{chat}", None, token)["messages"][-1]
        if answer["role"] != "coach" or "goblet-squat" not in answer["exercises"]:
            sys.exit("no scripted answer: is maestro/stub-ai.py running and the backend pointed at it?")
    if args.reflection:
        reflection = call("POST", "/conversations", {"kind": "reflection"}, token)["id"]
        if call("GET", f"/conversations/{reflection}", None, token)["conversation"]["kind"] != "reflection":
            sys.exit("the reflection did not read back")
    if args.decision:
        decision = {"title": "Run three days a week", "rationale": "It fits around work."}
        call("POST", "/decisions", decision, token)
        kept = call("GET", "/decisions", None, token)["decisions"]
        if not kept:
            sys.exit("the decision did not read back")
        with open(args.password_file + ".decision", "w") as f:
            f.write(kept[0]["id"])
    if args.private:
        call("PUT", "/social/sharing", {"training": False, "streaks": False, "goals": False}, token)
    if args.goals:
        for title, category in GOALS:
            call("POST", "/goals", {"title": title, "motivation": "", "success": "", "category": category}, token)
    if args.past_days or args.briefing or args.memories or args.inbox or args.nudges or args.reports:
        user = uuid.UUID(call("GET", "/me", None, token)["user"]["id"])
    if args.memories:
        kept = call("POST", "/memories", {"category": "preference", "content": "Prefers to run in the morning."}, token)
        call("PUT", f"/memories/{kept['id']}/pinned", {"value": True}, token)
        proposal = (
            "INSERT INTO user_memories (user_id, category, content, status, source) "
            f"VALUES ('{user}', 'injury', 'Has a sore left knee.', 'pending', 'extraction'), "
            f"('{user}', 'habit', 'Stretches after every run.', 'pending', 'extraction');"
        )
        psql = ["docker", "exec", args.db_container, "psql", "-q", "-v", "ON_ERROR_STOP=1", "-U", "north", "-d", "north"]
        subprocess.run([*psql, "-c", proposal], check=True)
        memories = call("GET", "/memories", None, token)
        if len(memories["pending"]) != 2 or not any(m["pinned"] for m in memories["approved"]):
            sys.exit("the memories did not read back")
    if args.past_days or args.briefing or args.inbox or args.nudges or args.daily_post or args.reports:
        local_today = "(now() AT TIME ZONE 'Europe/London')::date"
        sql = ""
        if args.past_days:
            sql += (
                "INSERT INTO check_ins (user_id, local_date, mood, energy) "
                f"SELECT '{user}', {local_today} - d, 4, 4 FROM generate_series(1, {args.past_days}) d;"
            )
        if args.briefing:
            sql += (
                "INSERT INTO reports (user_id, kind, period_start, period_end, title, body, status, generated_at) "
                f"VALUES ('{user}', 'daily', {local_today}, {local_today}, 'Today', '{BRIEFING}', 'ready', now());"
            )
        if args.reports:
            # From Friday on the review looks back on the week it is in, before that on the one before.
            monday = today - datetime.timedelta(days=today.weekday() + (0 if today.weekday() >= 4 else 7))
            rows = ", ".join(
                f"('{user}', 'weekly', '{start}', '{start + datetime.timedelta(days=6)}', "
                f"'Week of {start.day} {start:%B}', '{WEEKLY}', 'ready', now() - interval '{ago} weeks')"
                for ago, start in enumerate((monday, monday - datetime.timedelta(days=7)))
            )
            sql += (
                "INSERT INTO reports (user_id, kind, period_start, period_end, title, body, status, generated_at) "
                f"VALUES {rows};"
            )
        if args.inbox:
            suggestion = json.dumps({"destination": "knowledge", "title": "Zone 2", "why": "It is worth keeping."})
            sql += (
                "INSERT INTO inbox_items (user_id, source, text, suggestion) "
                f"VALUES ('{user}', 'app', 'Zone 2 should feel easy enough to talk', '{suggestion}');"
            )
        if args.nudges:
            # Onboarding makes the coach write first, and that raises one a moment later (needs maestro/stub-ai.py).
            for _ in range(120):
                own = call("GET", "/nudges", None, token)["nudges"]
                if own:
                    break
                time.sleep(0.25)
            if not own:
                sys.exit("no first message from the coach: is maestro/stub-ai.py running and the backend pointed at it?")
            for nudge in own:
                call("POST", f"/nudges/{nudge['id']}/dismiss", None, token)
            rows = ", ".join(
                f"('{user}', '{kind}', 'seed', '{title}', '{body}', '{href}', now() - interval '{hours} hours')"
                for hours, (kind, title, body, href) in enumerate(NUDGES, start=1)
            )
            sql += f"INSERT INTO user_nudges (user_id, kind, dedupe_key, title, body, href, created_at) VALUES {rows};"
        if args.daily_post:
            rows = ", ".join(
                f"((now() AT TIME ZONE 'UTC')::date - {ago}, 'seed', '{title}', '{body}')"
                for ago, (title, body) in enumerate(POSTS)
            )
            sql += f"INSERT INTO daily_posts (post_date, theme, title, body) VALUES {rows} ON CONFLICT DO NOTHING;"
        psql = ["docker", "exec", args.db_container, "psql", "-q", "-v", "ON_ERROR_STOP=1", "-U", "north", "-d", "north"]
        subprocess.run([*psql, "-c", sql], check=True)
        if args.nudges and call("GET", "/nudges", None, token)["unread"] != len(NUDGES):
            sys.exit("the nudges did not read back")
        if args.daily_post and not call("GET", "/daily-posts", None, token).get("today"):
            sys.exit("today's post did not read back")
        if args.reports:
            if len(call("GET", "/reports", None, token)["reports"]) != 2:
                sys.exit("the reports did not read back")
            if "report" not in (review := call("GET", "/weekly/review", None, token)) or not review["report"]["ready"]:
                sys.exit("the weekly review did not find its report")
        print("ok   rows written to the local database")
    if args.first_week or args.missed_session or args.news:
        user = uuid.UUID(call("GET", "/me", None, token)["user"]["id"])
        local_today = "(now() AT TIME ZONE 'Europe/London')::date"
        sql = ""
        if args.first_week:
            sql += (
                "INSERT INTO first_week_programmes (user_id, template, timezone, started_on) "
                f"VALUES ('{user}', 'sleep', 'Europe/London', {local_today} - {args.first_week}) "
                "ON CONFLICT (user_id) DO UPDATE SET template = excluded.template, started_on = excluded.started_on;"
                "INSERT INTO first_week_days (user_id, day, local_date, via) "
                f"SELECT '{user}', d, {local_today} - {args.first_week} + d, 'tap' "
                f"FROM generate_series(1, {args.first_week - 1}) d;"
            )
        if args.missed_session:
            facts = json.dumps({"session": "Legs", "weekday": WEEKDAYS[(today.weekday() - 1) % 7], "todayFree": True})
            sql += (
                "INSERT INTO coach_outreach (user_id, day, trigger, facts, body) "
                f"VALUES ('{user}', {local_today}, 'missed_session', '{facts}', 'You missed Legs yesterday.');"
            )
        if args.news:
            rows = ", ".join(
                f"('seed-{n}', '{title}', '{url}', 'Example', 'https://example.test/feed', now() - interval '{n + 1} hours')"
                for n, (title, url) in enumerate(HEADLINES)
            )
            sql += (
                f"INSERT INTO news_ticker_items (item_key, title, url, source, feed_url, published_at) VALUES {rows} "
                "ON CONFLICT (item_key) DO UPDATE SET published_at = excluded.published_at;"
            )
        psql = ["docker", "exec", args.db_container, "psql", "-q", "-v", "ON_ERROR_STOP=1", "-U", "north", "-d", "north"]
        subprocess.run([*psql, "-c", sql], check=True)
        if args.first_week:
            week = call("GET", "/first-week", None, token)
            if week.get("status") != "active" or week.get("day") != args.first_week:
                sys.exit(f"the first week did not read back: {week}")
        if args.missed_session:
            message = call("GET", "/outreach/today", None, token)
            if message["outreach"]["actions"] != ["today", "let_go"]:
                sys.exit(f"the coach's message did not read back: {message}")
        if args.news:
            news = call("GET", "/news", None, token)
            if not news["enabled"] or len(news["items"]) < len(HEADLINES):
                sys.exit("no news: is the backend started with FEEDS_BASE_URL?")
    if args.low_morning:
        call("POST", "/health/samples", low_morning(today), token)
        if not call("GET", "/insights/recovery", None, token)["hasData"]:
            sys.exit("the recovery did not read back")
        lighter = call("GET", "/today/lighter", None, token)
        if not lighter["offered"]:
            sys.exit(f"no lighter day is offered: {lighter}")
    if args.checked_in:
        call("PUT", "/check-ins/today", {"mood": 4, "energy": 3}, token)
    # What the seeds earned is seen, or it would come up over the first screen of every flow.
    for award in call("GET", "/awards/unseen", None, token)["awards"]:
        call("POST", f"/awards/{award['id']}/seen", None, token)
    if args.unseen_award:
        call("POST", "/mind/journal", {"content": "Slept well, legs still heavy."}, token)
        waiting = [award["name"] for award in call("GET", "/awards/unseen", None, token)["awards"]]
        print(f"     waiting {waiting}")
        if len(waiting) != 1:
            sys.exit(f"one award should wait to be celebrated: {waiting}")


if __name__ == "__main__":
    main()
