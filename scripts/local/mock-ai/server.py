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
    "overall_score": 85.0,
    "recognized_text": {
        "whisper": "technology is changing the market",
        "wav2vec": "tekhnology is changing the market",
    },
    "word_analysis": [
        {
            "answer": "technology",
            "submit": "teknology",
            "score": 82.0,
            "feedback": "second syllable stress needs work",
            "phonemes": [
                {"target": "t", "actual": "t", "score": 95.0, "feedback": ""},
                {"target": "ɛ", "actual": "ɛ", "score": 80.0, "feedback": ""},
                {"target": "k", "actual": "k", "score": 100.0, "feedback": ""},
            ],
        },
        {
            "answer": "market",
            "submit": "market",
            "score": 90.0,
            "feedback": "clear pronunciation",
            "phonemes": [
                {"target": "m", "actual": "m", "score": 100.0, "feedback": ""},
                {"target": "ɑ", "actual": "ɑ", "score": 85.0, "feedback": ""},
                {"target": "r", "actual": "r", "score": 88.0, "feedback": ""},
                {"target": "k", "actual": "k", "score": 92.0, "feedback": ""},
                {"target": "t", "actual": "t", "score": 90.0, "feedback": ""},
            ],
        },
    ],
    "grammar_check": {
        "original": "technology is changing the market",
        "corrected": "Technology is changing the market.",
        "score": 92.0,
        "errors": 1,
        "feedback": "capitalization and period",
    },
    "context_check": {
        "original": "technology is changing the market",
        "corrected": "technology is rapidly changing the market",
        "score": 88.0,
        "errors": 0,
        "feedback": "on topic",
    },
    "reference_answer": {
        "content": "Technology is rapidly changing the market.",
        "content_ko": "기술이 시장을 빠르게 바꾸고 있습니다.",
    },
    "word_usage": {
        "usage_rate": 75.0,
        "used_words": ["technology", "market"],
        "unused_words": [],
        "total_words": 2,
    },
    "feedback": {
        "strengths": ["clear consonants"],
        "improvements": ["work on vowel length"],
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
