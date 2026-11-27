import { describe, expect, test } from "bun:test";
import { chart, parseThresholds } from "./plot";

describe("load plots", () => {
  test("renders a labelled SVG series from sample values", () => {
    const svg = chart("Browse p95", ["1×", "10×"], [120, 240], "milliseconds");
    expect(svg).toContain("<svg");
    expect(svg).toContain("Browse p95");
    expect(svg).toContain("milliseconds");
    expect(svg).toContain("1×");
    expect(svg).toContain("polyline");
  });

  test("recognizes a k6 threshold configuration", () => {
    expect(parseThresholds("thresholds: { 'http_req_duration': ['p(95)<500'] }")).toBe(true);
    expect(parseThresholds("thresholds: {}")).toBe(false);
  });
});
