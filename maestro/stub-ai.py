#!/usr/bin/env python3
"""A stand-in OpenAI-compatible model on 127.0.0.1:8099, so the local backend writes a coach note without a real key.

Answers every chat completion with the same two sentences. Point the backend at it:
  AI_PROVIDER_CHAIN=xai XAI_API_KEY=local XAI_BASE_URL=http://127.0.0.1:8099/v1
"""

import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

NOTE = "Three days in a row, and your energy is holding. Keep today's run easy."


class Stub(BaseHTTPRequestHandler):
    def do_POST(self) -> None:
        request = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))) or b"{}")
        usage = {"prompt_tokens": 1, "completion_tokens": 1, "total_tokens": 2}
        if request.get("stream"):
            chunk = {"choices": [{"index": 0, "delta": {"content": NOTE}, "finish_reason": "stop"}], "usage": usage}
            self.answer("text/event-stream", f"data: {json.dumps(chunk)}\n\ndata: [DONE]\n\n")
        else:
            choice = {"index": 0, "message": {"role": "assistant", "content": NOTE}, "finish_reason": "stop"}
            self.answer("application/json", json.dumps({"model": "stub", "choices": [choice], "usage": usage}))

    def answer(self, kind: str, body: str) -> None:
        raw = body.encode()
        self.send_response(200)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def log_message(self, *args: object) -> None:
        pass


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 8099), Stub).serve_forever()
