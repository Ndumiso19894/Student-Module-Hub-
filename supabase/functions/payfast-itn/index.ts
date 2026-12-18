import CryptoJS from "npm:crypto-js@4.2.0";

const formValue = (value: string) => new URLSearchParams({ v: value.trim() }).toString().slice(2);
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function ipv4Number(ip: string): number | null {
  const parts = ip.split(".");
  if (parts.length !== 4) return null;
  const octets = parts.map((part) => Number(part));
  if (octets.some((part, i) => !/^\d{1,3}$/.test(parts[i]) || part < 0 || part > 255)) return null;
  return (((octets[0] << 24) >>> 0) + (octets[1] << 16) + (octets[2] << 8) + octets[3]) >>> 0;
}

function isInCidr(ip: string, cidr: string): boolean {
  const [network, prefixText] = cidr.split("/");
  const addressNumber = ipv4Number(ip);
  const networkNumber = ipv4Number(network);
  const prefix = Number(prefixText);
  if (addressNumber === null || networkNumber === null || !Number.isInteger(prefix) || prefix < 0 || prefix > 32) return false;
  const mask = prefix === 0 ? 0 : (0xffffffff << (32 - prefix)) >>> 0;
  return (addressNumber & mask) === (networkNumber & mask);
}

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
  // PayFast's ITN verification example includes every posted field except
  // signature, including blank custom fields. Do not trim ITN values: the
  // notification signature must be calculated from the exact returned values.
  const pairs = [...params.entries()].filter(([key]) => key !== "signature");
  const signatureBase = pairs.map(([key, value]) => `${key}=${new URLSearchParams({ v: value }).toString().slice(2)}`).join("&");
  const expected = CryptoJS.MD5(`${signatureBase}&passphrase=${formValue(passphrase)}`).toString();
  if (!params.get("signature") || params.get("signature")!.toLowerCase() !== expected.toLowerCase()) {
    console.warn("[payfast-itn] signature_rejected");
    return json({ error: "Invalid payment signature" }, 400);
  }

  const reference = params.get("m_payment_id");
  const gross = Number(params.get("amount_gross"));
  if (params.get("merchant_id") !== merchantId || !reference || !Number.isFinite(gross) || gross < 5 || !params.get("pf_payment_id")) {
    console.warn("[payfast-itn] payment_fields_rejected");
    return json({ error: "Invalid payment details" }, 400);
  }

  // PayFast's published ITN network includes fixed ranges and a dedicated
  // notification IP. DNS checks are retained to support future host changes.
  // Trust only the client IP supplied by Cloudflare, not arbitrary X-Forwarded-For entries.
  const sourceIp = req.headers.get("cf-connecting-ip") || req.headers.get("x-real-ip") || "";
  const officialRanges = [
    "197.97.145.144/28",
    "41.74.179.192/27",
    "102.216.36.0/28",
    "102.216.36.128/28",
    "144.126.193.139/32",
  ];
  let trustedSource = officialRanges.some((range) => isInCidr(sourceIp, range));
  const hosts = ["www.payfast.co.za", "sandbox.payfast.co.za", "w1w.payfast.co.za", "w2w.payfast.co.za"];
  const allowedIps = new Set<string>();
  for (const host of hosts) {
    try {
      for (const ip of await Deno.resolveDns(host, "A")) allowedIps.add(ip);
    } catch (_) {
      // A DNS lookup failure for one host must not block other valid hosts.
    }
  }
  trustedSource ||= allowedIps.has(sourceIp);
  if (!trustedSource) {
    console.warn("[payfast-itn] source_ip_rejected", { sourceIp: sourceIp || "missing" });
    return json({ error: "Untrusted payment source" }, 400);
  }

  const validationHost = sandbox ? "sandbox.payfast.co.za" : "www.payfast.co.za";
  const validation = await fetch(`https://${validationHost}/eng/query/validate`, {
    method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" }, body: rawBody,
  });
  const validationResult = (await validation.text()).trim();
  if (!validation.ok || validationResult !== "VALID") {
    console.warn("[payfast-itn] provider_validation_rejected", { httpStatus: validation.status, result: validationResult.slice(0, 20) });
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
