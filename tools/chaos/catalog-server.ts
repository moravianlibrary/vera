// Serve the recorded Aleph OAI pages under the same query shape the adapter sends.
const pages = new Map([
  ["MZK03-VDK", ["MZK03-VDK.1.xml", "MZK03-VDK.2.xml"]],
  ["MZK01-VDK", ["MZK01-VDK.from.xml"]],
]);

Bun.serve({
  hostname: "0.0.0.0",
  port: 80,
  async fetch(request) {
    const query = new URL(request.url).searchParams;
    const token = query.get("resumptionToken");
    const set = query.get("set") ?? (token?.includes("MZK03-VDK") ? "MZK03-VDK" : "MZK01-VDK");
    const list = pages.get(set);
    if (!list)
      return new Response('<error code="noRecordsMatch"/>', {
        status: 200,
        headers: { "content-type": "application/xml" },
      });
    const index = token ? 1 : 0;
    const path = `/recorded/${list[index]}`;
    const file = Bun.file(path);
    if (!(await file.exists())) return new Response("recording missing", { status: 404 });
    return new Response(file, { headers: { "content-type": "application/xml" } });
  },
});
