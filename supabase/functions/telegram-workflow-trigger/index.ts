import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return Response.json({ error: "Method not allowed." }, { status: 405, headers: corsHeaders });
  try {
    const authorization = req.headers.get("Authorization") ?? "";
    const apiKey = req.headers.get("apikey") ?? "";
    if (!authorization.startsWith("Bearer ") || !apiKey) {
      return Response.json({ error: "Sign in as an administrator first." }, { status: 401, headers: corsHeaders });
    }
    const baseUrl = Deno.env.get("SUPABASE_URL")!;
    const user = await fetch(`${baseUrl}/auth/v1/user`, { headers: { apikey: apiKey, Authorization: authorization } });
    if (!user.ok) return Response.json({ error: "Your session is invalid. Sign in again." }, { status: 401, headers: corsHeaders });

    const admin = await fetch(`${baseUrl}/rest/v1/rpc/is_admin`, {
      method: "POST",
      headers: { apikey: apiKey, Authorization: authorization, "Content-Type": "application/json" },
      body: "{}",
    });
    if (!admin.ok || (await admin.text()).trim() !== "true") {
      return Response.json({ error: "Administrator access is required." }, { status: 403, headers: corsHeaders });
    }

    const payload = await req.json();
    const mode = payload?.mode;
    const groupId = String(payload?.group_id ?? "").trim();
    const scope = String(payload?.scope ?? "all").trim();
    const moduleBatchSize = Number(payload?.module_batch_size ?? (mode === "auto_pipeline" ? 2 : 1));
    const botChatText = String(payload?.bot_chat_text ?? "").trim();
    const botChatMessageId = String(payload?.bot_chat_message_id ?? "0").trim();
    const botChatButtonRow = String(payload?.bot_chat_button_row ?? "-1").trim();
    const botChatButtonCol = String(payload?.bot_chat_button_col ?? "-1").trim();
    const allowedModes = ["wake", "refresh", "download", "backfill", "catalogue", "discover_all", "discover_selected", "join", "leave", "download_candidates", "auto_pipeline", "bot_chat_send", "bot_chat_click"];
    if (!allowedModes.includes(mode)) {
      return Response.json({ error: "Unsupported Telegram workflow mode." }, { status: 400, headers: corsHeaders });
    }
    if (groupId && (mode !== "download" || !/^-?\d{1,30}$/.test(groupId))) {
      return Response.json({ error: "A valid group ID can only be used with download mode." }, { status: 400, headers: corsHeaders });
    }
    if (!["all", "selected"].includes(scope)) {
      return Response.json({ error: "Scope must be all or selected." }, { status: 400, headers: corsHeaders });
    }
    if (![1, 2].includes(moduleBatchSize)) {
      return Response.json({ error: "Automatic module batch size must be one or two." }, { status: 400, headers: corsHeaders });
    }
    if (mode === "bot_chat_send" && (!botChatText || botChatText.length > 300)) {
      return Response.json({ error: "Enter a bot message of up to 300 characters." }, { status: 400, headers: corsHeaders });
    }
    if (mode === "bot_chat_click" && (!/^\d+$/.test(botChatMessageId) || !/^\d+$/.test(botChatButtonRow) || !/^\d+$/.test(botChatButtonCol))) {
      return Response.json({ error: "The bot button reference is invalid." }, { status: 400, headers: corsHeaders });
    }

    const token = Deno.env.get("GITHUB_ACTIONS_TOKEN");
    if (!token) {
      return Response.json({ error: "GITHUB_ACTIONS_TOKEN is not configured in Supabase Edge Function secrets." }, { status: 503, headers: corsHeaders });
    }

    const controlUrl = `${baseUrl}/rest/v1/telegram_collection_control?id=eq.1`;
    const controlHeaders = {
      apikey: apiKey,
      Authorization: authorization,
      "Content-Type": "application/json",
      Prefer: "return=representation",
    };
    const controlResponse = await fetch(`${controlUrl}&select=enabled,stop_requested,last_run_status`, { headers: controlHeaders });
    if (!controlResponse.ok) {
      return Response.json({ error: "Could not read Telegram collector status." }, { status: 503, headers: corsHeaders });
    }
    const rows = await controlResponse.json();
    const control = Array.isArray(rows) ? rows[0] : null;
    if (!control || control.enabled !== true) {
      return Response.json({ error: "Telegram collection is paused. Enable it before queuing an operation." }, { status: 409, headers: corsHeaders });
    }
    if (control.stop_requested === true && mode !== "wake") {
      return Response.json({ error: "A stop request is being processed. Wait before queuing another operation." }, { status: 409, headers: corsHeaders });
    }
    if (control.last_run_status === "running" && mode !== "wake") {
      return Response.json({ error: "A Telegram operation is already running. Wait for it to finish." }, { status: 409, headers: corsHeaders });
    }

    let job: { id?: string } | null = null;
    if (mode !== "wake") {
      const requestKey = String(payload?.request_id ?? crypto.randomUUID()).slice(0, 160);
      const queuedJob = await fetch(`${baseUrl}/rest/v1/rpc/telegram_enqueue_worker_job`, {
        method: "POST",
        headers: {
          apikey: apiKey,
          Authorization: authorization,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          p_job_type: mode,
          p_payload: {
            scope,
            group_id: groupId,
            bot_chat_text: botChatText,
            bot_chat_message_id: botChatMessageId,
            bot_chat_button_row: botChatButtonRow,
            bot_chat_button_col: botChatButtonCol,
            module_batch_size: mode === "auto_pipeline" ? moduleBatchSize : 1,
          },
          p_priority: 100,
          p_idempotency_key: requestKey,
        }),
      });
      if (!queuedJob.ok) {
        const detail = (await queuedJob.text()).slice(0, 500);
        return Response.json({ error: `Could not add the operation to the Supabase queue. ${detail}` }, { status: 503, headers: corsHeaders });
      }
      job = await queuedJob.json();

      const queuedAt = new Date().toISOString();
      await fetch(controlUrl, {
        method: "PATCH",
        headers: controlHeaders,
        body: JSON.stringify({
          run_requested: true,
          last_run_status: "queued",
          last_run_summary: `Queued Telegram ${mode} operation in Supabase.`,
          updated_at: queuedAt,
          progress: { phase: "queued", mode, job_id: job?.id ?? null, updated_at: queuedAt },
        }),
      });
    }

    const dispatch = await fetch("https://api.github.com/repos/Ndumiso19894/Student-Module-Hub-/actions/workflows/telegram-collector.yml/dispatches", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ ref: "main", inputs: { mode: "queue" } }),
    });
    const dispatched = dispatch.status === 204;
    if (!dispatched) {
      const detail = (await dispatch.text()).slice(0, 500);
      console.warn(`Supabase queue wake-up failed: HTTP ${dispatch.status}. ${detail}`);
    }

    return Response.json(
      { queued: mode !== "wake", dispatched, job_id: job?.id ?? null, mode, scope, module_batch_size: moduleBatchSize },
      { status: dispatched ? 200 : 202, headers: { ...corsHeaders, "Content-Type": "application/json" } },
    );
  } catch (error) {
    return Response.json({ error: error instanceof Error ? error.message : "Unexpected trigger error." }, { status: 500, headers: corsHeaders });
  }
});
