from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from datetime import datetime, timezone
import os
import secrets

HOST = "0.0.0.0"
PORT = 8000
MAX_BYTES = 12 * 1024 * 1024
TOKEN = os.environ.get("CAMERA_LAB_TOKEN", "change-this-lab-token")

UPLOAD_DIR = Path(__file__).resolve().parent / "received"
UPLOAD_DIR.mkdir(parents=True, exist_ok=True)

class UploadHandler(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path != "/upload":
            self.send_error(404, "Not found")
            return

        supplied = self.headers.get("X-Lab-Token", "")
        if not secrets.compare_digest(supplied, TOKEN):
            self.send_error(401, "Invalid lab token")
            return

        if self.headers.get_content_type() != "image/jpeg":
            self.send_error(415, "Only image/jpeg is accepted")
            return

        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self.send_error(400, "Invalid Content-Length")
            return

        if length <= 0 or length > MAX_BYTES:
            self.send_error(413, "Image size must be between 1 byte and 12 MB")
            return

        data = self.rfile.read(length)
        if len(data) != length or not data.startswith(b"\xff\xd8\xff"):
            self.send_error(400, "Invalid JPEG data")
            return

        stamp = datetime.now(timezone.utc).strftime("%Y%m%d_%H%M%S_%f")
        destination = UPLOAD_DIR / f"camera_lab_{stamp}.jpg"
        destination.write_bytes(data)

        print(f"Received {len(data)} bytes -> {destination.name}")
        self.send_response(201)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.end_headers()
        self.wfile.write(b"Photo saved")

    def log_message(self, fmt, *args):
        print(f"{self.address_string()} - {fmt % args}")

if __name__ == "__main__":
    print(f"Camera Lab receiver listening on http://{HOST}:{PORT}/upload")
    print("Keep this server on a trusted local network. Do not port-forward it.")
    print("Set CAMERA_LAB_TOKEN to a private token before starting.")
    ThreadingHTTPServer((HOST, PORT), UploadHandler).serve_forever()
