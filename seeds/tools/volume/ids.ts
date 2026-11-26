import { legacyId } from "../legacy-ids";

export function mapLegacy(id: string) {
  const mapped = legacyId(id);
  if (mapped === undefined) throw new Error(`No legacy id mapping for ${id}`);
  return mapped;
}

export const uuid = (id: string) => mapLegacy(id).uuid;
