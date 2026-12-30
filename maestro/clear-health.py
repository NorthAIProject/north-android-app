#!/usr/bin/env python3
"""Deletes what the installed test build saved in Health Connect, through Health Connect's own screens (Android 17).

A test build cannot be asked to: what it saved belongs to the person. Only for an emulator, never a phone somebody uses.

    python3 maestro/clear-health.py
"""

import os
import re
import subprocess
import sys
import time

ADB = [os.environ.get("ADB", "adb"), "shell"]


def shell(*words: str) -> str:
    return subprocess.run([*ADB, *words], capture_output=True, text=True).stdout


def find(label: str) -> tuple[int, int] | None:
    """The middle of the element that reads as `label`."""
    shell("uiautomator", "dump", "/sdcard/window.xml")
    # Health Connect writes its own name with a space that does not break.
    screen = shell("cat", "/sdcard/window.xml").replace("\u00a0", " ")
    for node in re.findall(r"<node [^>]*>", screen):
        if f' text="{label}"' in node or f' content-desc="{label}"' in node:
            left, top, right, bottom = map(int, re.findall(r"\d+", node.split('bounds="')[1])[:4])
            if bottom > top:
                return (left + right) // 2, (top + bottom) // 2
    return None


def tap(label: str, scroll: bool = False) -> None:
    for _ in range(6):
        if at := find(label):
            shell("input", "tap", *map(str, at))
            time.sleep(2)
            return
        if scroll:
            shell("input", "swipe", "500", "1900", "500", "700")
        time.sleep(1)
    sys.exit(f"FAIL: '{label}' is not on the screen; is there anything to delete?")


if shell("getprop", "ro.kernel.qemu").strip() != "1" and shell("getprop", "ro.boot.qemu").strip() != "1":
    sys.exit("FAIL: this is not an emulator")
shell("am", "force-stop", "com.google.android.healthconnect.controller")
shell("am", "start", "-a", "android.health.connect.action.HEALTH_HOME_SETTINGS")
time.sleep(4)
tap("Rumosol", scroll=True)
tap("See app data", scroll=True)
for step in ("Enter deletion", "Select all", "Delete data", "Delete"):
    tap(step)
for _ in range(10):
    if find("Data deleted from Health Connect"):
        shell("input", "keyevent", "HOME")
        sys.exit(print("cleared"))
    time.sleep(1)
sys.exit("FAIL: Health Connect did not say that it is deleted")
