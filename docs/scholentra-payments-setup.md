# Scholentra self-service orders and PayFast setup

## What this change adds
- A public service catalogue whose prices are managed in the administrator dashboard.
- A signed-in student checkout flow. The server reads the current service price from Supabase; it never trusts a price sent by the browser.
- Full upfront payment through PayFast hosted checkout.
- Server-to-server ITN verification before an order is marked paid.
- A student order-history page and an administrator queue containing verified paid orders only.
- Separate tables from the existing free `module_requests` workflow.

## Supabase function secrets
Configure these in Supabase Dashboard → Edge Functions → Secrets. Do not commit them to GitHub or paste them into chat.

- `PAYFAST_MODE=sandbox` (keep this until testing is complete)
- `PAYFAST_MERCHANT_ID`
- `PAYFAST_MERCHANT_KEY`
- `PAYFAST_PASSPHRASE`
- `SCHOLENTRA_SITE_URL=https://scholentra.co.za`

The project-provided `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `SUPABASE_SERVICE_ROLE_KEY` are read from the Edge Function environment. Never expose the service-role key to the browser.

## Deployment sequence
1. Review and apply `supabase/migrations/20261218120200_scholentra_paid_orders.sql` to the intended Supabase environment. The migration includes explicit `service_role` grants because newer Supabase projects may not expose new tables automatically, and it restricts one PayFast payment record to each order.
2. Deploy `create-payfast-checkout` and `payfast-itn` Edge Functions.
3. Configure the secrets above using your PayFast Sandbox merchant credentials.
4. Test a successful sandbox payment and confirm that the ITN changes both the payment and order to complete/paid.
5. Test a cancelled/failed payment and verify it never appears in the paid work queue.
6. Confirm a student can only read their own orders and visible progress updates; confirm non-admin accounts cannot edit services or orders.
7. Only after these tests, change to live PayFast credentials and set `PAYFAST_MODE=live`.

## Important payment rules
- The browser redirect back to Scholentra is not proof of payment.
- Only a valid PayFast ITN with matching signature, merchant ID, payment reference, amount and PayFast validation response can mark an order paid.
- The ITN endpoint is public by design and has JWT verification disabled; it performs its own PayFast verification.
- The sandbox uses a test wallet and does not simulate all live payment methods.
- Refunds must be processed in the PayFast merchant dashboard and then reflected in the Scholentra order records by an administrator. No card details are stored by Scholentra.

## Initial catalogue
The migration creates the service categories with no prices and with checkout disabled. Add prices and activate services from Administration → Paid academic-support orders when ready.
