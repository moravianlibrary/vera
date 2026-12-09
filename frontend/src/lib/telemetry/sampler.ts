import {
  ParentBasedSampler,
  type Sampler,
  SamplingDecision,
  TraceIdRatioBasedSampler,
} from "@opentelemetry/sdk-trace";

const alwaysSampled = new Set(["page view", "act", "error", "web vital"]);

export function telemetrySampler(ratio: number): Sampler {
  const ratioSampler = new ParentBasedSampler({ root: new TraceIdRatioBasedSampler(ratio) });
  return {
    shouldSample(context, traceId, spanName, spanKind, attributes, links) {
      if (alwaysSampled.has(spanName)) {
        return { decision: SamplingDecision.RECORD_AND_SAMPLED };
      }
      return ratioSampler.shouldSample(context, traceId, spanName, spanKind, attributes, links);
    },
    toString: () => `vera-selective(${ratio})`,
  };
}
