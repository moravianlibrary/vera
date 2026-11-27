type Sample = {
  scenario: string;
  scale: number;
  metrics: Record<
    string,
    { values?: { "p(50)"?: number; "p(95)"?: number; "p(99)"?: number; rate?: number } }
  >;
};

export function parseThresholds(text: string): boolean {
  return /thresholds\s*:\s*\{[\s\S]*?['"][^'"]+['"]\s*:\s*\[[^\]]+\]/.test(text);
}

const runs: Sample[] = [];
for (const path of process.argv.slice(2)) {
  for await (const file of new Bun.Glob("*.json").scan({ cwd: path, absolute: true })) {
    try {
      const data = await Bun.file(file).json();
      const scenario = file.split("/").pop()?.replace(".json", "") ?? "unknown";
      runs.push({
        scenario,
        scale: Number(path.match(/-(\d+)x?$/)?.[1] ?? 1),
        metrics: data.metrics ?? {},
      });
    } catch {
      /* A metadata file is not a k6 summary. */
    }
  }
}

export function chart(title: string, labels: string[], values: number[], unit: string): string {
  const width = 760,
    height = 420,
    left = 72,
    top = 58,
    plotW = 640,
    plotH = 285;
  const max = Math.max(1, ...values) * 1.12;
  const points = values
    .map(
      (value, index) =>
        `${left + (values.length < 2 ? plotW / 2 : (index * plotW) / (values.length - 1))},${top + plotH - (value / max) * plotH}`,
    )
    .join(" ");
  const ticks = labels
    .map(
      (label, index) =>
        `<text x="${left + (labels.length < 2 ? plotW / 2 : (index * plotW) / (labels.length - 1))}" y="${top + plotH + 28}" text-anchor="middle">${escapeXml(label)}</text>`,
    )
    .join("");
  const dots = values
    .map(
      (value, index) =>
        `<circle cx="${left + (values.length < 2 ? plotW / 2 : (index * plotW) / (values.length - 1))}" cy="${top + plotH - (value / max) * plotH}" r="4" fill="#2563eb"/>`,
    )
    .join("");
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}"><rect width="100%" height="100%" fill="white"/><text x="${left}" y="32" font-family="sans-serif" font-size="20" font-weight="bold">${escapeXml(title)}</text><text x="16" y="${top + plotH / 2}" transform="rotate(-90 16 ${top + plotH / 2})" font-family="sans-serif" font-size="13">${escapeXml(unit)}</text><line x1="${left}" y1="${top + plotH}" x2="${left + plotW}" y2="${top + plotH}" stroke="#555"/><line x1="${left}" y1="${top}" x2="${left}" y2="${top + plotH}" stroke="#555"/><polyline points="${points}" fill="none" stroke="#2563eb" stroke-width="3"/>${dots}${ticks}<text x="${left + plotW / 2}" y="400" text-anchor="middle" font-family="sans-serif" font-size="13">Data scale</text></svg>`;
}
function escapeXml(value: string) {
  return value.replace(
    /[&<>"']/g,
    (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&apos;" })[c] ?? c,
  );
}

if (import.meta.main) {
  if (!runs.length)
    throw new Error("Pass one or more run directories containing k6 summary JSON files.");
  const output = "tools/load/out/charts";
  await Bun.$`mkdir -p ${output}`;
  const scenarios = [...new Set(runs.map((run) => run.scenario))];
  for (const scenario of scenarios)
    for (const percentile of ["p(50)", "p(95)", "p(99)"]) {
      const series = runs
        .filter((run) => run.scenario === scenario)
        .sort((a, b) => a.scale - b.scale);
      const values = series.map((run) => run.metrics.http_req_duration?.values?.[percentile] ?? 0);
      await Bun.write(
        `${output}/${scenario}-${percentile.replace(/[()]/g, "")}.svg`,
        chart(
          `${scenario}: ${percentile} latency`,
          series.map((run) => `${run.scale}×`),
          values,
          "milliseconds",
        ),
      );
    }
  for (const scenario of ["spike", "soak"]) {
    const series = runs.filter((run) => run.scenario === scenario);
    if (series.length)
      await Bun.write(
        `${output}/${scenario}-throughput.svg`,
        chart(
          `${scenario}: throughput`,
          series.map((_, index) => `sample ${index + 1}`),
          series.map((run) => run.metrics.http_reqs?.values?.rate ?? 0),
          "requests per second",
        ),
      );
    const csvFiles = process.argv.slice(2).flatMap((path) => [`${path}/${scenario}.csv`]);
    const durations: number[] = [];
    for (const file of csvFiles) {
      if (!(await Bun.file(file).exists())) continue;
      const lines = (await Bun.file(file).text()).trim().split("\n").slice(1);
      for (const line of lines) {
        const [metric, , value] = line.split(",");
        if (metric === "http_req_duration" && Number.isFinite(Number(value)))
          durations.push(Number(value));
      }
    }
    if (durations.length)
      await Bun.write(
        `${output}/${scenario}-over-time.svg`,
        chart(
          `${scenario}: latency over time`,
          durations.map((_, index) => `${index + 1}`),
          durations,
          "milliseconds",
        ),
      );
  }
}
