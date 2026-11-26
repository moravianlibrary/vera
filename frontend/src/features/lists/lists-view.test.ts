// The hand-off from an intention's card to a new list: what the URL carries survives the trip.

import { describe, expect, it } from "vitest";
import { generationHrefOf, generationStartOf } from "@/features/lists/lists-view";

const paramsOf = (href: string) => new URLSearchParams(href.split("?")[1]);

describe("generationHrefOf and generationStartOf", () => {
  it("carry the intention, the pages and a correcting run's allocation", () => {
    const start = {
      intentionId: "00000007-0000-7000-8000-000000000008",
      pages: 3000,
      allocation: {
        "00000005-0000-7000-8000-000000000021": 1650,
        "00000005-0000-7000-8000-000000000022": 1350,
      },
    };
    const href = generationHrefOf(start);

    expect(href).toBe(
      "/lists/new?generate&shape=00000007-0000-7000-8000-000000000008&pages=3000&alloc=00000005-0000-7000-8000-000000000021:1650,00000005-0000-7000-8000-000000000022:1350",
    );
    expect(generationStartOf(paramsOf(href))).toEqual(start);
  });

  it("is nothing without generate, and drops what does not read", () => {
    expect(generationStartOf(new URLSearchParams("shape=i8"))).toBeNull();
    expect(generationStartOf(new URLSearchParams("generate&pages=x&alloc=c1:y"))).toEqual({
      intentionId: null,
      pages: null,
      allocation: null,
    });
  });
});
