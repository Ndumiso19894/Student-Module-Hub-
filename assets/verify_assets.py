#!/usr/bin/env python3
"""Verify 2.0 shipped WebP assets: dimensions, size budget, non-blank content.

Usage: python3 assets/verify_assets.py   (requires Pillow)
Exit code 0 = all checks pass.
"""
from PIL import Image
import collections
import os
import sys

ASSET_DIR = os.path.join(os.path.dirname(__file__), os.pardir,
                         "app", "src", "main", "res", "drawable-nodpi")
SIZE_BUDGET_KB = 120  # per asset

SPEC = {
    "hero_academic": (1312, 816),
    "onboard_library": (900, 900),
    "onboard_organised": (900, 900),
    "onboard_support": (900, 900),
    "state_empty": (720, 538),
    "state_error": (720, 538),
    "state_offline": (720, 538),
    "auth_university": (806, 1080),
    "support_guidance": (900, 672),
    "profile_frame": (900, 900),
}


def classify(p):
    r, g, b = p
    if r < 60 and g < 70 and b < 90:
        return "navy"
    if r > 200 and g > 200 and b > 200:
        return "white"
    if r > 235 and g > 230 and b < 215:
        return "cream"
    if r > 150 and 120 < g < 215 and b < 120:
        return "gold"
    return "other"


def main() -> int:
    failures = []
    for name, (w, h) in SPEC.items():
        path = os.path.join(ASSET_DIR, name + ".webp")
        if not os.path.getsize(path) > 0:
            failures.append(f"{name}: missing")
            continue
        im = Image.open(path).convert("RGB")
        if im.size != (w, h):
            failures.append(f"{name}: size {im.size} != {(w, h)}")
        kb = os.path.getsize(path) // 1024
        if kb > SIZE_BUDGET_KB:
            failures.append(f"{name}: {kb} KB over budget")
        sampled = list(im.resize((80, 80)).getdata())
        cnt = collections.Counter(classify(p) for p in sampled)
        if cnt["white"] + cnt["cream"] + cnt["navy"] < len(sampled) * 0.70:
            failures.append(f"{name}: unexpected palette mix {cnt}")
        uniq = len(set(im.resize((100, 100)).getdata()))
        if uniq < 300:
            failures.append(f"{name}: only {uniq} unique colours (blank?)")
        print(f"ok   {name:20s} {im.size[0]}x{im.size[1]} {kb:3d} KB uniq={uniq}")
    for f in failures:
        print("FAIL", f)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
