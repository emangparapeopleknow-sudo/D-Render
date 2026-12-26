import json
import os
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

WEEK_SECONDS = 7 * 24 * 60 * 60
WEEKLY_COINS = 10_000
PS3_RENDER_COST = 150
AI_AUDIT_COST = 2_000
USERS = {}


def get_user(user_id: str):
    now = time.time()
    rec = USERS.get(user_id)
    if not rec or now >= rec["reset_at"]:
        rec = {"balance": WEEKLY_COINS, "reset_at": now + WEEK_SECONDS}
        USERS[user_id] = rec
    return rec


def call_upstream(messages, model=None):
    base_url = os.environ.get("UPSTREAM_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai").rstrip("/")
    api_key = os.environ.get("UPSTREAM_API_KEY", "").strip()
    mdl = model or os.environ.get("UPSTREAM_MODEL", "gemini-3.5-flash-lite")
    if not api_key:
        raise RuntimeError("UPSTREAM_API_KEY belum diset.")
    payload = json.dumps({"model": mdl, "messages": messages, "temperature": 0.6}).encode("utf-8")
    req = urllib.request.Request(
        f"{base_url}/chat/completions",
        data=payload,
        headers={"Content-Type": "application/json", "Authorization": f"Bearer {api_key}"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=90) as resp:
        return json.loads(resp.read().decode("utf-8"))


class Handler(BaseHTTPRequestHandler):
    def _send(self, code, data):
        raw = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        if self.path.startswith("/health"):
            return self._send(200, {"status": "ok", "service": "drender-backend-v0.2"})
        if self.path.startswith("/coins"):
            return self._send(200, get_user(self.headers.get("X-User-Id", "guest")))
        return self._send(404, {"error": "Not found"})

    def do_POST(self):
        if not self.path.startswith("/v1/chat/completions"):
            return self._send(404, {"error": "Not found"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            body = json.loads(self.rfile.read(length).decode("utf-8") or "{}")
        except Exception:
            return self._send(400, {"error": "JSON tidak valid"})

        uid = self.headers.get("X-User-Id", "guest")
        mode = body.get("mode", "generate")
        style_tier = body.get("style_tier", "ps1_photobash")
        cost = AI_AUDIT_COST if mode == "audit" else (PS3_RENDER_COST if style_tier == "ps3_semi" else 0)
        user = get_user(uid)
        if user["balance"] < cost:
            return self._send(402, {"error": f"Koin tidak cukup (butuh {cost} Koin).", "balance": user["balance"]})

        try:
            result = call_upstream(body.get("messages", []), body.get("model"))
            user["balance"] -= cost
            result["drender_balance"] = user["balance"]
            return self._send(200, result)
        except Exception as e:
            return self._send(500, {"error": str(e)})


if __name__ == "__main__":
    port = int(os.environ.get("PORT", "8080"))
    print(f"D-Render backend proxy v0.2 aktif di http://0.0.0.0:{port}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", port), Handler).serve_forever()
