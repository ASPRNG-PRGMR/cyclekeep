"""A read-only, loopback-only development server with an explicit asset allowlist."""

import argparse
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

from cyclekeep.demo import demo_data


STATIC = Path(__file__).resolve().parent.parent / "static"
ASSETS = {
    "/": ("index.html", "text/html; charset=utf-8"),
    "/static/app.css": ("app.css", "text/css; charset=utf-8"),
    "/static/app.js": ("app.js", "text/javascript; charset=utf-8"),
    "/static/model.js": ("model.js", "text/javascript; charset=utf-8"),
    "/favicon.svg": ("favicon.svg", "image/svg+xml"),
}


class PrototypeHandler(BaseHTTPRequestHandler):
    server_version = "CyclekeepPrototype"
    sys_version = ""

    def do_GET(self) -> None:
        self._get(head_only=False)

    def do_HEAD(self) -> None:
        self._get(head_only=True)

    def _get(self, head_only: bool) -> None:
        # Reject rebinding through arbitrary hostnames. Nothing is writable anyway.
        if self.headers.get("Host") not in {
            f"127.0.0.1:{self.server.server_port}",
            f"localhost:{self.server.server_port}",
        }:
            self._respond(403, b"Use the loopback URL printed in the terminal.", "text/plain", head_only)
            return
        path = urlsplit(self.path).path
        if path == "/api/demo":
            body = json.dumps(demo_data(), ensure_ascii=False).encode("utf-8")
            self._respond(200, body, "application/json; charset=utf-8", head_only)
        elif path in ASSETS:
            filename, content_type = ASSETS[path]
            self._respond(200, (STATIC / filename).read_bytes(), content_type, head_only)
        else:
            self._respond(404, b"Not found", "text/plain; charset=utf-8", head_only)

    def _respond(self, status: int, body: bytes, content_type: str, head_only: bool) -> None:
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
        self.send_header("Content-Security-Policy", (
            "default-src 'self'; script-src 'self'; style-src 'self'; "
            "img-src 'self' data:; connect-src 'self'; font-src 'self'; "
            "object-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
        ))
        self.end_headers()
        if not head_only:
            self.wfile.write(body)

    def log_message(self, format: str, *args: object) -> None:
        # Do not log URLs, query strings, or user-supplied headers.
        pass


def main() -> None:
    parser = argparse.ArgumentParser(description="Run the local Cyclekeep browser prototype.")
    parser.add_argument("--port", type=int, default=8000)
    args = parser.parse_args()
    if not 1 <= args.port <= 65535:
        parser.error("--port must be between 1 and 65535")
    try:
        server = ThreadingHTTPServer(("127.0.0.1", args.port), PrototypeHandler)
    except OSError as error:
        parser.exit(1, f"Cannot start Cyclekeep: {error}. Try --port 8001.\n")
    print(f"Cyclekeep prototype → http://127.0.0.1:{args.port}", flush=True)
    print("Synthetic data only. Refresh resets the simulation. Ctrl+C to stop.", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
