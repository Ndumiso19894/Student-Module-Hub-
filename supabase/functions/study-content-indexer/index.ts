import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import * as pdfjs from "npm:pdfjs-dist@4.10.38/legacy/build/pdf.mjs";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info, x-study-indexer-secret",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { ...cors, "Content-Type": "application/json" } });

async function extractPdf(bytes: Uint8Array) {
  const task = pdfjs.getDocument({
    data: bytes,
    useSystemFonts: true,
    isEvalSupported: false,
    disableFontFace: true,
    verbosity: 0,
  });
  const pdf = await task.promise;
  const pageCount = pdf.numPages;
  const maxPages = Math.min(pageCount, 400);
  const parts: string[] = [];
  let characters = 0;
  try {
    for (let pageNumber = 1; pageNumber <= maxPages; pageNumber++) {
      const page = await pdf.getPage(pageNumber);
      const content = await page.getTextContent();
      const pageText = content.items.map((item: any) =>
        (typeof item.str === "string" ? item.str : "") + (item.hasEOL ? "\n" : " ")
      ).join("");
      if (pageText.trim()) {
        parts.push(pageText);
        characters += pageText.length;
      }
      if (characters >= 500000) break;
    }
  } finally {
    await pdf.destroy();
  }
  return {
    pageCount,
    pagesIndexed: Math.min(maxPages, pageCount),
    text: parts.join("\n").replace(/[ \t]+/g, " ").slice(0, 500000).trim(),
    partial: pageCount > maxPages || characters > 500000,
  };
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "Method not allowed." }, 405);

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceKey) return json({ error: "Indexer is not configured." }, 503);

    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const cronSecret = req.headers.get("x-study-indexer-secret") || "";
    const serviceAuthorized = cronSecret.length > 0 && cronSecret === serviceKey;
    if (!serviceAuthorized) {
      const authHeader = req.headers.get("Authorization") || "";
      if (!authHeader.startsWith("Bearer ")) return json({ error: "Sign-in required." }, 401);
      const userClient = createClient(supabaseUrl, anonKey, {
        global: { headers: { Authorization: authHeader } },
        auth: { persistSession: false, autoRefreshToken: false },
      });
      const { data: userData, error: userError } = await userClient.auth.getUser();
      if (userError || !userData.user) return json({ error: "Invalid or expired session." }, 401);
      const { data: profile } = await admin.from("profiles")
        .select("role").eq("id", userData.user.id).maybeSingle();
      if (profile?.role !== "admin") return json({ error: "Administrator access required." }, 403);
    }

    const body = await req.json().catch(() => ({}));
    if (body?.action !== "index_content") return json({ error: "Unknown action." }, 400);
    const limit = Math.max(1, Math.min(Number(body?.limit || 3), 5));
    const force = body?.force === true;

    const { data: documents, error: documentsError } = await admin.from("documents")
      .select("id,title,module_id,category,academic_year,semester,published")
      .eq("published", true)
      .order("created_at", { ascending: true })
      .limit(500);
    if (documentsError) throw new Error("Could not load published study documents.");

    const documentIds = (documents || []).map((item: any) => item.id);
    if (!documentIds.length) return json({ indexed: 0, skipped: 0, failed: 0, remaining: 0, results: [] });

    const [{ data: sources, error: sourcesError }, { data: previous, error: previousError }] = await Promise.all([
      admin.from("document_sources")
        .select("document_id,provider,external_file_id,storage_path,mime_type,size_bytes,drive_modified_at")
        .in("document_id", documentIds),
      admin.from("study_document_text_index")
        .select("document_id,source_size_bytes,source_modified_at,index_status")
        .in("document_id", documentIds),
    ]);
    if (sourcesError) throw new Error("Could not load study document file sources.");
    if (previousError) throw new Error("Could not load the existing text index.");

    const documentMap = new Map((documents || []).map((item: any) => [item.id, item]));
    const sourceMap = new Map((sources || []).map((item: any) => [item.document_id, item]));
    const previousMap = new Map((previous || []).map((item: any) => [item.document_id, item]));
    const eligible = documentIds.map((id: string) => ({
      document: documentMap.get(id),
      source: sourceMap.get(id),
    })).filter((item: any) =>
      item.document && item.source &&
      item.source.mime_type === "application/pdf" &&
      item.source.storage_path
    );

    const pending = eligible.filter((item: any) => {
      const old = previousMap.get(item.document.id);
      if (force || !old) return true;
      return old.index_status === "failed" ||
        Number(old.source_size_bytes || 0) !== Number(item.source.size_bytes || 0) ||
        String(old.source_modified_at || "") !== String(item.source.drive_modified_at || "");
    });

    const batch = pending.slice(0, limit);
    const results: any[] = [];
    let indexed = 0, skippedNoText = 0, failed = 0;

    for (const item of batch) {
      const document = item.document;
      const source = item.source;
      try {
        const { data: blob, error: downloadError } = await admin.storage
          .from("study-materials").download(source.storage_path);
        if (downloadError || !blob) throw new Error("Stored PDF could not be downloaded.");
        if (blob.size < 8 || blob.size > 40 * 1024 * 1024) {
          throw new Error("PDF is empty or exceeds the 40 MB indexing limit.");
        }
        const bytes = new Uint8Array(await blob.arrayBuffer());
        if (new TextDecoder().decode(bytes.slice(0, 5)) !== "%PDF-") {
          throw new Error("The stored file does not have a valid PDF header.");
        }
        const extracted = await extractPdf(bytes);
        const hasText = extracted.text.length >= 40;
        const status = hasText ? "indexed" : "scanned_no_text";
        const { error: saveError } = await admin.from("study_document_text_index").upsert({
          source_kind: "document",
          source_id: document.id,
          document_id: document.id,
          module_id: document.module_id,
          file_name: String(source.storage_path).split("/").pop() || document.title,
          content_text: extracted.text,
          page_count: extracted.pageCount,
          extracted_characters: extracted.text.length,
          source_size_bytes: source.size_bytes || blob.size,
          source_modified_at: source.drive_modified_at || null,
          index_status: status,
          extraction_error: extracted.partial ? "Partial text index: first 400 pages or 500,000 characters were indexed." : null,
          indexed_at: new Date().toISOString(),
        }, { onConflict: "source_kind,source_id" });
        if (saveError) throw new Error("Could not save extracted PDF text.");
        if (hasText) indexed++; else skippedNoText++;
        results.push({
          document_id: document.id,
          title: document.title,
          pages: extracted.pageCount,
          characters: extracted.text.length,
          status,
          partial: extracted.partial,
        });
      } catch (error) {
        failed++;
        const message = error instanceof Error ? error.message : "PDF text extraction failed.";
        await admin.from("study_document_text_index").upsert({
          source_kind: "document",
          source_id: document.id,
          document_id: document.id,
          module_id: document.module_id,
          file_name: String(source.storage_path).split("/").pop() || document.title,
          content_text: "",
          source_size_bytes: source.size_bytes || null,
          source_modified_at: source.drive_modified_at || null,
          index_status: "failed",
          extraction_error: message.slice(0, 500),
          indexed_at: new Date().toISOString(),
        }, { onConflict: "source_kind,source_id" });
        results.push({ document_id: document.id, title: document.title, status: "failed", error: message });
      }
    }

    return json({
      indexed,
      scanned_no_text: skippedNoText,
      failed,
      processed: batch.length,
      eligible: eligible.length,
      remaining: Math.max(0, pending.length - batch.length),
      note: "Text-based PDFs are searchable. Image-only scanned PDFs need OCR before their page contents can be searched.",
      results,
    });
  } catch (error) {
    console.error("study-content-indexer failed", error);
    return json({ error: error instanceof Error ? error.message : "PDF indexing failed." }, 500);
  }
});
