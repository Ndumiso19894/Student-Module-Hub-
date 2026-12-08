#!/usr/bin/env python3
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont, ImageOps

WIDTH, HEIGHT = 320, 420
SUPPORTED_OFFICE = {".doc", ".docx", ".ppt", ".pptx", ".xls", ".xlsx", ".rtf", ".odt", ".ods", ".odp"}

def fit_page(image):
    image = image.convert("RGB")
    image.thumbnail((WIDTH - 24, HEIGHT - 24), Image.Resampling.LANCZOS)
    canvas = Image.new("RGB", (WIDTH, HEIGHT), "white")
    canvas.paste(image, ((WIDTH - image.width) // 2, (HEIGHT - image.height) // 2))
    return canvas

def render_pdf(pdf_path):
    import fitz
    document = fitz.open(pdf_path)
    if document.page_count < 1:
        raise ValueError("PDF has no pages")
    page = document.load_page(0)
    rect = page.rect
    scale = min(2.0, 620 / max(rect.width, rect.height, 1))
    pix = page.get_pixmap(matrix=fitz.Matrix(scale, scale), alpha=False)
    image = Image.frombytes("RGB", (pix.width, pix.height), pix.samples)
    return fit_page(image)

def generic_cover(name):
    image = Image.new("RGB", (WIDTH, HEIGHT), "#F3F5F8")
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((24, 24, WIDTH - 24, HEIGHT - 24), radius=14, fill="white", outline="#D5DCE7", width=2)
    ext = Path(name).suffix.upper().lstrip(".") or "FILE"
    draw.rounded_rectangle((90, 92, WIDTH - 90, 180), radius=12, fill="#E8EDF5")
    font_big = ImageFont.load_default(size=38)
    font_small = ImageFont.load_default(size=17)
    draw.text((WIDTH // 2, 136), ext[:5], fill="#243B5A", font=font_big, anchor="mm")
    label = Path(name).stem.encode("ascii", "replace").decode("ascii")[:42]
    words = []
    line = ""
    for word in label.split():
        trial = (line + " " + word).strip()
        if draw.textbbox((0, 0), trial, font=font_small)[2] > WIDTH - 64:
            words.append(line)
            line = word
        else:
            line = trial
    if line:
        words.append(line)
    for index, text in enumerate(words[:5]):
        draw.text((WIDTH // 2, 225 + index * 24), text, fill="#34445C", font=font_small, anchor="mm")
    return image

def main():
    if len(sys.argv) != 4:
        raise SystemExit("usage: render_thumbnail.py INPUT OUTPUT DISPLAY_NAME")
    source = Path(sys.argv[1])
    output = Path(sys.argv[2])
    display_name = sys.argv[3]
    output.parent.mkdir(parents=True, exist_ok=True)
    ext = source.suffix.lower()
    image = None

    try:
        if ext in {".jpg", ".jpeg", ".png", ".webp", ".gif"}:
            with Image.open(source) as opened:
                image = fit_page(ImageOps.exif_transpose(opened.copy()))
        elif ext == ".pdf":
            image = render_pdf(source)
        elif ext in SUPPORTED_OFFICE:
            with tempfile.TemporaryDirectory(prefix="smh-office-") as temp_dir:
                result = subprocess.run(
                    ["libreoffice", "-env:UserInstallation=file://" + temp_dir + "/profile",
                     "--headless", "--convert-to", "pdf", "--outdir", temp_dir, str(source)],
                    stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=180, check=False,
                )
                converted = Path(temp_dir) / (source.stem + ".pdf")
                if result.returncode == 0 and converted.is_file():
                    image = render_pdf(converted)
        if image is None:
            image = generic_cover(display_name)
    except Exception as error:
        print("Preview conversion fallback:", error, file=sys.stderr)
        image = generic_cover(display_name)

    image.save(output, format="JPEG", quality=60, optimize=True, progressive=True)
    if not output.is_file() or output.stat().st_size <= 0:
        raise SystemExit("Thumbnail output is empty")

if __name__ == "__main__":
    main()
