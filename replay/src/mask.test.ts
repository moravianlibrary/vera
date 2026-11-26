import { describe, expect, it } from "bun:test";
import { mask } from "./mask";

describe("mask", () => {
  it("leaves seed ids literal and masks generated ids in response order", () => {
    const earlier = "019efdef-9f00-7000-8000-000000000001";
    const later = "019efdef-9f00-7000-8000-000000000002";
    const seedCategory = "00000005-0000-7000-8000-000000000022";

    expect(mask([later, seedCategory, earlier, later, "B-0143"], "decisions")).toEqual([
      "<U1>",
      seedCategory,
      "<U2>",
      "<U1>",
      "B-0143",
    ]);
  });
});
