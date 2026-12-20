# Scholentra UNISA important-dates monitor

The daily GitHub Actions workflow checks the official UNISA pages configured in `public.unisa_date_sources` once per day at 05:00 UTC (07:00 South African time). It compares page content hashes and records date-related excerpts when a page changes.

## Required repository secrets

Configure these in GitHub → Settings → Secrets and variables → Actions:

- `SUPABASE_SERVICE_ROLE_KEY`: the project service-role key. Store it only as a GitHub Actions secret; never commit it or expose it in browser code.

Only the `SUPABASE_SERVICE_ROLE_KEY` secret is required. The Scholentra project URL is configured as a non-secret default in the script.\n\nThe workflow can also be started manually from Actions → Daily UNISA important-dates monitor → Run workflow.

## Review and publishing

A detected page change is a review lead, not proof that a date changed. An administrator must open the linked official UNISA page, verify the applicable qualification/intake and exact dates, then add or update a record in Admin Insights → UNISA Important Dates. The homepage only displays records with status `published`.

Opening and closing countdown thresholds are configurable per date record. The homepage automatically changes the status between Opening soon, Open now, Closing soon and Closed. It does not invent a closing date when UNISA has not published one.

## Source coverage

Initial monitored pages include UNISA's undergraduate application FAQs, honours/postgraduate application information and registration landing page. Add other official UNISA pages to `unisa_date_sources` as required. A failed page fetch is logged in Admin Insights and does not erase the last successful content hash.
