"""Serves index.html on 127.0.0.1:8766 and saves the rendered sprite sheets into the app's resources."""
import re
from http.server import HTTPServer, SimpleHTTPRequestHandler
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "app/src/main/res/drawable-nodpi"


class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(HERE), **kwargs)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def do_POST(self):
        match = re.fullmatch(r"/save/(bud_[a-z0-9_]+\.webp)", self.path)
        if not match:
            self.send_error(404)
            return
        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / match[1]).write_bytes(self.rfile.read(int(self.headers["Content-Length"])))
        self.send_response(204)
        self.end_headers()


HTTPServer(("127.0.0.1", 8766), Handler).serve_forever()
