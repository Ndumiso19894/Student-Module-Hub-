export async function createValidatedPdfStream(
  source: AsyncIterable<Uint8Array> & { destroy?: () => void },
  expectedSize = 0,
): Promise<ReadableStream<Uint8Array>> {
  const iterator = source[Symbol.asyncIterator]();
  const buffered: Uint8Array[] = [];
  let prefix = new Uint8Array(0);
  let totalBytes = 0;

  // Read enough bytes before returning HTTP 200 so an empty/error response
  // cannot masquerade as a valid PDF download.
  while (prefix.length < 5) {
    const item = await iterator.next();
    if (item.done) {
      try { source.destroy?.(); } catch { /* already closed */ }
      throw new Error("MEGA returned an empty or incomplete PDF stream.");
    }
    const chunk = new Uint8Array(item.value);
    if (chunk.length === 0) continue;
    buffered.push(chunk);
    totalBytes += chunk.length;
    const merged = new Uint8Array(prefix.length + chunk.length);
    merged.set(prefix);
    merged.set(chunk, prefix.length);
    prefix = merged;
  }

  if (new TextDecoder().decode(prefix.subarray(0, 5)) !== "%PDF-") {
    try { source.destroy?.(); } catch { /* already closed */ }
    throw new Error("MEGA returned data that is not a PDF file.");
  }
  if (Number.isFinite(expectedSize) && expectedSize > 0 && totalBytes > expectedSize) {
    try { source.destroy?.(); } catch { /* already closed */ }
    throw new Error("MEGA PDF stream exceeded its reported file size.");
  }

  let bufferIndex = 0;
  let finished = false;
  return new ReadableStream<Uint8Array>({
    async pull(controller) {
      try {
        if (bufferIndex < buffered.length) {
          controller.enqueue(buffered[bufferIndex++]);
          return;
        }
        if (finished) return;
        const item = await iterator.next();
        if (item.done) {
          finished = true;
          if (totalBytes < 5 || (expectedSize > 0 && totalBytes !== expectedSize)) {
            throw new Error(
              "MEGA PDF transfer was incomplete (received " + totalBytes +
              " of " + expectedSize + " bytes).",
            );
          }
          controller.close();
          return;
        }
        const chunk = new Uint8Array(item.value);
        if (chunk.length === 0) return;
        totalBytes += chunk.length;
        if (expectedSize > 0 && totalBytes > expectedSize) {
          throw new Error("MEGA PDF stream exceeded its reported file size.");
        }
        controller.enqueue(chunk);
      } catch (error) {
        finished = true;
        controller.error(error);
        try { await iterator.return?.(); } catch { /* stream already failed */ }
        try { source.destroy?.(); } catch { /* stream already failed */ }
      }
    },
    async cancel() {
      finished = true;
      try { await iterator.return?.(); } catch { /* stream already closed */ }
      try { source.destroy?.(); } catch { /* stream already closed */ }
    },
  });
}
