// The List generator plugin played by the mock, choosing items and reporting its shortfall.
import type {
  GenerateAnswer,
  GenerateInput,
  ShortfallCause,
} from "@vera/domain/plugin-api/list-generator";
import { formatShortCalendarDay } from "@/lib/format-date";
import { advisorReasons } from "@/mocks/fixtures/list-generators";

// PLAN-generate-fit: while under the goal, an item that stays within it is taken; one that goes past
// it only when the pages over are fewer than `overfill` times the pages missing before it.
export function fits(filled: number, goal: number, pages: number, overfill: number): boolean {
  const missing = goal - filled;
  const over = filled + pages - goal;
  return missing > 0 && (over <= 0 || over < overfill * missing);
}

function overfillOf(value: string | undefined): number {
  const parsed = Number.parseFloat(value ?? "");
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : 1;
}

export function generate(
  input: GenerateInput,
  configuration: Readonly<Record<string, string>>,
  isAdvisor: boolean,
): GenerateAnswer {
  const overfill = overfillOf(configuration.overfill);
  const leaves = input.leaves;
  const pool = input.pool;
  const isAllowed = (categoryId: string) =>
    input.topCategoryIds.length === 0 ||
    input.topCategoryIds.includes(
      leaves.find((leaf) => leaf.id === categoryId)?.topCategoryId ?? categoryId,
    );
  const pagesIn = (categoryId: string, of: typeof input.members) =>
    of
      .filter((item) => item.iteration.categoryId === categoryId)
      .reduce((sum, item) => sum + item.pages, 0);

  let total = input.members.reduce((sum, item) => sum + item.pages, 0);
  if (!input.hasMix) {
    const picks: GenerateAnswer["picks"] = [];
    for (const item of pool) {
      if (!fits(total, input.pages, item.pages, overfill)) continue;
      if (!isAllowed(item.iteration.categoryId)) continue;
      picks.push({
        iterationId: item.iteration.id,
        why: {
          en: `${item.iteration.priority} priority · asked ${formatShortCalendarDay(item.askedAt.slice(0, 10))}`,
          cs: `${item.iteration.priority} priorita · požádáno ${formatShortCalendarDay(item.askedAt.slice(0, 10))}`,
        },
      });
      total += item.pages;
    }
    return { picks, spreadCount: 0, shortfalls: [] };
  }

  const goalOf = (leaf: GenerateInput["leaves"][number]) => {
    const share = leaf.share ?? 0;
    if (input.allocation === null) return (input.pages * share) / 100;
    const node =
      leaf.nodeId === null ? undefined : input.nodes.find(({ id }) => id === leaf.nodeId);
    const nodeShare = node?.share ?? 0;
    return node === undefined || nodeShare === 0
      ? 0
      : ((input.allocation[node.id] ?? 0) * share) / nodeShare;
  };
  const picks: GenerateAnswer["picks"] = [];
  const picked = new Set<string>();
  const got = new Map(leaves.map((leaf) => [leaf.id, pagesIn(leaf.id, input.members)]));
  const goal = new Map(leaves.map((leaf) => [leaf.id, goalOf(leaf)]));
  const take = (item: (typeof pool)[number], covers: GenerateInput["leaves"][number] | null) => {
    const asked = `${item.iteration.priority} priority · asked ${formatShortCalendarDay(item.askedAt.slice(0, 10))}`;
    const isInPlaceOf = covers !== null && covers.id !== item.iteration.categoryId;
    const rule = isInPlaceOf ? `${asked} · covers ${covers.name}` : asked;
    picks.push({
      iterationId: item.iteration.id,
      why: {
        en: isAdvisor ? (advisorReasons[item.iteration.id] ?? "Fits the mix.") : rule,
        cs: isAdvisor
          ? "Odpovídá mixu."
          : rule
              .replace("priority", "priorita")
              .replace("asked", "požádáno")
              .replace("covers", "pokrývá"),
      },
    });
    picked.add(item.iteration.id);
    total += item.pages;
    const category = item.iteration.categoryId;
    got.set(category, (got.get(category) ?? 0) + item.pages);
  };

  // Each leaf to its share.
  for (const leaf of leaves) {
    const target = goal.get(leaf.id) ?? 0;
    if ((leaf.share ?? 0) === 0 || !isAllowed(leaf.id)) continue;
    for (const item of pool.filter((candidate) => candidate.iteration.categoryId === leaf.id)) {
      if (fits(got.get(leaf.id) ?? 0, target, item.pages, overfill)) take(item, null);
    }
  }

  const shortOf = (categoryId: string) =>
    Math.max(0, (goal.get(categoryId) ?? 0) - (got.get(categoryId) ?? 0));
  const hasSupplyLeft = (categoryId: string) =>
    pool.some((item) => item.iteration.categoryId === categoryId && !picked.has(item.iteration.id));

  // A share whose own category ran out goes to the nearest categories with supply; corrections stay
  // short. One left under its goal with items still there is as close as `overfill` allows.
  let spreadCount = 0;
  const short =
    input.allocation === null
      ? leaves.filter(
          (leaf) => isAllowed(leaf.id) && shortOf(leaf.id) > 0 && !hasSupplyLeft(leaf.id),
        )
      : [];
  for (const leaf of short.toSorted((first, second) => shortOf(second.id) - shortOf(first.id))) {
    let need = shortOf(leaf.id);
    const distanceOf = (item: (typeof pool)[number]) => {
      const category = leaves.find(({ id }) => id === item.iteration.categoryId);
      if (category?.parentId === leaf.parentId) return 0;
      return category?.topCategoryId === leaf.topCategoryId ? 1 : 2;
    };
    const candidates = pool
      .filter((item) => !picked.has(item.iteration.id))
      .filter((item) => isAllowed(item.iteration.categoryId))
      .filter((item) => (leaves.find(({ id }) => id === item.iteration.categoryId)?.share ?? 0) > 0)
      .toSorted((first, second) => distanceOf(first) - distanceOf(second));
    for (const item of candidates) {
      if (fits(0, need, item.pages, overfill)) {
        take(item, leaf);
        need -= item.pages;
        spreadCount += item.iteration.categoryId === leaf.id ? 0 : 1;
      }
    }
  }

  const shortfalls = leaves.flatMap((leaf) => {
    const missing = shortOf(leaf.id);
    const cause = causeOf(missing, leaf.share, isAllowed(leaf.id), hasSupplyLeft(leaf.id));
    return cause === null ? [] : [{ categoryId: leaf.id, pages: Math.round(missing), cause }];
  });
  return { picks, spreadCount, shortfalls };
}

function causeOf(
  missing: number,
  share: number | null,
  isAllowed: boolean,
  hasSupplyLeft: boolean,
): ShortfallCause | null {
  if (share === null) return "unallocated";
  if (missing === 0) return null;
  if (!isAllowed) return "leftOut";
  return hasSupplyLeft ? null : "noSupply";
}
