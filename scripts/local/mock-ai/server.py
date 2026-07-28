#!/usr/bin/env python3
import json
import os
import random
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.getenv("PORT", "8000"))
DELAY_MS = int(os.getenv("DELAY_MS", "0"))
JITTER_PCT = int(os.getenv("JITTER_PCT", "0"))

RESPONSE = {
    "category_similarity_score": 88.0,
    "grammar_score": 92.0,
    "keyword_usage_score": 75.0,
    "pronunciation_score": 85.0,
    "reference_answer": "Technology is rapidly changing the market.",
    "words_used": "technology,market",
    "phonemes": {
        "t": 97.5, "k": 100.0, "ae": 95.0, "n": 80.0,
        "m": 100.0, "r": 92.0, "aa": 85.0,
    },
}


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        if length:
            self.rfile.read(length)
        if DELAY_MS:
            delay = DELAY_MS
            if JITTER_PCT:
                delay *= 1 + random.uniform(-JITTER_PCT, JITTER_PCT) / 100
            time.sleep(delay / 1000)
        body = json.dumps(RESPONSE).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    print(f"mock-ai listening on :{PORT} (DELAY_MS={DELAY_MS}, JITTER_PCT={JITTER_PCT})")
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()