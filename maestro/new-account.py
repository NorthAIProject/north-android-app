#!/usr/bin/env python3
"""Creates a throwaway account that has not checked in today, for the daily-loop and offline flows.

  maestro/new-account.py <email> <password-file> [--checked-in] [--consented] [--past-days N] [--briefing] [--base URL]

The password is generated into the file (mode 600) and never printed. The account
has finished onboarding. It is created on a local backend only: any other host is refused.
The API files check-ins for today only and the worker writes briefings, so --past-days
and --briefing write to the local database container (--db-container) directly. With 6
past days, today's check-in is the seventh in a row, which earns a moment card and a
rest day.
"""

import argparse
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
BRIEFING = "You slept well. A short run before lunch fits today."


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("email")
    parser.add_argument("password_file")
    parser.add_argument("--checked-in", action="store_true", help="file today's check-in, with no coach note")
    parser.add_argument("--consented", action="store_true", help="answer Allow to the AI data sharing question")
    parser.add_argument("--past-days", type=int, default=0, help="file a check-in on each of the N days before today")
    parser.add_argument("--briefing", action="store_true", help="file this morning's briefing from the coach")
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

    token = call(
        "POST",
        "/auth/signup",
        {
            "email": args.email,
            "password": password,
            "passwordConfirmation": password,
            "displayName": "Alex",
            "timezone": "Europe/London",
        },
    )["token"]
    call(
        "POST",
        "/onboarding",
        {"focusAreas": ["fitness", "sleep"], "coachingStyle": "supportive", "nearTermGoal": "Run a 10k"},
        token,
    )
    if args.consented:
        call("PUT", "/ai-consent", {"decision": "granted"}, token)
    if args.past_days or args.briefing:
        user = uuid.UUID(call("GET", "/me", None, token)["user"]["id"])
        today = "(now() AT TIME ZONE 'Europe/London')::date"
        sql = ""
        if args.past_days:
            sql += (
                "INSERT INTO check_ins (user_id, local_date, mood, energy) "
                f"SELECT '{user}', {today} - d, 4, 4 FROM generate_series(1, {args.past_days}) d;"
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
