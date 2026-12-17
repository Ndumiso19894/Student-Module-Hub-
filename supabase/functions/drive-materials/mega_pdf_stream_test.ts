import { assertEquals, assertRejects } from "jsr:@std/assert";
import { createValidatedPdfStream } from "./mega_pdf_stream.ts";

async function* chunks(...values: number[][]): AsyncGenerator<Uint8Array> {
  for (const value of values) yield new Uint8Array(value);
}

Deno.test("accepts a complete PDF and preserves every byte", async () => {
  const bytes = new TextEncoder().encode("%PDF-1.7\nbody\n%%EOF");
  const stream = await createValidatedPdfStream(chunks(Array.from(bytes)), bytes.length);
  const actual = new Uint8Array(await new Response(stream).arrayBuffer());
  assertEquals(Array.from(actual), Array.from(bytes));
});

Deno.test("rejects an empty MEGA download before HTTP response creation", async () => {
  await assertRejects(
    () => createValidatedPdfStream(chunks(), 100),
    Error,
    "empty or incomplete PDF",
  );
});

Deno.test("rejects non-PDF bytes", async () => {
  await assertRejects(
    () => createValidatedPdfStream(chunks([1, 2, 3, 4, 5, 6]), 6),
    Error,
    "not a PDF",
  );
});

Deno.test("fails a truncated transfer instead of silently closing", async () => {
  const bytes = new TextEncoder().encode("%PDF-1.7\nbody");
  const stream = await createValidatedPdfStream(chunks(Array.from(bytes)), bytes.length + 20);
  await assertRejects(
    () => new Response(stream).arrayBuffer(),
    Error,
    "transfer was incomplete",
  );
});

Deno.test("accepts a complete MEGA stream when metadata size is not used for framing", async () => {
  const bytes = new TextEncoder().encode("%PDF-1.7\\nbody\\n%%EOF");
  const stream = await createValidatedPdfStream(chunks(Array.from(bytes)), 0);
  const actual = new Uint8Array(await new Response(stream).arrayBuffer());
  assertEquals(Array.from(actual), Array.from(bytes));
});
