// L113: what the base seed's custody and classifier fakes would answer for each generated request,
// so the seed loader writes it instead of calling paced plugins for thousands of requests.
// The rules are FakeRecords.place and FakeRecords.suggest in backend/testing.

type Row = Record<string, any>;

interface Classifier {
  id: string;
  strategy: "PlaceOfPublication" | "MaterialType";
}

export function placeAndSuggest(base: Row, categories: Row[], documents: Row[], requests: Row[]) {
  const fakes = base.fakes ?? {};
  const rules: Row[] = fakes.custodyRules ?? [];
  const explicit: Record<string, string[]> = fakes.custodyPlacements ?? {};
  const places: string[] = fakes.moravianPlaces ?? [];
  const leaves: Record<string, Row> = fakes.materialLeaves ?? {};

  const allCategories = new Map<string, Row>();
  for (const category of [...(base.collections?.categories ?? []), ...categories]) {
    allCategories.set(category.id, category);
  }
  const parents = new Set([...allCategories.values()].map((category) => category.parentId));
  const isLeaf = (id: string) => allCategories.has(id) && !parents.has(id);
  const custodies = new Set<string>(
    (base.collections?.requestCustodies ?? []).map((custody: Row) => custody.id),
  );
  const classifiers = classifiersOf(base);
  const documentsById = new Map(documents.map((document) => [document.id, document]));

  for (const request of requests) {
    const document = documentsById.get(request.documentId);
    if (document === undefined) continue;
    const named =
      explicit[request.id] ??
      rules
        .filter(
          (rule) =>
            (rule.documentType === undefined || rule.documentType === document.type) &&
            (rule.projectId === undefined || rule.projectId === request.projectId) &&
            (rule.catalogId === undefined || rule.catalogId === document.catalogId),
        )
        .map((rule) => rule.custodyId as string);
    request.placements = [...new Set(named)].filter((id) => custodies.has(id));
    request.suggestion =
      request.checkedAt == null
        ? null
        : suggestionOf(document, classifiers, places, leaves, isLeaf);
  }
}

// The enabled classifier instances in the order VERA asks them (instance position).
function classifiersOf(base: Row): Classifier[] {
  const strategies: Record<string, Classifier["strategy"]> = {
    "cz.mzk.vera.place-of-publication": "PlaceOfPublication",
    "cz.mzk.vera.material-type": "MaterialType",
  };
  return (base.collections?.pluginInstances ?? [])
    .filter((instance: Row) => instance.isEnabled && !instance.isDeleted)
    .filter((instance: Row) => strategies[instance.implementationId] !== undefined)
    .map((instance: Row) => ({
      id: instance.id,
      strategy: strategies[instance.implementationId]!,
    }));
}

function suggestionOf(
  document: Row,
  classifiers: Classifier[],
  places: string[],
  leaves: Record<string, Row>,
  isLeaf: (id: string) => boolean,
) {
  for (const classifier of classifiers) {
    let categoryId: string | null = null;
    let why: string | null = null;
    if (classifier.strategy === "PlaceOfPublication" && document.type === "Periodical") {
      const title = String(document.title ?? "").toLocaleLowerCase("cs");
      if (places.some((place) => title.includes(place))) {
        categoryId = "00000005-0000-7000-8000-000000000021";
        why = "Periodical, Moravian place of publication";
      }
    } else if (classifier.strategy === "MaterialType") {
      const leaf = leaves[document.type];
      if (leaf !== undefined) {
        categoryId = leaf.categoryId;
        why = leaf.reason;
      }
    }
    if (categoryId !== null && why !== null && isLeaf(categoryId)) {
      return { categoryId, classifierId: classifier.id, reason: { en: why } };
    }
  }
  return null;
}
