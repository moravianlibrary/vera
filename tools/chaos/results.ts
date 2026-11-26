// Keep machine-readable observations beside the scenario's console report.
import { mkdir } from "node:fs/promises";

export type Check = { name: string; expected: string; observed: unknown; pass: boolean };

export async function writeResults(checks: Check[]): Promise<string> {
  const date = new Date().toISOString().slice(0, 10);
  const directory = `tools/chaos/out/${date}`;
  await mkdir(directory, { recursive: true });
  const path = `${directory}/results.json`;
  await Bun.write(path, JSON.stringify({ date, checks }, null, 2) + "\n");
  return path;
}

export function report(name: string, expected: string, observed: unknown, pass: boolean): Check {
  console.log(
    `${pass ? "PASS" : "FAIL"} ${name}: expected ${expected}; saw ${JSON.stringify(observed)}`,
  );
  return { name, expected, observed, pass };
}
