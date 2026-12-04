import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const jsonHeaders = { "Content-Type": "application/json" };

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return Response.json({ error: "Method not allowed." }, { status: 405, headers: jsonHeaders });
  }

  try {
    const body = await req.json();
    const schedulerSecret = String(body?.scheduler_secret ?? "");
    if (!schedulerSecret || schedulerSecret.length < 32) {
      return Response.json({ error: "Scheduler authentication failed." }, { status: 401, headers: jsonHeaders });
    }

    const baseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const githubToken = Deno.env.get("GITHUB_ACTIONS_TOKEN");
    if (!baseUrl || !anonKey || !githubToken) {
      return Response.json({ error: "Scheduler environment is incomplete." }, { status: 503, headers: jsonHeaders });
    }

    const reservation = await fetch(`${baseUrl}/rest/v1/rpc/telegram_scheduler_reserve_dispatch`, {
      method: "POST",
      headers: {
        apikey: anonKey,
        Authorization: `Bearer ${anonKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ p_scheduler_secret: schedulerSecret }),
    });
    if (!reservation.ok) {
      const detail = (await reservation.text()).slice(0, 300);
      console.error(`Queue reservation failed: HTTP ${reservation.status}: ${detail}`);
      return Response.json({ error: "Could not reserve a queue dispatch." }, { status: 503, headers: jsonHeaders });
    }

    const reserved = await reservation.json();
    if (reserved !== true) {
      return Response.json({ dispatched: false, reason: "paused_empty_or_already_running" }, { status: 200, headers: jsonHeaders });
    }

    const dispatch = await fetch(
      "https://api.github.com/repos/Ndumiso19894/Student-Module-Hub-/actions/workflows/telegram-collector.yml/dispatches",
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${githubToken}`,
          Accept: "application/vnd.github+json",
          "X-GitHub-Api-Version": "2022-11-28",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ ref: "main", inputs: { mode: "queue" } }),
      },
    );

    if (dispatch.status !== 204) {
      const detail = (await dispatch.text()).slice(0, 300);
      console.error(`GitHub workflow dispatch failed: HTTP ${dispatch.status}: ${detail}`);
      return Response.json({ error: "GitHub worker dispatch failed; the short dispatch lease will expire automatically." }, { status: 502, headers: jsonHeaders });
    }

    return Response.json({ dispatched: true, worker: "github-actions-telegram-worker" }, { status: 200, headers: jsonHeaders });
  } catch (error) {
    console.error("Telegram scheduler error:", error);
    return Response.json({ error: "Unexpected scheduler error." }, { status: 500, headers: jsonHeaders });
  }
});
