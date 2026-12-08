// Set link… reads a PID or a viewer's address through the enabled Link instances, and a
// Publication detector sets the links it finds as its agent, logged as Set link… is (PLG-kinds).

import { describe, expect, it } from "vitest";
import { database } from "@/mocks/database";
import { canonicalLinkOf, detectPublications } from "@/mocks/links";

const pid = "uuid:2a8c4f10-1b3e-11e4-8b9a-005056827e51";
const canonical = `https://www.digitalniknihovna.cz/mzk/uuid/${pid}`;

describe("canonicalLinkOf", () => {
  it("turns a PID and the viewer's own address into the canonical link (PLG-kinds)", () => {
    expect(canonicalLinkOf(pid)).toEqual({
      url: canonical,
      instanceId: "00000010-0000-7000-8000-000000000032",
    });
    expect(
      canonicalLinkOf(`https://www.digitalniknihovna.cz/mzk/view/${pid}?page=uuid:0000`),
    ).toEqual({ url: canonical, instanceId: "00000010-0000-7000-8000-000000000032" });
  });

  it("keeps any other web address as typed, and reads nothing else", () => {
    expect(canonicalLinkOf("https://kramerius.mzk.cz/view/uuid:d12")).toEqual({
      url: "https://kramerius.mzk.cz/view/uuid:d12",
      instanceId: null,
    });
    expect(canonicalLinkOf("shelf 12")).toBeNull();
    expect(canonicalLinkOf("ftp://a.cz/x")).toBeNull();
  });

  it("takes no PID while no Link instance is enabled", () => {
    const instances = database.pluginInstances;
    database.pluginInstances = instances.map((instance) =>
      instance.id === "00000010-0000-7000-8000-000000000032"
        ? { ...instance, isEnabled: false }
        : instance,
    );
    try {
      expect(canonicalLinkOf(pid)).toBeNull();
    } finally {
      database.pluginInstances = instances;
    }
  });
});

describe("detectPublications", () => {
  it("sets the links of digitized items as the detector instance, logged as Published (ACT-publish)", () => {
    const index = database.iterations.findIndex(
      (iteration) => iteration.id === "00000018-0000-7000-8000-000000000012",
    );
    const before = database.iterations[index];
    if (before === undefined) {
      throw new Error("IT12 is in the fixtures");
    }

    database.iterations.splice(index, 1, { ...before, progress: "Digitized", links: [] });
    const found = detectPublications("00000010-0000-7000-8000-000000000033");
    const after = database.iterations.find(
      (iteration) => iteration.id === "00000018-0000-7000-8000-000000000012",
    );
    const entry = database.statusLog.findLast(
      (logged) => logged.subjectId === "00000018-0000-7000-8000-000000000012",
    );

    expect(found.map(({ id }) => id)).toContain("00000018-0000-7000-8000-000000000012");
    expect(after).toMatchObject({ progress: "Published" });
    expect(after?.links[0]?.url).toMatch(/^https:\/\/www\.digitalniknihovna\.cz\/mzk\/uuid\/uuid:/);
    expect(entry).toMatchObject({
      code: "iteration.published",
      actor: { kind: "system" },
    });
    expect(after?.links[0]).toMatchObject({
      setBy: null,
      instanceId: "00000010-0000-7000-8000-000000000033",
    });
  });

  it("adds a detector's address beside a person's link, then adds nothing twice", () => {
    const previous = database.iterations;
    const iteration = previous.find(
      (candidate) => candidate.id === "00000018-0000-7000-8000-000000000034",
    );
    if (iteration === undefined) throw new Error("IT34 is in the fixtures");
    const personLinks = iteration.links.filter(
      (link) => link.instanceId !== "00000010-0000-7000-8000-000000000033",
    );
    database.iterations = [{ ...iteration, links: personLinks }];
    try {
      const first = detectPublications("00000010-0000-7000-8000-000000000033");
      const afterFirst = database.iterations[0];
      expect(first.map(({ id }) => id)).toEqual(["00000018-0000-7000-8000-000000000034"]);
      expect(afterFirst?.links).toHaveLength(personLinks.length + 1);
      expect(afterFirst?.links.at(-1)).toMatchObject({
        instanceId: "00000010-0000-7000-8000-000000000033",
        setBy: null,
        isPrimary: false,
      });
      expect(detectPublications("00000010-0000-7000-8000-000000000033")).toEqual([]);
    } finally {
      database.iterations = previous;
    }
  });
});
