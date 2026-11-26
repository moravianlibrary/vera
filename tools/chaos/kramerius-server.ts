// Replay recorded registry responses for the Kramerius plugin.
const files = new Map<string, string>();
for (const path of new Bun.Glob("*.json").scanSync("/recorded")) {
  const match = path.match(/^(MZK01-[^.]+)\.(sysno|ccnb|barcode)\.json$/);
  if (match) files.set(`${match[1]}:${match[2]}`, path);
}

Bun.serve({
  hostname: "0.0.0.0",
  port: 80,
  async fetch(request) {
    const query = new URL(request.url).searchParams.get("q") ?? "";
    const field = query.includes("id_sysno")
      ? "sysno"
      : query.includes("id_ccnb")
        ? "ccnb"
        : "barcode";
    const digits = query.match(/[0-9]{6,}/g)?.at(-1);
    const path = digits ? files.get(`MZK01-${digits}:${field}`) : undefined;
    if (!path) return Response.json({ response: { docs: [], numFound: 0, start: 0 } });
    return new Response(Bun.file(`/recorded/${path}`), {
      headers: { "content-type": "application/json" },
    });
  },
});
