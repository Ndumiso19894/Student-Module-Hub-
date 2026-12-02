#!/usr/bin/env python3
"""Student Module Hub 2.0 — premium asset processing pipeline.

Converts the generated PNG masters in student_module_hub_assets/masters/ into
the delivery set specified by the asset brief:
  - exact pixel dimensions (cover-resize with the correct anchor)
  - transparent background where the artwork allows a clean cutout
  - high-quality compressed WebP
  - manifest (JSON + Markdown) and a labelled contact sheet

Run:  /path/to/python assets2/…  (Pillow required)
      python3 student_module_hub_assets/process_assets.py
Exit code 0 = all checks pass.
"""
from collections import deque
import json
import os
import sys

from PIL import Image, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
MASTERS = os.path.join(HERE, "masters")

# name -> (width, height, cutout?, vertical anchor)
SPECS = [
    ("smh_splash_background", 1440, 2560, False, "top"),
    ("smh_dashboard_hero", 1600, 900, False, "center"),
    ("smh_illustration_modules", 1024, 1024, True, "center"),
    ("smh_illustration_materials", 1024, 1024, True, "center"),
    ("smh_illustration_assignments", 1024, 1024, True, "center"),
    ("smh_illustration_community", 1024, 1024, True, "center"),
    ("smh_empty_study", 1024, 1024, True, "center"),
    ("smh_student_support", 1024, 1024, True, "center"),
]

PURPOSE = {
    "smh_splash_background": "Splash / welcome background (branding space kept in the upper area)",
    "smh_dashboard_hero": "Home dashboard hero banner (negative space on the right)",
    "smh_illustration_modules": "Modules category illustration",
    "smh_illustration_materials": "Study materials category illustration",
    "smh_illustration_assignments": "Assignments category illustration",
    "smh_illustration_community": "Student community category illustration",
    "smh_empty_study": "Empty state / study motivation illustration",
    "smh_student_support": "Student support screen illustration",
}

PALETTE = {
    "deep_navy": "#071B35", "secondary_navy": "#102B4C",
    "champagne_gold": "#D6AD55", "soft_gold": "#E9C982",
    "white": "#FFFFFF", "teal": "#176B60",
}


def cover(im, w, h, anchor):
    """Scale to fill (w, h), then crop: centred horizontally, anchored vertically."""
    sw, sh = im.size
    scale = max(w / sw, h / sh)
    nw, nh = max(w, round(sw * scale)), max(h, round(sh * scale))
    im = im.resize((nw, nh), Image.LANCZOS)
    x = (nw - w) // 2
    y = 0 if anchor == "top" else (nh - h) // 2
    return im.crop((x, y, x + w, y + h))


def near_white(p):
    r, g, b = p[0], p[1], p[2]
    return min(r, g, b) >= 230 and (max(r, g, b) - min(r, g, b)) <= 20


def cutout(im):
    """Remove the near-white studio background via flood fill from the borders.

    Returns (image, transparent?, removed_fraction). Only accepts the cutout
    when a plausible share of the canvas was background; otherwise the
    artwork is kept opaque (background is then part of the composition).
    """
    im = im.convert("RGBA")
    w, h = im.size
    px = im.load()
    visited = bytearray(w * h)
    background = bytearray(w * h)
    queue = deque()

    def enqueue(x, y):
        i = y * w + x
        if not visited[i]:
            visited[i] = 1
            queue.append((x, y))

    for x in range(w):
        enqueue(x, 0)
        enqueue(x, h - 1)
    for y in range(h):
        enqueue(0, y)
        enqueue(w - 1, y)

    while queue:
        x, y = queue.popleft()
        i = y * w + x
        if background[i]:
            pass
        if not near_white(px[x, y]):
            continue
        background[i] = 1
        if x + 1 < w:
            enqueue(x + 1, y)
        if x > 0:
            enqueue(x - 1, y)
        if y + 1 < h:
            enqueue(x, y + 1)
        if y > 0:
            enqueue(x, y - 1)

    fraction = sum(background) / float(w * h)
    if not (0.15 <= fraction <= 0.75):
        return im.convert("RGB"), False, fraction

    alpha = Image.new("L", (w, h), 255)
    ap = alpha.load()
    for i in range(w * h):
        if background[i]:
            ap[i % w, i // w] = 0
    # Feather the cut edge so the silhouette stays smooth on any background.
    alpha = alpha.filter(ImageFilter.GaussianBlur(1.2))
    im.putalpha(alpha)
    return im, True, fraction


def main():
    results = []
    for name, w, h, want_cutout, anchor in SPECS:
        src = os.path.join(MASTERS, name + ".png")
        im = Image.open(src).convert("RGB")
        im = cover(im, w, h, anchor)
        transparent = False
        fraction = 0.0
        if want_cutout:
            im, transparent, fraction = cutout(im)
        out = os.path.join(HERE, name + ".webp")
        if transparent:
            im.save(out, "WEBP", quality=90, method=6)
        else:
            im.convert("RGB").save(out, "WEBP", quality=88, method=6)
        size_kb = os.path.getsize(out) // 1024
        results.append({
            "filename": name + ".webp",
            "dimensions": f"{w} x {h}",
            "width": w, "height": h,
            "format": "WebP (lossy, quality 90, alpha)" if transparent else "WebP (lossy, quality 88)",
            "file_size_kb": size_kb,
            "background": "transparent" if transparent else "opaque (part of the composition)",
            "removed_background_fraction": round(fraction, 3),
            "purpose": PURPOSE[name],
            "master": f"masters/{name}.png",
        })
        print(f"ok   {name + '.webp':34s} {w}x{h}  {size_kb:4d} KB  "
              f"{'alpha' if transparent else 'opaque'} (bg {fraction:.0%})")

    # ---- manifest -----------------------------------------------------------
    with open(os.path.join(HERE, "MANIFEST.json"), "w") as fh:
        json.dump({
            "collection": "Student Module Hub 2.0 - original visual asset collection",
            "style": "Inspirational Navy & Gold - Concept 6 (premium photographic / 3D editorial)",
            "palette": PALETTE,
            "generated": "2026-12-02",
            "original": "All eight images are original generated artwork. No stock photography, "
                        "no third-party brand marks, no attribution required.",
            "assets": results,
        }, fh, indent=2)

    lines = [
        "# Student Module Hub 2.0 - Visual Asset Manifest",
        "",
        "Original generated artwork (no stock images, no third-party branding, no attribution required).",
        "Visual identity: Inspirational Navy & Gold - Concept 6.",
        "",
        "| File | Dimensions | Format | Size | Background | Purpose |",
        "|---|---|---|---|---|---|",
    ]
    for r in results:
        lines.append(
            f"| {r['filename']} | {r['dimensions']} | {r['format']} | "
            f"{r['file_size_kb']} KB | {r['background']} | {r['purpose']} |"
        )
    lines += [
        "",
        "Palette: deep navy #071B35, secondary navy #102B4C, champagne gold #D6AD55, "
        "soft gold #E9C982, white #FFFFFF, restrained teal #176B60.",
        "",
        "PNG generation masters are kept in `masters/` for future re-processing; "
        "`process_assets.py` reproduces this whole set from the masters.",
        "A labelled overview of all eight assets is in `smh_contact_sheet.jpg`.",
    ]
    with open(os.path.join(HERE, "MANIFEST.md"), "w") as fh:
        fh.write("\n".join(lines) + "\n")

    # ---- contact sheet -------------------------------------------------------
    tile_w, tile_h, label_h, gap = 340, 300, 34, 18
    cols, rows = 4, 2
    sheet = Image.new("RGB", (
        cols * tile_w + (cols + 1) * gap,
        rows * (tile_h + label_h) + (rows + 1) * gap,
    ), (255, 255, 255))
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 15)
    except Exception:
        font = ImageFont.load_default()
    from PIL import ImageDraw
    draw = ImageDraw.Draw(sheet)
    for index, r in enumerate(results):
        col, row = index % cols, index // cols
        x0 = gap + col * (tile_w + gap)
        y0 = gap + row * (tile_h + label_h + gap)
        im = Image.open(os.path.join(HERE, r["filename"]))
        if im.mode == "RGBA":
            canvas = Image.new("RGB", im.size, (255, 255, 255))
            canvas.paste(im, mask=im.split()[3])
            im = canvas
        im.thumbnail((tile_w, tile_h), Image.LANCZOS)
        ox = x0 + (tile_w - im.size[0]) // 2
        oy = y0 + (tile_h - im.size[1]) // 2
        sheet.paste(im, (ox, oy))
        draw.text((x0, y0 + tile_h + 8), f"{r['filename']}  {r['dimensions']}", fill=(16, 24, 40), font=font)
    sheet.save(os.path.join(HERE, "smh_contact_sheet.jpg"), "JPEG", quality=88)
    print("contact sheet:", sheet.size)

    # ---- verification --------------------------------------------------------
    failures = []
    for name, w, h, _, _ in SPECS:
        path = os.path.join(HERE, name + ".webp")
        if not os.path.getsize(path) > 0:
            failures.append(f"{name}: missing")
            continue
        im = Image.open(path)
        if im.size != (w, h):
            failures.append(f"{name}: {im.size} != {(w, h)}")
        if os.path.getsize(path) > 600 * 1024:
            failures.append(f"{name}: over 600 KB budget")
        uniq = len(set(im.convert("RGB").resize((100, 100)).getdata()))
        if uniq < 300:
            failures.append(f"{name}: only {uniq} unique colours (blank?)")
    for f in failures:
        print("FAIL", f)
    print("verification:", "FAILED" if failures else "ALL PASS")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
