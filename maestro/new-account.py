#!/usr/bin/env python3
"""Creates a throwaway account for the device flows, seeded with what each flow needs.

  maestro/new-account.py <email> <password-file> [--checked-in] [--consented] [--past-days N] [--briefing]
                         [--not-onboarded] [--friend] [--crew] [--plan] [--history N] [--base URL]

The password is generated into the file (mode 600) and never printed. The account
has finished onboarding unless --not-onboarded. It is created on a local backend only:
any other host is refused. --friend signs up a second account (the email with
"+friend" before the @, same password) and the two follow each other; --crew starts a
crew, joined by the friend when there is one; --plan saves a three-day training plan
from an import draft (no model); --history N syncs N past days of weight, steps, sleep
through the health sync, as the iPhone does, and a run every other day.
The API files check-ins and sleep for today only and the worker writes briefings, so
--past-days, --briefing and the sleep logs of --history write to the local database
container (--db-container) directly. With 6
past days, today's check-in is the seventh in a row, which earns a moment card and a
rest day.
"""

import argparse
import datetime
import json
import os
import secrets
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

LOCAL = {"localhost", "127.0.0.1"}
PLAN = {
    "name": "Three-day strength",
    "unparsed": [],
    "days": [
        {
            "label": label,
            "weekday": weekday,
            "exercises": [
                {"name": name, "sets": 3, "reps": "8", "load": "", "restSeconds": 90, "notes": ""}
                for name in names
            ],
        }
        for label, weekday, names in [
            ("Push", "Monday", ["Bench press", "Overhead press"]),
            ("Pull", "Wednesday", ["Barbell row", "Pull-up"]),
            ("Legs", "Friday", ["Back squat", "Romanian deadlift"]),
        ]
    ],
}
BRIEFING = "You slept well. A short run before lunch fits today."


def history(days: int) -> tuple[dict, list[dict]]:
    """Past days: weight, steps and a night's sleep as the iPhone's health sync sends them, and a run logged every
    other day (the local deployment's health sync takes no workouts)."""
    today = datetime.datetime.now(datetime.timezone.utc).replace(hour=7, minute=0, second=0, microsecond=0)
    readings, runs = [], []
    for d in range(1, days + 1):
        morning = today - datetime.timedelta(days=d)
        stamp = morning.isoformat().replace("+00:00", "Z")
        readings += [
            {"metric": "body_mass", "value": round(72.0 + d * 0.05, 2), "unit": "kg", "startedAt": stamp},
            {"metric": "steps", "value": 7000 + (d % 4) * 1000, "unit": "count", "startedAt": stamp},
            {"metric": "sleep_asleep", "value": 430 + (d % 3) * 10, "unit": "min", "startedAt": stamp},
        ]
        if d % 2 == 0:
            start = (morning + datetime.timedelta(hours=11)).isoformat().replace("+00:00", "Z")
            runs.append({"activityCode": "running_9_8kmh", "startedAt": start, "durationMinutes": 35, "distanceKm": 6.0})
    return {"readings": readings}, runs


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("email")
    parser.add_argument("password_file")
    parser.add_argument("--checked-in", action="store_true", help="file today's check-in, with no coach note")
    parser.add_argument("--consented", action="store_true", help="answer Allow to the AI data sharing question")
    parser.add_argument("--past-days", type=int, default=0, help="file a check-in on each of the N days before today")
    parser.add_argument("--briefing", action="store_true", help="file this morning's briefing from the coach")
    parser.add_argument("--not-onboarded", action="store_true", help="stop after sign-up, before onboarding")
    parser.add_argument("--friend", action="store_true", help="a second account; the two follow each other")
    parser.add_argument("--crew", action="store_true", help="a crew this account owns, joined by the friend")
    parser.add_argument("--plan", action="store_true", help="a three-day training plan, saved from an import draft")
    parser.add_argument("--history", type=int, default=0, help="N past days of weight, steps, sleep and runs")
    parser.add_argument("--db-container", default="north-client-pinned-postgres-1")
    parser.add_argument("--base", default="http://localhost:8090")
    args = parser.parse_args()

    if urllib.parse.urlsplit(args.base).hostname not in LOCAL:
        sys.exit("refused: throwaway accounts are for a local backend only")
    if not os.path.exists(args.password_file):
        with os.fdopen(os.open(args.password_file, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w") as f:
            f.write(secrets.token_urlsafe(18) + "-9a")
    with open(args.password_file) as f:
        password = f.read().strip()

    def call(method: str, path: str, body: dict | None, token: str | None = None) -> dict:
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = "Bearer " + token
        request = urllib.request.Request(
            args.base + "/api/v1" + path,
            method=method,
            data=None if body is None else json.dumps(body).encode(),
            headers=headers,
        )
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                raw = response.read().decode()
        except urllib.error.HTTPError as e:
            sys.exit(f"{method} {path}: {e.code} {e.read().decode()[:200]}")
        print(f"ok   {method} {path}")
        return json.loads(raw) if raw.strip().startswith("{") else {}

    def signup(email: str, name: str) -> str:
        body = {
            "email": email,
            "password": password,
            "passwordConfirmation": password,
            "displayName": name,
            "timezone": "Europe/London",
        }
        token = call("POST", "/auth/signup", body)["token"]
        if not args.not_onboarded or email != args.email:
            onboarding = {"focusAreas": ["fitness", "sleep"], "coachingStyle": "supportive", "nearTermGoal": "Run a 10k"}
            call("POST", "/onboarding", onboarding, token)
        return token

    def handle(token: str, prefix: str) -> str:
        name = prefix + secrets.token_hex(3)
        call("PUT", "/social/handle", {"handle": name}, token)
        return name

    token = signup(args.email, "Alex")
    friend = None
    if args.friend:
        local, _, domain = args.email.partition("@")
        friend = signup(f"{local}+friend@{domain}", "Sam")
        mine, theirs = handle(token, "alex_"), handle(friend, "sam_")
        call("POST", "/follows", {"handle": theirs}, token)
        call("POST", "/follows", {"handle": mine}, friend)
    if args.crew:
        crew = call("POST", "/crews", {"name": "Morning runners"}, token)
        if friend:
            call("POST", "/crews/join/" + crew["joinUrl"].rstrip("/").rsplit("/", 1)[-1], None, friend)
    if args.plan:
        call("POST", "/training/import", PLAN, token)
    if args.history:
        samples, runs = history(args.history)
        biometrics = {"weightKg": 72.0, "heightCm": 178, "dateOfBirth": "1990-04-12", "sex": "male"}
        call("PUT", "/calculator/biometrics", biometrics, token)
        call("POST", "/health/samples", samples, token)
        for run in runs:
            call("POST", "/activity/log", run, token)
    if args.consented:
        call("PUT", "/ai-consent", {"decision": "granted"}, token)
    if args.past_days or args.briefing or args.history:
        user = uuid.UUID(call("GET", "/me", None, token)["user"]["id"])
        today = "(now() AT TIME ZONE 'Europe/London')::date"
        sql = ""
        if args.past_days:
            sql += (
                "INSERT INTO check_ins (user_id, local_date, mood, energy) "
                f"SELECT '{user}', {today} - d, 4, 4 FROM generate_series(1, {args.past_days}) d;"
            )
        if args.history:
            sql += (
                "INSERT INTO sleep_logs (user_id, local_date, duration_minutes, quality, bedtime, wake_time) "
                f"SELECT '{user}', {today} - d, 430 + (d % 3) * 10, 4, '23:10', '06:50' "
                f"FROM generate_series(1, {args.history}) d;"
            )
        if args.briefing:
            sql += (
                "INSERT INTO reports (user_id, kind, period_start, period_end, title, body, status, generated_at) "
                f"VALUES ('{user}', 'daily', {today}, {today}, 'Today', '{BRIEFING}', 'ready', now());"
            )
        psql = ["docker", "exec", args.db_container, "psql", "-q", "-v", "ON_ERROR_STOP=1", "-U", "north", "-d", "north"]
        subprocess.run([*psql, "-c", sql], check=True)
        print("ok   rows written to the local database")
    if args.checked_in:
        call("PUT", "/check-ins/today", {"mood": 4, "energy": 3}, token)


if __name__ == "__main__":
    main()
