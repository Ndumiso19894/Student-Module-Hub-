"""Naming convention helpers: detection, normalisation and validation."""
import os
import re

EN_DASH = "\u2013"
GENERIC_TITLES = {
    "document", "doc", "file", "scan", "scanned document", "untitled", "img",
    "image", "photo", "new document", "download", "draft document",
}
TELEGRAM_RE = re.compile(r"^telegram\s+(animated gif|animated sticker|sticker|video|voice note|photo|document)\s+(\d+)", re.I)
HASH_RE = re.compile(r"^[0-9a-f]{16,}$", re.I)
NUMERIC_RE = re.compile(r"^[0-9_\- ]+$")
UNISA_PAPER_RE = re.compile(r"(\d{4})-(\d{1,2})-E-(\d+)", re.I)
MONTHS = {
    1: "January", 2: "February", 3: "March", 4: "April", 5: "May", 6: "June",
    7: "July", 8: "August", 9: "September", 10: "October", 11: "November", 12: "December",
}


def split_name(name):
    stem, ext = os.path.splitext(name)
    return stem, ext


def is_vpn_file(name, config):
    """True when the file is a VPN/proxy configuration payload."""
    low = name.lower()
    ext = os.path.splitext(low)[1]
    return ext in {e.lower() for e in config.exclusions["vpn_extensions"]}


def in_vpn_folder(folder_name, config):
    low = (folder_name or "").lower()
    return any(marker in low for marker in config.exclusions["vpn_folder_name_markers"])


def extract_module(name):
    """Return the MODULE token already present in a conforming name, else None."""
    if EN_DASH not in name:
        return None
    parts = [p.strip() for p in name.split(EN_DASH)]
    if len(parts) < 3:
        return None
    return parts[-2]


def telegram_number(name):
    m = TELEGRAM_RE.match(name)
    return int(m.group(2)) if m else None


def paper_date(name):
    """Derive 'Month Year' from a UNISA paper code, e.g. -2018-10-E-1 -> October 2018."""
    m = UNISA_PAPER_RE.search(name)
    if not m:
        return None
    year, month = m.group(1), int(m.group(2))
    return f"{MONTHS.get(month, str(month))} {year}"


def is_conforming(name, module=None):
    """A name conforms when it is '<Title> - <MODULE> - <Type>.<ext>' with a real title."""
    stem, ext = split_name(name)
    if EN_DASH not in stem:
        # telegram media and nothing else is accepted without the dash
        return False
    parts = [p.strip() for p in stem.split(EN_DASH)]
    if len(parts) != 3:
        return False
    title, code, doc_type = parts
    if not title or not code or not doc_type:
        return False
    if title.lower() in GENERIC_TITLES:
        return False
    if HASH_RE.match(title) or NUMERIC_RE.match(title):
        return False
    if module and code != module:
        return False
    return True


def needs_identification(name):
    """Files whose name carries no usable title at all."""
    stem, _ = split_name(name)
    if is_conforming(name):
        return False
    if telegram_number(name):
        return False
    if stem.lower() in GENERIC_TITLES:
        return True
    return bool(HASH_RE.match(stem) or NUMERIC_RE.match(stem))


def build_name(title, module, doc_type, ext, variant=None):
    """Compose a filename from parts, applying the configured convention."""
    title = " ".join(title.split())
    if variant:
        title = f"{title} ({variant})"
    if not ext.startswith("."):
        ext = "." + ext
    return f"{title} {EN_DASH} {module} {EN_DASH} {doc_type}{ext}"
