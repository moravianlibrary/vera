// Reads the versioned export field catalog.

import {
  type ExportFieldCatalog,
  type ExportRequest,
  exportFieldCatalogSchemaV1,
} from "@vera/contract/exports";
import { apiRoutes } from "@vera/contract/routes";
import type { Run } from "@vera/contract/tasks";
import { runSchema } from "@vera/contract/tasks";
import { getJson, postJson } from "@/api/http";

export async function getExportFields(): Promise<ExportFieldCatalog> {
  return getJson(apiRoutes.exportFields, exportFieldCatalogSchemaV1);
}

export async function startExport(request: ExportRequest): Promise<Run> {
  return postJson(apiRoutes.exports, request, runSchema);
}
