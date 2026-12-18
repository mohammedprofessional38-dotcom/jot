# Serves Jot at http://localhost:8040 with no window (used by launch.vbs and start.bat).
# Safety: it answers only this PC (127.0.0.1), only when asked by the name localhost / 127.0.0.1 (so a web page
# can't trick the browser into reaching it under another name), and it hands out only the app's own files.
# Everything else in the folder (the Android signing key, project notes, the git folder) stays private.
import functools, http.server, os, sys
sys.stdout = sys.stderr = open(os.devnull, "w")   # a windowless Python has nowhere to print
here = os.path.dirname(os.path.abspath(__file__))

ALLOWED_FILES = {"/", "/index.html", "/sw.js", "/manifest.webmanifest", "/download/jot.apk",
                 "/preview/", "/preview/index.html"}   # the copy used to show changes before they are applied
ALLOWED_FOLDERS = ("/icons/",)
ALLOWED_HOSTS = {"localhost:8040", "127.0.0.1:8040"}

class AppOnly(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def _allowed(self):
        path = self.path.split("?", 1)[0].split("#", 1)[0]
        if ".." in path or "\\" in path:
            return False
        if self.headers.get("Host", "") not in ALLOWED_HOSTS:
            return False
        return path in ALLOWED_FILES or (path.startswith(ALLOWED_FOLDERS) and not path.endswith("/")
                                         and not path.endswith(".py"))

    def do_GET(self):
        if not self._allowed():
            self.send_error(404)
            return
        super().do_GET()

    def do_HEAD(self):
        if not self._allowed():
            self.send_error(404)
            return
        super().do_HEAD()

    def list_directory(self, path):          # never show folder contents
        self.send_error(404)
        return None

http.server.ThreadingHTTPServer(("127.0.0.1", 8040), functools.partial(AppOnly, directory=here)).serve_forever()
