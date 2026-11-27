import { expect, test } from "bun:test";
import { join } from "node:path";
import { placeAndSuggest } from "./placements";

// L113: the base seed carries its requests' placements and suggestions; they must stay what the
// custody and classifier fakes answer, or a placing run would disagree with the seed.
test("the base seed's placements and suggestions are what its fakes answer", async () => {
  const base = await Bun.file(join(import.meta.dir, "../../base.json")).json();
  const seeded = base.collections.requests.map((request: Record<string, unknown>) => ({
    placements: request.placements,
    suggestion: request.suggestion,
  }));

  const answered = structuredClone(base);
  for (const request of answered.collections.requests) {
    delete request.placements;
    delete request.suggestion;
  }
  placeAndSuggest(answered, [], answered.collections.documents, answered.collections.requests);

  expect(
    answered.collections.requests.map((request: Record<string, unknown>) => ({
      placements: request.placements,
      suggestion: request.suggestion,
    })),
  ).toEqual(seeded);
});
