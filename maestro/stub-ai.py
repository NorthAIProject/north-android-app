#!/usr/bin/env python3
"""A stand-in model on 127.0.0.1:8099, OpenAI-compatible, so the local backend runs the coach without a real key.

Point the backend at it:
  AI_PROVIDER_CHAIN=xai XAI_API_KEY=local XAI_BASE_URL=http://127.0.0.1:8099/v1

A coach turn (a streamed request that offers tools) is scripted by a word in the person's last message:
  water  asks to run log_water (a write, so the backend stops for approval), then confirms or accepts the refusal
  squat  looks up goblet-squat with get_exercise (read-only, so the reply carries an exercise card), then answers
  slow   sends a first sentence, waits 20 s, then the rest (Stop, backgrounding)
  fail   answers 500 (the backend refuses the turn before streaming: 503 "The coach is busy")
A training plan (a request for an answer with weeks_total) takes 8 s and is two bodyweight days, Monday and Friday,
under another name when the goal is "Run faster".
A meal plan (a request for an answer with days of meals) is chicken, potatoes and olive oil weighed to 94% of the target the
request names; "impossible" in the notes gets prose instead, three times over, which the backend refuses.
A sentence to log (a request for an answer with amount_ml) is read clause by clause: "200 g chicken breast" is a food,
"a cup of rice" one with a guessed weight, and the rest is handed back unread.
It also answers Anthropic's Messages API, which the backend uses for progress photos and nothing else here
(ANTHROPIC_API_KEY=local ANTHROPIC_BASE_URL=http://127.0.0.1:8099): an estimate is waist 84.5, hips 97 and no chest, a
comparison one sentence. A request without a photo is refused, so a flow also proves the photos were sent.
Everything else, coach turns included, gets the same two sentences (the check-in note, titles, briefings).
"""

import json
import uuid
import re
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

NOTE = "A week in a row, and your energy is holding. Keep today's run easy."
DECLINED = "The user declined this."
USAGE = {"prompt_tokens": 1, "completion_tokens": 1, "total_tokens": 2}
SLOW_PAUSE_S = 20
PLAN_PAUSE_S = 8


def exercise(name: str, slug: str) -> dict:
    return {
        "name": name,
        "sets": 3,
        "reps": "8-12",
        "rest_seconds": 60,
        "equipment": "none",
        "form_cues": "Slow on the way down.",
        "substitute": "",
        "catalog_slug": slug,
        "primary_muscles": ["chest"],
        "secondary_muscles": [],
        "stabilizer_muscles": [],
    }


PLAN = {
    "name": "Two days, no equipment",
    "rationale": "Two full days leave room to recover.",
    "weeks_total": 4,
    "days": [
        {"weekday": "Monday", "focus": "Upper body", "exercises": [exercise("Push-up", "push-up")]},
        {"weekday": "Friday", "focus": "Whole body", "exercises": [exercise("Push-up", "push-up")]},
    ],
}


def meal_plan(asked: str) -> str:
    """A plan the backend accepts: it checks every day against the target it wrote in the request."""
    if "impossible" in asked:
        return NOTE
    days, meals = map(int, re.search(r"exactly (\d+) different day\(s\), each with exactly (\d+) meals", asked).groups())
    target = re.search(r"protein (\d+) g, carbs (\d+) g, fat (\d+) g", asked).groups()
    protein, carbs, fat = (int(grams) * 0.94 for grams in target)
    # Per 100 g in the shared catalog: potatoes 2.5 / 21 / 0.1, chicken breast 31 / 0 / 3.5, olive oil 0 / 0 / 101.2.
    # "Rice" would not do: the backend looks at the first 8 names that hold the word, and Rice comes after them.
    potatoes = carbs / 0.21
    chicken = max(protein - potatoes * 0.025, 1) / 0.31
    oil = max(fat - potatoes * 0.001 - chicken * 0.035, 1) / 1.012
    portions = [("Chicken breast", chicken), ("Potatoes", potatoes), ("Olive oil", oil)]
    foods = [{"food": name, "grams": round(grams / meals, 1)} for name, grams in portions]
    return json.dumps(
        {
            "name": "Chicken and potatoes",
            "rationale": "Three foods you can weigh in a minute.",
            "days": [
                {
                    "label": f"Day {day + 1}",
                    "meals": [{"name": f"Meal {meal + 1}", "foods": foods, "alternatives": []} for meal in range(meals)],
                }
                for day in range(days)
            ],
        }
    )


NOTHING_LOGGED = {
    "source": "", "kind": "food", "confidence": "high", "amount_ml": 0, "minutes": 0, "quality": 0, "date": "",
    "habit": "", "weight": 0, "weight_unit": "", "mood": 0, "energy": 0, "notes": "", "food": "", "grams": 0,
}  # fmt: skip


def capture(said: str) -> str:
    items, unparsed = [], []
    for clause in filter(None, (c.strip() for c in re.split(r",| and ", said))):
        weighed = re.fullmatch(r"(\d+) ?g (?:of )?(.+)", clause)
        if weighed:
            items.append(NOTHING_LOGGED | {"source": clause, "food": weighed[2], "grams": int(weighed[1])})
        elif clause.startswith("a cup of "):
            food = clause.removeprefix("a cup of ")
            items.append(NOTHING_LOGGED | {"source": clause, "food": food, "grams": 158, "confidence": "low"})
        else:
            unparsed.append(clause)
    return json.dumps({"items": items, "unparsed": unparsed})


def structured(request: dict) -> str | None:
    """The answer to a request for JSON, told apart by a field of its schema, or None for any other."""
    schema = json.dumps(request.get("response_format", {}))
    asked = next((m["content"] for m in request.get("messages", []) if m.get("role") == "user"), "")
    asked = asked if isinstance(asked, str) else json.dumps(asked)
    if "weeks_total" in schema:
        time.sleep(PLAN_PAUSE_S)
        running = "Run faster" in json.dumps(request.get("messages", []))
        return json.dumps(PLAN | ({"name": "Two days, for runners"} if running else {}))
    if "alternatives" in schema and "rationale" in schema:
        return meal_plan(asked)
    if "amount_ml" in schema:
        return capture(asked)
    return None


def photo_reading(request: dict) -> str | None:
    """What the photos of a progress check are read as, or None when the request holds no photo."""
    parts = [part for message in request.get("messages", []) for part in message.get("content", [])]
    if not any(part.get("type") == "image" for part in parts):
        return None
    if "waist_cm" in json.dumps(request.get("output_config", {})):
        return json.dumps(
            {"notes": "Clear photos.", "confidence": "medium", "waist_cm": 84.5, "hips_cm": 97, "chest_cm": 0}
        )
    return json.dumps(
        {"limits": "", "confidence": "medium", "summary": "The waist looks a little narrower from the front."}
    )


def chunk(delta: dict, finish: str | None = None) -> str:
    body = {"choices": [{"index": 0, "delta": delta, "finish_reason": finish}]}
    if finish:
        body["usage"] = USAGE
    return f"data: {json.dumps(body)}\n\n"


def text_chunks(*parts: str) -> list[str]:
    return [chunk({"content": p}, "stop" if i == len(parts) - 1 else None) for i, p in enumerate(parts)]


def tool_call_chunks(name: str, arguments: dict) -> list[str]:
    """The call in two fragments, as real providers send it: the backend joins them by index."""
    args = json.dumps(arguments)
    half = len(args) // 2
    first = {"index": 0, "id": f"call_{uuid.uuid4().hex[:12]}", "type": "function", "function": {"name": name, "arguments": args[:half]}}
    return [
        chunk({"role": "assistant", "tool_calls": [first]}),
        chunk({"tool_calls": [{"index": 0, "function": {"arguments": args[half:]}}]}, "tool_calls"),
    ]


def script(request: dict) -> list[str] | None:
    """The scripted frames for a coach turn, None for the default note, or [] for a failure."""
    if not request.get("stream") or not request.get("tools"):
        return None
    messages = request.get("messages", [])
    # Only this turn counts: the backend replays earlier turns' tool messages with the history.
    last_user = max((i for i, m in enumerate(messages) if m.get("role") == "user"), default=-1)
    said = messages[last_user].get("content") if last_user >= 0 else ""
    if isinstance(said, list):  # a turn with a photo: text parts beside the image
        said = " ".join(p.get("text", "") for p in said if isinstance(p, dict) and p.get("type") == "text")
    said = said.lower() if isinstance(said, str) else ""
    turn = messages[last_user + 1 :]
    tool_result = next((m.get("content") or "" for m in reversed(turn) if m.get("role") == "tool"), None)

    def says(word: str) -> bool:
        return re.search(rf"\b{word}\b", said) is not None

    if says("water"):
        if tool_result is None:
            return tool_call_chunks("log_water", {"amount_ml": 250})
        if str(tool_result).startswith(DECLINED):
            return text_chunks("Okay, ", "I won't log it.")
        return text_chunks("Logged 250 ml ", "of water.")
    if says("squat"):
        if tool_result is None:
            return tool_call_chunks("get_exercise", {"slug": "goblet-squat"})
        return text_chunks("Try goblet squats: ", "chest up, ", "sit between your heels.")
    if says("slow"):
        return ["SLOW"]
    if says("fail"):
        return []
    return None


class Stub(BaseHTTPRequestHandler):
    def do_POST(self) -> None:
        request = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))) or b"{}")
        if self.path.endswith("/messages"):
            self.answer_messages(request)
            return
        frames = script(request)
        if frames == []:
            self.answer("application/json", json.dumps({"error": {"message": "stub failure"}}), status=500)
        elif frames == ["SLOW"]:
            self.stream_slowly()
        elif frames is not None:
            self.answer("text/event-stream", "".join(frames) + "data: [DONE]\n\n")
        elif request.get("stream"):
            self.answer("text/event-stream", "".join(text_chunks(NOTE)) + "data: [DONE]\n\n")
        else:
            says = structured(request) or NOTE
            choice = {"index": 0, "message": {"role": "assistant", "content": says}, "finish_reason": "stop"}
            self.answer("application/json", json.dumps({"model": "stub", "choices": [choice], "usage": USAGE}))

    def answer_messages(self, request: dict) -> None:
        says = photo_reading(request)
        if says is None:
            error = {"type": "invalid_request_error", "message": "stub: only progress photos are read here"}
            self.answer("application/json", json.dumps({"type": "error", "error": error}), status=400)
            return
        reply = {
            "id": f"msg_{uuid.uuid4().hex[:12]}",
            "type": "message",
            "role": "assistant",
            "model": request.get("model", "stub"),
            "content": [{"type": "text", "text": says}],
            "stop_reason": "end_turn",
            "stop_sequence": None,
            "usage": {"input_tokens": 1, "output_tokens": 1},
        }
        self.answer("application/json", json.dumps(reply))

    def stream_slowly(self) -> None:
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.end_headers()
        first, rest = text_chunks("Let me think about that. ", "Start with ten minutes, easy.")
        try:
            self.wfile.write(first.encode())
            self.wfile.flush()
            time.sleep(SLOW_PAUSE_S)
            self.wfile.write((rest + "data: [DONE]\n\n").encode())
        except (BrokenPipeError, ConnectionResetError):
            pass

    def answer(self, kind: str, body: str, status: int = 200) -> None:
        raw = body.encode()
        self.send_response(status)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def log_message(self, *args: object) -> None:
        pass


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 8099), Stub).serve_forever()
