"""Optional single-owner API relay. Serve only behind an authenticated HTTPS endpoint."""
import http.client
import json
import os
import re
import secrets
import time
from collections import deque
from http.server import BaseHTTPRequestHandler, HTTPServer


def send(host, path, headers, body):
    connection = http.client.HTTPSConnection(host, timeout=20)
    try:
        connection.request("POST", path, json.dumps(body).encode(), headers)
        response = connection.getresponse()
        if response.status != 200:
            raise ValueError("Provider error")
        data = response.read(262145)
        if len(data) > 262144:
            raise ValueError("Oversized response")
        return json.loads(data)
    finally:
        connection.close()


def route(provider, prompt, env, post=send):
    if not isinstance(prompt, str) or not 1 <= len(prompt) <= 256 or not prompt.strip():
        raise ValueError("Invalid prompt")
    headers = {"Content-Type":"application/json"}
    if provider == "openai":
        headers["Authorization"] = "Bearer " + env["OPENAI_API_KEY"]
        data = post("api.openai.com", "/v1/responses", headers,
                    {"model":env["OPENAI_MODEL"],"input":prompt,"store":False,"max_output_tokens":512})
        parts = [part["text"] for message in data["output"] if message["type"] == "message"
                 for part in message["content"] if part["type"] == "output_text"]
    elif provider == "anthropic":
        headers.update({"x-api-key":env["ANTHROPIC_API_KEY"],"anthropic-version":"2023-06-01"})
        data = post("api.anthropic.com", "/v1/messages", headers,
                    {"model":env["ANTHROPIC_MODEL"],"max_tokens":512,
                     "messages":[{"role":"user","content":prompt}]})
        parts = [part["text"] for part in data["content"] if part["type"] == "text"]
    else:
        raise ValueError("Unrecognized provider")
    answer = "\n".join(parts).strip()
    if not answer or len(answer) > 4096:
        raise ValueError("Invalid answer")
    return answer


class Handler(BaseHTTPRequestHandler):
    timeout = 8
    def log_message(self, *args):
        pass

    def reply(self, code, payload=None):
        body = json.dumps(payload or {"error":"Unavailable"}).encode()
        self.send_response(code)
        self.send_header("Content-Type","application/json")
        self.send_header("Cache-Control","no-store")
        self.send_header("Content-Length",str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        if self.path != "/v1/ask":
            return self.reply(404)
        auth = self.headers.get("Authorization","").encode()
        if not secrets.compare_digest(auth, self.server.bearer):
            return self.reply(401)
        size = self.headers.get("Content-Length","")
        if (self.headers.get_content_type() != "application/json" or "Transfer-Encoding" in self.headers
            or not re.fullmatch("[0-9]{1,4}",size) or int(size)>4096):
            return self.reply(400)
        try:
            request = json.loads(self.rfile.read(int(size)))
            if (not isinstance(request,dict) or set(request) != {"prompt","provider"}
                or request["provider"] not in ("openai","anthropic")
                or not isinstance(request["prompt"],str) or not request["prompt"].strip()
                or len(request["prompt"])>256):
                raise ValueError()
        except (ValueError, RecursionError):
            return self.reply(400)
        now = time.monotonic()
        times = self.server.times
        while times and times[0] <= now-60:
            times.popleft()
        if len(times) >= 5:
            return self.reply(429)
        times.append(now)
        try:
            answer = self.server.ask(request["provider"], request["prompt"])
        except Exception:
            return self.reply(502)
        self.reply(200,{"answer":answer})


def make_server(token, ask, port=8787):
    if not re.fullmatch(r"[A-Za-z0-9_-]{32,128}",token):
        raise ValueError("Configure a random AURA_TOKEN")
    server = HTTPServer(("127.0.0.1",port), Handler)
    server.bearer = ("Bearer "+token).encode()
    server.times = deque()
    server.ask = ask
    return server


if __name__ == "__main__":
    with make_server(os.environ.get("AURA_TOKEN",""),lambda p,q:route(p,q,os.environ)) as app:
        app.serve_forever()
