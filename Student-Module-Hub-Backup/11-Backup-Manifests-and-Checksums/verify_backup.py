#!/usr/bin/env python3
"""Local integrity verification for the Student Module Hub DR backup.

Run from the backup root:
    python3 11-Backup-Manifests-and-Checksums/verify_backup.py

The script is read-only. It prints a report and exits non-zero if any check fails.
"""
import hashlib
import json
import subprocess
import sys
import tarfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESULTS = []
FAILED = []


def check(name, ok, detail=""):
    RESULTS.append((name, bool(ok), detail))
    if not ok:
        FAILED.append(name)


def sha256(path):
    h = hashlib.sha256()
    with path.open('rb') as fh:
        for chunk in iter(lambda: fh.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


def md5(path):
    h = hashlib.md5()
    with path.open('rb') as fh:
        for chunk in iter(lambda: fh.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


# 1. Source bundle and archives
bundle = ROOT / '01-Source-Code/student-module-hub-all-refs.bundle'
proc = subprocess.run(['git', 'bundle', 'verify', str(bundle)], capture_output=True, text=True)
check('Git bundle verifies', proc.returncode == 0, (proc.stdout + proc.stderr).strip().splitlines()[-1] if (proc.stdout + proc.stderr).strip() else '')
refs = (ROOT / '01-Source-Code/repository-refs.txt').read_text()
check('Git bundle main points to release commit', '20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8 refs/heads/main' in refs)
for archive in [
    ROOT / '01-Source-Code/student-module-hub-main-20bd500.tar.gz',
]:
    try:
        with tarfile.open(archive, 'r:gz') as tf:
            names = tf.getnames()
        check(f'{archive.name} opens', len(names) > 0, f'{len(names)} entries')
        for required in ['app/', 'backend/', 'supabase/', '.github/', 'telegram_collector/']:
            check(f'{archive.name} contains {required}', any(n.endswith('/' + required.rstrip('/')) or ('/' + required) in (n + '/') for n in names))
    except Exception as exc:
        check(f'{archive.name} opens', False, str(exc))

# 2. Original APK
apk = ROOT / '02-Release-APK/Student-Module-Hub-0.6.0-versionCode5-release.apk'
expected_apk = '64613ff3811e4089c552282daf25c2c9cbc755f442aa6e8d33e7680a6fc4db59'
check('Original APK exists', apk.exists(), f'{apk.stat().st_size} bytes' if apk.exists() else '')
if apk.exists():
    check('Original APK SHA-256', sha256(apk) == expected_apk, sha256(apk))
    check('APK matches Drive-downloaded original', apk.read_bytes() == (ROOT.parent / 'google_drive/app-release.apk').read_bytes() if (ROOT.parent / 'google_drive/app-release.apk').exists() else False)

# 3. Database JSON and generated SQL
json_dir = ROOT / '04-Supabase-Database/json'
expected_counts = {
    'colleges': 8, 'document_sources': 25, 'documents': 25,
    'drive_import_candidates': 106, 'module_requests': 0, 'modules': 494,
    'profiles': 2, 'qualifications': 342, 'student_reviews': 0,
    'telegram_collection_control': 1, 'telegram_group_cancel_requests': 8,
    'telegram_groups': 40, 'youtube_featured_video': 1,
}
for table, expected in expected_counts.items():
    path = json_dir / f'{table}.json'
    try:
        rows = json.loads(path.read_text())
        check(f'JSON {table} row count', len(rows) == expected, f'{len(rows)} rows')
    except Exception as exc:
        check(f'JSON {table} readable', False, str(exc))
data_sql = (ROOT / '04-Supabase-Database/data.sql').read_text()
for table, expected in expected_counts.items():
    actual = data_sql.count(f'insert into public.{table} ')
    check(f'data.sql {table} INSERT count', actual == expected, f'{actual} inserts')
check('data.sql excludes cron secret table', 'insert into public.drive_importer_cron_auth ' not in data_sql)
check('schema.sql has RLS and grants', 'enable row level security' in (ROOT / '04-Supabase-Database/schema.sql').read_text() and 'grant update (approved)' in (ROOT / '04-Supabase-Database/schema.sql').read_text())
check('No plaintext cron secret in backup', all((b'19f64b1c286740c9' + b'aab27ad8b935d8e634aa26221ed14dda99c7598a75696093') not in p.read_bytes() for p in ROOT.rglob('*') if p.is_file() and p.suffix != '.enc'))

# 4. Encrypted sensitive archive
enc = ROOT / '04-Supabase-Database/encrypted/supabase-sensitive-exports.tar.gz.enc'
passfile = ROOT.parent / 'DR_BACKUP_ENCRYPTION_PASSPHRASE.txt'
check('Encrypted sensitive archive exists', enc.exists(), f'{enc.stat().st_size} bytes' if enc.exists() else '')
if enc.exists() and passfile.exists():
    out = Path('/tmp/dr-verify-sensitive.tar.gz')
    proc = subprocess.run(['openssl', 'enc', '-d', '-aes-256-cbc', '-pbkdf2', '-iter', '600000', '-pass', f'file:{passfile}', '-in', str(enc), '-out', str(out)], capture_output=True, text=True)
    check('Encrypted archive decrypts', proc.returncode == 0, proc.stderr.strip())
    if proc.returncode == 0:
        try:
            with tarfile.open(out, 'r:gz') as tf:
                names = sorted(tf.getnames())
            expected_members = sorted(['.', './auth-users.json', './drive_importer_cron_auth.json', './drive_importer_cron_auth.sql', './full-database.sql', './RESTORE_NOTES.md'])
            check('Encrypted archive members', names == expected_members, ', '.join(names))
        except Exception as exc:
            check('Encrypted archive opens', False, str(exc))

# 5. Storage objects
manifest_path = ROOT / '05-Supabase-Storage/storage-manifest.json'
try:
    manifest = json.loads(manifest_path.read_text())
    files = manifest['files']
    check('Storage manifest count', manifest['file_count'] == len(files) == 22, f"{len(files)} files")
    total = 0
    for entry in files:
        p = ROOT / '05-Supabase-Storage' / entry['path']
        if not p.exists():
            check(f"Storage object {entry['key']}", False, 'missing')
            continue
        size = p.stat().st_size
        total += size
        check(f"Storage size {p.name}", size == entry['bytes'], f'{size} bytes')
        if 'md5' in entry:
            check(f"Storage MD5 {p.name}", md5(p) == entry['md5'], md5(p))
    check('Storage total bytes', total == 45768285, f'{total} bytes')
except Exception as exc:
    check('Storage manifest readable', False, str(exc))

# 6. Required documentation and folders
for rel in [
    '07-Google-Cloud-and-OAuth/README.md',
    '07-Google-Cloud-and-OAuth/google-integration-inventory.json',
    '08-Android-Signing/README.md',
    '09-Project-Configuration/README.md',
    '10-Recovery-Guide/RECOVERY_GUIDE.md',
]:
    check(f'Required file {rel}', (ROOT / rel).is_file())

# Report
lines = ['Student Module Hub backup verification', '=================================', '']
for name, ok, detail in RESULTS:
    lines.append(f"[{'PASS' if ok else 'FAIL'}] {name}" + (f' — {detail}' if detail else ''))
lines += ['', f'Total checks: {len(RESULTS)}', f'Failures: {len(FAILED)}']
if FAILED:
    lines.append('Failed checks: ' + ', '.join(FAILED))
report = '\n'.join(lines) + '\n'
print(report)
sys.exit(1 if FAILED else 0)
