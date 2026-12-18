import CryptoJS from "npm:crypto-js@4.2.0";

const cors = {
  "Access-Control-Allow-Origin": "https://scholentra.co.za",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-supabase-api-version",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
const formValue = (value: string) => new URLSearchParams({ v: value.trim() }).toString().slice(2);

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const merchantId = Deno.env.get("PAYFAST_MERCHANT_ID");
  const merchantKey = Deno.env.get("PAYFAST_MERCHANT_KEY");
  const passphrase = Deno.env.get("PAYFAST_PASSPHRASE");
  const siteUrl = Deno.env.get("SCHOLENTRA_SITE_URL") || "https://scholentra.co.za";
  const sandbox = (Deno.env.get("PAYFAST_MODE") || "sandbox").toLowerCase() !== "live";
  if (!merchantId || !merchantKey || !passphrase) return json({ error: "Payment gateway is not configured yet." }, 503);

  const authorization = req.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) return json({ error: "Please sign in before checkout." }, 401);
  const userResponse = await fetch(`${supabaseUrl}/auth/v1/user`, { headers: { apikey: anonKey, Authorization: authorization } });
  if (!userResponse.ok) return json({ error: "Your session is invalid. Please sign in again." }, 401);
  const user = await userResponse.json();
  if (!user?.id || !user?.email) return json({ error: "A verified account email is required for checkout." }, 400);

  const input = await req.json().catch(() => null);
  if (!input || typeof input.serviceId !== "string" || typeof input.instructions !== "string") {
    return json({ error: "Choose a service and describe the support you need." }, 400);
  }
  const instructions = input.instructions.trim();
  if (instructions.length < 10 || instructions.length > 5000) return json({ error: "Please provide between 10 and 5,000 characters of instructions." }, 400);
  const moduleCode = typeof input.moduleCode === "string" ? input.moduleCode.trim().slice(0, 80) : "";
  const deadline = typeof input.deadline === "string" && /^\d{4}-\d{2}-\d{2}$/.test(input.deadline) ? input.deadline : null;

  const headers = { apikey: serviceKey, Authorization: `Bearer ${serviceKey}`, "Content-Type": "application/json" };
  const serviceResponse = await fetch(`${supabaseUrl}/rest/v1/scholentra_services?id=eq.${encodeURIComponent(input.serviceId)}&active=eq.true&select=id,title,price_cents,requires_module`, { headers });
  if (!serviceResponse.ok) return json({ error: "Unable to load the selected service." }, 500);
  const [service] = await serviceResponse.json();
  if (!service || !Number.isSafeInteger(Number(service.price_cents)) || Number(service.price_cents) < 500) {
    return json({ error: "This service is not available for online purchase yet." }, 409);
  }
  if (service.requires_module && !moduleCode) return json({ error: "Please enter the module code or subject." }, 400);

  const profileResponse = await fetch(`${supabaseUrl}/rest/v1/profiles?id=eq.${user.id}&select=display_name`, { headers });
  const profiles = profileResponse.ok ? await profileResponse.json() : [];
  const customerName = String(profiles[0]?.display_name || user.user_metadata?.display_name || "").slice(0, 120);
  const amountCents = Number(service.price_cents);
  const reference = `SCH-${crypto.randomUUID().replaceAll("-", "").toUpperCase()}`;
  const orderResponse = await fetch(`${supabaseUrl}/rest/v1/scholentra_orders`, {
    method: "POST", headers: { ...headers, Prefer: "return=representation" },
    body: JSON.stringify({
      customer_id: user.id, customer_email: user.email, customer_name: customerName, service_id: service.id, service_title_snapshot: service.title,
      amount_cents: amountCents, currency: "ZAR", module_code: moduleCode, instructions,
      deadline, payment_reference: reference,
    }),
  });
  if (!orderResponse.ok) return json({ error: "We could not create your order. Please try again." }, 500);
  const [order] = await orderResponse.json();
  const paymentResponse = await fetch(`${supabaseUrl}/rest/v1/scholentra_payments`, {
    method: "POST", headers, body: JSON.stringify({ order_id: order.id, amount_cents: amountCents, status: "pending" }),
  });
  if (!paymentResponse.ok) {
    await fetch(`${supabaseUrl}/rest/v1/scholentra_orders?id=eq.${order.id}`, {
      method: "PATCH", headers, body: JSON.stringify({ order_status: "cancelled" }),
    });
    return json({ error: "We could not initialise payment. Please try again." }, 500);
  }

  const fields: Record<string, string> = {
    merchant_id: merchantId,
    merchant_key: merchantKey,
    return_url: `${siteUrl}/payment-return.html?reference=${encodeURIComponent(reference)}`,
    cancel_url: `${siteUrl}/assignment-support.html?payment=cancelled`,
    notify_url: `${supabaseUrl}/functions/v1/payfast-itn`,
    email_address: user.email,
    m_payment_id: reference,
    amount: (amountCents / 100).toFixed(2),
    item_name: `Scholentra: ${service.title}`.slice(0, 100),
    item_description: `Order ${reference}`.slice(0, 255),
  };
  const base = Object.entries(fields).map(([k, v]) => `${k}=${formValue(v)}`).join("&");
  fields.signature = CryptoJS.MD5(`${base}&passphrase=${formValue(passphrase)}`).toString();
  return json({
    orderId: order.id, reference, amount: (amountCents / 100).toFixed(2),
    action: sandbox ? "https://sandbox.payfast.co.za/eng/process" : "https://www.payfast.co.za/eng/process",
    fields,
  });
});
