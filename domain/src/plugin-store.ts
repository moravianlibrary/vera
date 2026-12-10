// The records the store keeps for installed plugin code and its configured instances.

import type {
  ConfigField,
  ExportRecord,
  Declarations,
  InstancePolicy,
  PluginKind,
  PluginTrigger,
} from "./plugins";

export interface StoredPluginVersion {
  readonly version: string;
  readonly contractVersion: string;
  readonly maxInstances?: number | null;
  readonly signer: string;
  readonly installedAt: string;
  readonly installedBy: string;
  readonly triggers: PluginTrigger[];
  readonly declares: Declarations;
  readonly configFields: ConfigField[];
}

export type StoredInstanceSettings =
  | {
      kind: "Identity";
      labels: { cs?: string; en?: string };
      order: number;
      userIdClaim: string;
      defaultRoleId: string | null;
      matchByEmail: boolean;
      mappings: { claim: string; roleId: string }[];
    }
  | { kind: "Custody"; custodyId: string }
  | { kind: "Restriction"; catalogBases: string[] }
  | { kind: "Message" | "Classifier" | "Identifier"; order: number }
  | { kind: "ExportProfile"; records: ExportRecord[] };

export interface StoredPluginImplementation {
  readonly id: string;
  readonly descriptorId: string;
  readonly name: string;
  readonly kind: PluginKind;
  readonly description: string;
  // Newest first.
  readonly versions: readonly StoredPluginVersion[];
}

export interface StoredPluginInstance {
  readonly id: string;
  readonly name: string;
  readonly names: { cs?: string; en?: string };
  readonly implementationId: string;
  readonly version: string;
  readonly isEnabled: boolean;
  // With the secrets, which the server never sends back.
  readonly configuration: Readonly<Record<string, string>>;
  // PLG-bases; absent or empty for every base.
  readonly catalogBases?: readonly string[];
  // PLG-api-session; absent or null for VERA's default.
  readonly requestLimit?: { readonly requests: number; readonly minutes: number } | null;
  readonly triggers: readonly PluginTrigger[];
  readonly settings: StoredInstanceSettings | null;
  // Absent while it keeps its version's defaults (PLG-upgrade).
  readonly policy?: InstancePolicy;
  readonly createdBy: string;
  readonly createdAt: string;
  readonly lastRunAt: Date | null;
  // A deleted instance is kept, so the runs it made still name it.
  readonly isDeleted: boolean;
  // DOC-identifiers: shipped with VERA, so never deleted.
  readonly isPredefined?: boolean;
}
