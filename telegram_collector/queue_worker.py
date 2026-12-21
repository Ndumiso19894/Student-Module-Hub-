"""Supabase-backed Telegram job consumer for short-lived worker runtimes.

Telegram credentials/session remain in the existing private Drive location.
This process only handles job leases; it never receives Telegram secrets.
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

SUPABASE_URL = os.getenv("SUPABASE_URL", "").rstrip("/")
SERVICE_KEY = os.getenv("SUPABASE_SERVICE_ROLE_KEY", "")
LEASE_SECONDS = max(30, min(900, int(os.getenv("TELEGRAM_JOB_LEASE_SECONDS", "120"))))
HEARTBEAT_SECONDS = max(10, min(60, int(os.getenv("TELEGRAM_JOB_HEARTBEAT_SECONDS", "30"))))
MAX_JOBS_PER_RUN = max(1, min(100, int(os.getenv("TELEGRAM_MAX_JOBS_PER_RUN", "20"))))
COLLECTOR = Path(__file__).resolve().parent / "collector.py"


def rpc(name: str, payload: dict):
    if not SUPABASE_URL or not SERVICE_KEY:
        raise RuntimeError("SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are required.")
    url = f"{SUPABASE_URL}/rest/v1/rpc/{urllib.parse.quote(name)}"
    request = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "apikey": SERVICE_KEY,
            "Authorization": f"Bearer {SERVICE_KEY}",
            "Content-Type": "application/json",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            body = response.read().decode("utf-8")
            return json.loads(body) if body.strip() else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")[-1200:]
        raise RuntimeError(f"Supabase RPC {name} failed (HTTP {error.code}): {detail}") from error


def rest_json(method: str, path: str, payload: dict | None = None, prefer: str | None = None):
    url = f"{SUPABASE_URL}/rest/v1/{path}"
    headers = {
        "apikey": SERVICE_KEY,
        "Authorization": f"Bearer {SERVICE_KEY}",
        "Content-Type": "application/json",
    }
    if prefer:
        headers["Prefer"] = prefer
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    request = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            body = response.read().decode("utf-8")
            return json.loads(body) if body.strip() else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")[-1200:]
        raise RuntimeError(f"Supabase {method} {path} failed (HTTP {error.code}): {detail}") from error


def queue_continuation(job: dict) -> bool:
    """Queue the next safe checkpoint only when the collector requested it."""
    state = rest_json(
        "GET",
        "telegram_collection_control?select=enabled,stop_requested,progress&id=eq.1",
    )
    row = state[0] if isinstance(state, list) and state else {}
    progress = row.get("progress") or {}
    if row.get("enabled") is not True or row.get("stop_requested") is True or progress.get("auto_continue") is not True:
        return False

    original_type = str(job.get("job_type") or "download")
    next_type = "auto_pipeline" if original_type == "auto_pipeline" else "download"
    payload = job.get("payload") or {}
    requested_batch_size = payload.get("module_batch_size")
    try:
        module_batch_size = int(requested_batch_size) if requested_batch_size is not None else (2 if next_type == "auto_pipeline" else 1)
    except (TypeError, ValueError):
        module_batch_size = 2 if next_type == "auto_pipeline" else 1
    if module_batch_size not in (1, 2):
        module_batch_size = 2 if next_type == "auto_pipeline" else 1
    rest_json(
        "POST",
        "telegram_worker_jobs?on_conflict=idempotency_key",
        {
            "job_type": next_type,
            "status": "queued",
            "priority": 100,
            "payload": {
                "scope": str(payload.get("scope") or ("all" if next_type == "auto_pipeline" else "selected")),
                "module_batch_size": module_batch_size,
            },
            "idempotency_key": f"continuation:{job['id']}",
        },
        "resolution=ignore-duplicates,return=minimal",
    )
    print(f"Queued the next {next_type} checkpoint from job {job['id']}.")
    return True


def settle_idle_control_state() -> None:
    """Clear stale queued UI status without changing pause or collection progress."""
    state = rest_json(
        "GET",
        "telegram_collection_control?select=enabled,stop_requested,last_run_status&id=eq.1",
    )
    row = state[0] if isinstance(state, list) and state else {}
    if row.get("last_run_status") not in ("queued", "running"):
        return
    queued = rest_json("GET", "telegram_worker_jobs?select=id&status=eq.queued&limit=1")
    running = rest_json("GET", "telegram_worker_jobs?select=id&status=eq.running&limit=1")
    if running:
        return

    if row.get("stop_requested") is True:
        status = "cancelled"
        summary = "Queued Telegram operations were cancelled by the administrator."
        stop_requested = False
    elif row.get("enabled") is not True:
        status = "paused"
        summary = "Collection is paused; pending Telegram jobs remain queued."
        stop_requested = False
    elif not queued:
        # An empty worker queue only means this runner has no leased work.
        # It is not proof that the module catalogue or candidate backlog is done.
        status = "idle"
        summary = "Worker is idle; no queued jobs are available. Catalogue coverage has not been certified."
        stop_requested = False
    else:
        return

    rest_json(
        "PATCH",
        "telegram_collection_control?id=eq.1",
        {
            "run_requested": False,
            "stop_requested": stop_requested,
            "last_run_status": status,
            "last_run_summary": summary,
        },
        "return=minimal",
    )


def worker_id() -> str:
    explicit = os.getenv("TELEGRAM_WORKER_ID", "").strip()
    if explicit:
        return explicit[:160]
    # Give each Actions attempt its own identity so retries cannot overwrite
    # the previous attempt's worker heartbeat or lease ownership.
    run_id = os.getenv("GITHUB_RUN_ID", "").strip()
    if run_id:
        attempt = os.getenv("GITHUB_RUN_ATTEMPT", "1").strip() or "1"
        return f"gha-{run_id}-{attempt}"[:160]
    # Keep a stable identity for local/manual runs outside GitHub Actions.
    return "github-actions-telegram-worker"


def update_worker_offline(identity: str) -> None:
    url = f"{SUPABASE_URL}/rest/v1/telegram_worker_instances?worker_id=eq.{urllib.parse.quote(identity)}"
    request = urllib.request.Request(
        url,
        data=json.dumps({"status": "offline", "current_job_id": None, "heartbeat_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}).encode("utf-8"),
        headers={
            "apikey": SERVICE_KEY,
            "Authorization": f"Bearer {SERVICE_KEY}",
            "Content-Type": "application/json",
            "Prefer": "return=minimal",
        },
        method="PATCH",
    )
    try:
        with urllib.request.urlopen(request, timeout=20):
            pass
    except Exception as error:  # A stale heartbeat still exposes a crashed worker.
        print(f"WARNING: Could not mark worker offline: {error}")


def collector_environment(job: dict, identity: str) -> dict:
    job_type = str(job.get("job_type") or "")
    allowed = {
        "refresh", "download", "backfill", "catalogue", "discover_all",
        "discover_selected", "join", "leave", "leave_app_joined", "download_candidates",
        "bot_chat_send", "bot_chat_click", "auto_pipeline",
    }
    if job_type not in allowed:
        raise ValueError(f"Unsupported queued Telegram job type: {job_type}")
    payload = job.get("payload", {})
    if payload is None:
        payload = {}
    if not isinstance(payload, dict):
        raise ValueError("Queued job payload must be a JSON object.")

    env = os.environ.copy()
    default_batch_size = "2" if job_type == "auto_pipeline" else "1"
    env.update({
        "COLLECTOR_MODE": job_type,
        "COLLECTOR_SCOPE": str(payload.get("scope") or "all"),
        "TELEGRAM_MODULE_BATCH_SIZE": str(payload.get("module_batch_size") or default_batch_size),
        "COLLECTOR_GROUP_ID": str(payload.get("group_id") or ""),
        "COLLECTOR_BOT_CHAT_TEXT": str(payload.get("bot_chat_text") or ""),
        "COLLECTOR_BOT_CHAT_MESSAGE_ID": str(payload.get("bot_chat_message_id") or "0"),
        "COLLECTOR_BOT_CHAT_BUTTON_ROW": str(payload.get("bot_chat_button_row") if payload.get("bot_chat_button_row") is not None else "-1"),
        "COLLECTOR_BOT_CHAT_BUTTON_COL": str(payload.get("bot_chat_button_col") if payload.get("bot_chat_button_col") is not None else "-1"),
        "TELEGRAM_WORKER_ID": identity,
        "TELEGRAM_WORKER_JOB_ID": str(job["id"]),
    })
    return env


def run_claimed_job(job: dict, identity: str) -> bool:
    job_id = str(job["id"])
    env = collector_environment(job, identity)
    print(f"Claimed Telegram job {job_id} ({job['job_type']}).")
    process = subprocess.Popen(
        [sys.executable, str(COLLECTOR)],
        cwd=str(COLLECTOR.parent),
        env=env,
    )
    exit_code = None
    try:
        while exit_code is None:
            try:
                exit_code = process.wait(timeout=HEARTBEAT_SECONDS)
            except subprocess.TimeoutExpired:
                renewed = rpc("telegram_worker_heartbeat", {
                    "p_worker_id": identity,
                    "p_job_id": job_id,
                    "p_lease_seconds": LEASE_SECONDS,
                    "p_session_status": "unknown",
                })
                if renewed is not True:
                    raise RuntimeError("Worker lease renewal was rejected; stopping to prevent overlapping collectors.")
        control = rest_json(
            "GET",
            "telegram_collection_control?select=last_run_status&id=eq.1",
        )
        control_row = control[0] if isinstance(control, list) and control else {}
        was_cancelled = control_row.get("last_run_status") == "cancelled"
        final_status = "cancelled" if was_cancelled and exit_code == 0 else ("completed" if exit_code == 0 else "failed")
        finished = rpc("telegram_finish_worker_job", {
            "p_worker_id": identity,
            "p_job_id": job_id,
            "p_status": final_status,
            "p_result": {"exit_code": exit_code},
            "p_error": "" if exit_code == 0 else f"Collector exited with status {exit_code}.",
        })
        if finished is not True:
            raise RuntimeError("Supabase rejected the job completion because this worker no longer owns the lease.")
        print(f"Telegram job {job_id} finished: {final_status}.")
        return exit_code == 0
    except Exception:
        if process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
        raise


def main() -> int:
    identity = worker_id()
    registered = False
    processed = 0
    failures = 0
    try:
        rpc("telegram_register_worker", {
            "p_worker_id": identity,
            "p_runtime": "github-actions-python",
            "p_worker_version": os.getenv("GITHUB_SHA", "working-tree")[:80],
            "p_metadata": {
                "run_id": os.getenv("GITHUB_RUN_ID", ""),
                "run_attempt": os.getenv("GITHUB_RUN_ATTEMPT", ""),
                "runner_os": os.getenv("RUNNER_OS", ""),
            },
        })
        registered = True

        while processed < MAX_JOBS_PER_RUN:
            claimed = rpc("telegram_claim_worker_job", {
                "p_worker_id": identity,
                "p_lease_seconds": LEASE_SECONDS,
            })
            if not claimed:
                print("No queued Telegram jobs are currently eligible. Worker is idle.")
                settle_idle_control_state()
                break
            jobs = claimed if isinstance(claimed, list) else [claimed]
            if not jobs:
                break
            job = jobs[0]
            processed += 1
            if not run_claimed_job(job, identity):
                failures += 1
                # Do not continue to another job after a collector failure.
                break
            queue_continuation(job)

        print(f"Worker run finished. Jobs processed: {processed}; failures: {failures}.")
        return 1 if failures else 0
    finally:
        if registered:
            update_worker_offline(identity)


if __name__ == "__main__":
    raise SystemExit(main())
