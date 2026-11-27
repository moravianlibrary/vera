import { describe, expect, it } from "bun:test";
import { composeFileArgs, psqlArgs, scaleArgs } from "./docker";
import { report, writeResults } from "./results";
import { Toxiproxy } from "./toxiproxy";

describe("chaos result helpers", () => {
  it("scales a Compose worker service with the requested replica count", () => {
    expect(scaleArgs("worker", 2)).toEqual(["-d", "--scale", "worker=2", "worker"]);
  });

  it("adds scenario overlays to the isolated vera-chaos Compose project", () => {
    const args = composeFileArgs(["compose.chaos-disk-full.yaml"]);
    expect(args.slice(0, 6)).toEqual([
      "docker",
      "compose",
      "-p",
      "vera-chaos",
      "--project-directory",
      "deploy/compose",
    ]);
    expect(args.slice(-2)).toEqual(["-f", "deploy/compose/compose.chaos-disk-full.yaml"]);
  });

  it("runs bounded PostgreSQL queries with the requested database role", () => {
    expect(psqlArgs("select 1", "postgres")).toEqual([
      "psql",
      "-X",
      "-U",
      "postgres",
      "-d",
      "vera",
      "-Atc",
      "select 1",
    ]);
  });

  it("returns the observed check and its verdict", () => {
    expect(report("health", "200", 503, false)).toEqual({
      name: "health",
      expected: "200",
      observed: 503,
      pass: false,
    });
  });

  it("writes a dated JSON results file", async () => {
    const path = await writeResults([
      { name: "answer", expected: "200", observed: 200, pass: true },
    ]);
    expect(path).toMatch(/^tools\/chaos\/out\/\d{4}-\d{2}-\d{2}\/results\.json$/);
    expect(await Bun.file(path).json()).toMatchObject({ checks: [{ name: "answer", pass: true }] });
  });

  it("sends proxy and toxic operations to Toxiproxy's HTTP API", async () => {
    const calls: Array<{ url: string; method: string; body: string | undefined }> = [];
    const originalFetch = globalThis.fetch;
    globalThis.fetch = (async (input, init) => {
      calls.push({
        url: String(input),
        method: init?.method ?? "GET",
        body: init?.body?.toString(),
      });
      return new Response(null, { status: 204 });
    }) as typeof fetch;
    try {
      const proxy = new Toxiproxy("http://proxy.test");
      await proxy.create("postgres", "0.0.0.0:5432", "postgres:5432");
      await proxy.enable("postgres", false);
      await proxy.addToxic("postgres", {
        name: "slow",
        type: "latency",
        stream: "upstream",
        attributes: { latency: 2000 },
      });
      await proxy.removeToxic("postgres", "slow");
      expect(calls.map(({ url, method }) => [url, method])).toEqual([
        ["http://proxy.test/proxies", "POST"],
        ["http://proxy.test/proxies/postgres", "POST"],
        ["http://proxy.test/proxies/postgres/toxics", "POST"],
        ["http://proxy.test/proxies/postgres/toxics/slow", "DELETE"],
      ]);
      const toxicCall = calls.at(2);
      expect(toxicCall && JSON.parse(toxicCall.body ?? "{}").attributes).toEqual({ latency: 2000 });
    } finally {
      globalThis.fetch = originalFetch;
    }
  });

  it("sends a Toxiproxy timeout toxic with no timeout limit", async () => {
    const originalFetch = globalThis.fetch;
    let body = "";
    globalThis.fetch = (async (_input, init) => {
      body = init?.body?.toString() ?? "";
      return new Response(null, { status: 201 });
    }) as typeof fetch;
    try {
      await new Toxiproxy("http://proxy.test").addToxic("catalog", {
        name: "hang",
        type: "timeout",
        stream: "downstream",
        attributes: { timeout: 0 },
      });
      expect(JSON.parse(body)).toMatchObject({ type: "timeout", attributes: { timeout: 0 } });
    } finally {
      globalThis.fetch = originalFetch;
    }
  });
});
