"""Locks Jot's Content Security Policy to the exact code inside index.html.

The page's safety rule only lets scripts run whose fingerprint (SHA-256) is listed, so a snippet slipped in from
anywhere else can't run. Every change to a <script> in index.html changes its fingerprint, so run this after
every edit (before testing or uploading):

    python tools/update_csp.py

Fingerprints are taken with both LF and CRLF line endings, because Git on Windows may check the file out with
CRLF while GitHub Pages serves it with LF.
"""
import base64, hashlib, re, sys
from pathlib import Path

page = Path(__file__).resolve().parent.parent / "index.html"
html = page.read_text(encoding="utf-8")

scripts = re.findall(r"<script>(.*?)</script>", html, flags=re.S)       # inline scripts only (no src=)
if not scripts:
    sys.exit("no inline scripts found")

def sha(text):
    return "'sha256-" + base64.b64encode(hashlib.sha256(text.encode("utf-8")).digest()).decode() + "'"

hashes = []
for body in scripts:
    lf = body.replace("\r\n", "\n")
    for variant in (lf, lf.replace("\n", "\r\n")):
        h = sha(variant)
        if h not in hashes:
            hashes.append(h)

new_src = "script-src 'self' " + " ".join(hashes)
meta = re.search(r'(<meta http-equiv="Content-Security-Policy" content=")([^"]*)(")', html)
if not meta:
    sys.exit("no Content-Security-Policy meta tag")
policy = re.sub(r"script-src [^;]*", new_src, meta.group(2))
if policy == meta.group(2):
    print(f"already up to date ({len(scripts)} scripts)")
    sys.exit()
html = html[:meta.start(2)] + policy + html[meta.end(2):]
page.write_text(html, encoding="utf-8", newline="")
print(f"locked to {len(scripts)} scripts ({len(hashes)} fingerprints)")
