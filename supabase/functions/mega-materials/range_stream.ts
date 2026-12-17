export async function createExactRangeStream(
  source: AsyncIterable<Uint8Array> & { destroy?: () => void },
  expectedBytes: number,
  verifyPdfHeader: boolean,
): Promise<ReadableStream<Uint8Array>> {
  if (!Number.isSafeInteger(expectedBytes) || expectedBytes < 1) {
    throw new Error("Invalid MEGA download range length.");
  }

  const iterator = source[Symbol.asyncIterator]();
  const buffered: Uint8Array[] = [];
  let bufferedBytes = 0;
  let totalRead = 0;
  const prefixNeeded = verifyPdfHeader ? 5 : 1;

  try {
    while (bufferedBytes < prefixNeeded) {
      const item = await iterator.next();
      if (item.done) throw new Error("MEGA returned an empty or incomplete PDF range.");
      const chunk = new Uint8Array(item.value);
      if (chunk.length === 0) continue;
      totalRead += chunk.length;
      bufferedBytes += chunk.length;
      if (totalRead > expectedBytes) throw new Error("MEGA returned more bytes than requested.");
      buffered.push(chunk);
    }

    if (verifyPdfHeader) {
      const prefix = new Uint8Array(5);
      let offset = 0;
      for (const chunk of buffered) {
        const count = Math.min(chunk.length, 5 - offset);
        prefix.set(chunk.subarray(0, count), offset);
        offset += count;
        if (offset === 5) break;
      }
      if (new TextDecoder().decode(prefix) !== "%PDF-") {
        throw new Error("The selected MEGA file is not a valid PDF.");
      }
    }
  } catch (error) {
    try { source.destroy?.(); } catch { /* stream already closed */ }
    try { await iterator.return?.(); } catch { /* stream already closed */ }
    throw error;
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
          if (totalRead !== expectedBytes) {
            throw new Error("MEGA transfer was incomplete: received " + totalRead + " of " + expectedBytes + " bytes.");
          }
          controller.close();
          return;
        }

        const chunk = new Uint8Array(item.value);
        if (chunk.length === 0) return;
        totalRead += chunk.length;
        if (totalRead > expectedBytes) {
          throw new Error("MEGA returned more bytes than requested.");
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
