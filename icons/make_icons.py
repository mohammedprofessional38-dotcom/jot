"""Jot icon: an angled pen stroke. Draws the stroke as a polygon (so it is the same shape in the SVG preview
and in the PNGs), and renders PNGs by drawing 8x larger and shrinking, so edges are smooth but sharp."""
import math, os, sys

def stroke(cx0, cy0, cx1, cy1, bend, width, n=120, head=0.18):
    """A pen stroke from (cx0,cy0) to (cx1,cy1): a gentle curve, a firm rounded start where the pen lands,
    full width through the middle, and a long taper where the pen lifts off."""
    mx, my = (cx0 + cx1) / 2, (cy0 + cy1) / 2
    dx, dy = cx1 - cx0, cy1 - cy0
    L = math.hypot(dx, dy); nx, ny = -dy / L, dx / L
    qx, qy = mx + nx * bend, my + ny * bend            # control point of the curve
    def pt(t):
        a, b, c = (1 - t) ** 2, 2 * (1 - t) * t, t * t
        return a * cx0 + b * qx + c * cx1, a * cy0 + b * qy + c * cy1
    def w(t):
        if t < head: return width * math.sqrt(1 - ((head - t) / head) ** 2)   # round pen landing
        u = (t - head) / (1 - head)
        return width * (1 - u ** 1.8)                                           # long tapering lift-off
    left, right = [], []
    for i in range(n + 1):
        t = i / n
        x, y = pt(t)
        x2, y2 = pt(min(1, t + 1e-3)) if t < 1 else pt(t)
        x1, y1 = pt(max(0, t - 1e-3))
        tx, ty = x2 - x1, y2 - y1; tl = math.hypot(tx, ty) or 1
        ox, oy = -ty / tl, tx / tl
        h = w(t) / 2
        left.append((x + ox * h, y + oy * h)); right.append((x - ox * h, y - oy * h))
    return left + right[::-1]

# three directions, all on a 512 canvas
VARIANTS = {
    "a": dict(name="Ember stroke on night", bg="#161513", ink="#E07A36",
              s=stroke(128, 362, 392, 156, -34, 74)),
    "b": dict(name="Ink stroke on ivory", bg="#F4EEE2", ink="#1E1B18", dot="#C06326",
              s=stroke(128, 362, 392, 156, -34, 74)),
    "c": dict(name="Steeper, with an ember full stop", bg="#161513", ink="#EFE9DE", dot="#E07A36",
              s=stroke(150, 384, 360, 128, -40, 70)),
}

def svg(v, size=200, radius=True):
    pts = " ".join(f"{x:.1f},{y:.1f}" for x, y in v["s"])
    dot = f'<circle cx="388" cy="372" r="26" fill="{v["dot"]}"/>' if v.get("dot") else ""
    r = 'rx="114"' if radius else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="{size}" height="{size}">'
            f'<rect width="512" height="512" {r} fill="{v["bg"]}"/><polygon points="{pts}" fill="{v["ink"]}"/>{dot}</svg>')

def png(v, size, path, pad=0.0, transparent=False):
    """pad shrinks the drawing toward the centre (for the maskable icon's safe zone)."""
    from PIL import Image, ImageDraw
    S = 8; big = size * S
    im = Image.new("RGBA", (big, big), (0, 0, 0, 0) if transparent else v["bg"]); d = ImageDraw.Draw(im)
    k = big / 512 * (1 - pad); off = big * pad / 2
    d.polygon([(off + x * k, off + y * k) for x, y in v["s"]], fill=v["ink"])
    if v.get("dot"):
        cx, cy, r = off + 388 * k, off + 372 * k, 26 * k
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=v["dot"])
    im.resize((size, size), Image.LANCZOS).save(path)

if __name__ == "__main__":
    if sys.argv[1:2] == ["android"]:
        # Android launcher icons: an adaptive icon (warm black background colour + this transparent foreground,
        # the drawing inside the 72dp of 108dp that every launcher mask shows) and a plain one for Android 7.
        v = VARIANTS[sys.argv[2] if len(sys.argv) > 2 else "a"]
        res = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "android", "res")
        for name, dp in {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}.items():
            d = os.path.join(res, f"mipmap-{name}"); os.makedirs(d, exist_ok=True)
            png(v, round(108 * dp), os.path.join(d, "ic_launcher_foreground.png"), pad=1 - 72 / 108, transparent=True)
            png(v, round(48 * dp), os.path.join(d, "ic_launcher.png"))
        print("android icons written")
    elif sys.argv[1:] == ["preview"]:
        out = os.path.expanduser("~/OneDrive/Desktop/Jot/preview/icons.html")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        cards = "".join(f'''<figure><div class="big">{svg(v, 200)}</div>
          <div class="small">{svg(v, 60)}{svg(v, 32)}{svg(v, 16)}</div><figcaption>{k.upper()} · {v["name"]}</figcaption></figure>'''
          for k, v in VARIANTS.items())
        open(out, "w", encoding="utf-8").write(f'''<!DOCTYPE html><meta charset="utf-8"><title>Jot icon options</title>
<style>body{{margin:0;padding:32px;background:#2a2826;color:#efe9de;font:15px system-ui;display:flex;flex-wrap:wrap;gap:32px;justify-content:center}}
figure{{margin:0;display:flex;flex-direction:column;align-items:center;gap:16px}}.small{{display:flex;align-items:flex-end;gap:16px}}
figcaption{{color:#aaa398}}</style>{cards}''')
        print("preview written")
    else:
        k = sys.argv[1]; v = VARIANTS[k]
        icons = os.path.expanduser("~/OneDrive/Desktop/Jot/icons")
        png(v, 192, f"{icons}/icon-192.png"); png(v, 512, f"{icons}/icon-512.png")
        png(v, 180, f"{icons}/apple-touch-icon.png"); png(v, 512, f"{icons}/icon-maskable-512.png", pad=0.2)
        from PIL import Image
        sizes = [16, 20, 24, 32, 40, 48, 64, 128, 256]
        frames = []
        for s in sizes:
            p = f"{icons}/_ico{s}.png"; png(v, s, p); frames.append(Image.open(p).copy()); os.remove(p)
        frames[-1].save(f"{icons}/app.ico", sizes=[(s, s) for s in sizes], append_images=frames[:-1])
        print("icons written")
