import CryptoJS from "npm:crypto-js@4.2.0";

const formValue = (value: string) => new URLSearchParams({ v: value.trim() }).toString().slice(2);
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const merchantId = Deno.env.get("PAYFAST_MERCHANT_ID");
  const passphrase = Deno.env.get("PAYFAST_PASSPHRASE");
  const sandbox = (Deno.env.get("PAYFAST_MODE") || "sandbox").toLowerCase() !== "live";
  if (!merchantId || !passphrase) return json({ error: "Gateway configuration missing" }, 503);

  const rawBody = await req.text();
  const params = new URLSearchParams(rawBody);
  const pairs = [...params.entries()].filter(([key, value]) => key !== "signature" && value !== "");
  const signatureBase = pairs.map(([key, value]) => `${key}=${formValue(value)}`).join("&");
  const expected = CryptoJS.MD5(`${signatureBase}&passphrase=${formValue(passphrase)}`).toString();
  if (!params.get("signature") || params.get("signature")!.toLowerCase() !== expected.toLowerCase()) {
    return json({ error: "Invalid payment signature" }, 400);
  }

  const reference = params.get("m_payment_id");
  const gross = Number(params.get("amount_gross"));
  if (params.get("merchant_id") !== merchantId || !reference || !Number.isFinite(gross) || gross < 5 || !params.get("pf_payment_id")) {
    return json({ error: "Invalid payment details" }, 400);
  }

  // PayFast publishes multiple notification hosts. Resolve all of them at
  // request time because their A records can change as their network grows.
  const forwardedIps = [
    ...(req.headers.get("x-forwarded-for") || "").split(","),
    req.headers.get("x-real-ip") || "",
  ].map((ip) => ip.trim()).filter(Boolean);
  if (!forwardedIps.length) return json({ error: "Unable to verify payment source" }, 400);
  const hosts = ["www.payfast.co.za", "sandbox.payfast.co.za", "w1w.payfast.co.za", "w2w.payfast.co.za"];
  const allowedIps = new Set<string>();
  for (const host of hosts) {
    try {
      for (const ip of await Deno.resolveDns(host, "A")) allowedIps.add(ip);
    } catch (_) {
      // A DNS lookup failure for one host must not block other valid hosts.
    }
  }
  if (!forwardedIps.some((ip) => allowedIps.has(ip))) {
    return json({ error: "Untrusted payment source" }, 400);
  }

  const validationHost = sandbox ? "sandbox.payfast.co.za" : "www.payfast.co.za";
  const validation = await fetch(`https://${validationHost}/eng/query/validate`, {
    method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" }, body: rawBody,
  });
  if (!validation.ok || (await validation.text()).trim() !== "VALID") {
    return json({ error: "PayFast could not validate this notification" }, 400);
  }

  const headers = { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` };
  const orderResult = await fetch(
    `${supabaseUrl}/rest/v1/scholentra_orders?payment_reference=eq.${encodeURIComponent(reference)}&select=id,amount_cents,payment_status`,
    { headers },
  );
  if (!orderResult.ok) return json({ error: "Order lookup failed" }, 500);
  const [order] = await orderResult.json();
  if (!order) return json({ error: "Unknown order reference" }, 404);
  if (Math.abs(Number(order.amount_cents) / 100 - gross) > 0.001) return json({ error: "Payment amount mismatch" }, 400);

  if (params.get("payment_status") === "COMPLETE" && order.payment_status !== "complete") {
    const paymentPatch = await fetch(`${supabaseUrl}/rest/v1/scholentra_payments?order_id=eq.${order.id}&status=eq.pending`, {
      method: "PATCH", headers: { ...headers, "Content-Type": "application/json" },
      body: JSON.stringify({
        status: "complete", provider_reference: params.get("pf_payment_id"),
        provider_payload: Object.fromEntries(params.entries()), confirmed_at: new Date().toISOString(),
      }),
    });
    if (!paymentPatch.ok) return json({ error: "Payment record update failed" }, 500);
    const orderPatch = await fetch(`${supabaseUrl}/rest/v1/scholentra_orders?id=eq.${order.id}&payment_status=eq.pending`, {
      method: "PATCH", headers: { ...headers, "Content-Type": "application/json" },
      body: JSON.stringify({ payment_status: "complete", order_status: "paid" }),
    });
    if (!orderPatch.ok) return json({ error: "Order confirmation failed" }, 500);
  }
  if (params.get("payment_status") === "FAILED" && order.payment_status === "pending") {
    const failedPayment = await fetch(`${supabaseUrl}/rest/v1/scholentra_payments?order_id=eq.${order.id}&status=eq.pending`, {
      method: "PATCH", headers: { ...headers, "Content-Type": "application/json" },
      body: JSON.stringify({ status: "failed", provider_payload: Object.fromEntries(params.entries()) }),
    });
    if (!failedPayment.ok) return json({ error: "Failed payment update could not be saved" }, 500);
    const failedOrder = await fetch(`${supabaseUrl}/rest/v1/scholentra_orders?id=eq.${order.id}&payment_status=eq.pending`, {
      method: "PATCH", headers: { ...headers, "Content-Type": "application/json" },
      body: JSON.stringify({ payment_status: "failed" }),
    });
    if (!failedOrder.ok) return json({ error: "Failed order update could not be saved" }, 500);
  }
  return new Response("OK", { status: 200 });
});
