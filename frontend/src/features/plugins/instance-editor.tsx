// *New instance* and *Edit configuration…* ([PLG-model] `editInst`;
// [PLG-model]): its name, a field for each key the version is configured with, and what it
// serves. A secret is never shown: blank keeps it, and a new instance must be given one. VERA's
// settings on it sit beside the configuration: an identity's login button, its order, the role a
// new user gets, *match by email* and the claims it maps to roles (one per line, "claim → role");
// a message's or a classifier's order. The user id claim is set when the instance is made and
// shown after. A custody rule's custody, picked from those on User management and bound to it by
// id (ACCESS-custody-by-plugins); its condition is its configuration. Its policy, from its version's declarations as defaults (PLG-upgrade): the tier of
// each property it supplies, which registry states count as an existing copy
// (REG-copy-not-gate), and a harvester's agent. When it runs by itself is set on Schedules, once
// it exists.

import { useQuery } from "@tanstack/react-query";
import type {
  InstanceDraft,
  InstanceSettings,
  PluginImplementation,
  PluginInstanceDetail,
  PluginVersion,
  RequestLimit,
} from "@vera/contract/plugins";
import {
  baseLimitedKinds,
  catalogBaseSchema,
  defaultRequestLimit,
  requestLimitSchema,
} from "@vera/contract/plugins";
import { categoryPathOf, leafCategoriesOf } from "@vera/domain/categories";
import type { Names } from "@vera/domain/names";
import { namesToSave, textIn } from "@vera/domain/names";
import type { EntryPoint, ExportRecord, InstancePolicy } from "@vera/domain/plugins";
import {
  defaultPolicyOf,
  entryPoints,
  isRunnableContract,
  maxPluginTier,
} from "@vera/domain/plugins";
import { schedulableKinds } from "@vera/domain/schedules";
import { useId, useRef, useState } from "react";
import type { Path } from "react-hook-form";
import { Controller } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { z } from "zod";
import { getExportFields } from "@/api/exports";
import {
  createPluginInstance,
  getCustodyInputFields,
  getDocumentTypeSuggestions,
  savePluginInstance,
  tryPluginOnDocument,
} from "@/api/plugins";
import { Field } from "@/components/classification-fields";
import { FormDialog } from "@/components/dialogs/form-dialog";
import { NamesField } from "@/components/fields/names-field";
import { FieldError } from "@/components/iteration-dialogs";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import type { PluginNotice } from "@/features/plugins/plugin-acts";
import { entryPointText } from "@/features/plugins/plugin-words";
import { pluginInvalidations } from "@/features/plugins/use-plugins-query";
import type { Refusal } from "@/hooks/use-action-mutation";
import { useActionMutation } from "@/hooks/use-action-mutation";
import {
  useCategoriesQuery,
  usePluginInstancesQuery,
  useRequestCustodiesQuery,
  useRolesQuery,
} from "@/hooks/use-reference-query";
import { interfaceLanguage } from "@/i18n/language";

const noRole = "none";

// PLG-bases: the bases as typed, each once.
function basesOf(typed: string): string[] {
  return [...new Set(typed.split(/[\s,]+/).filter(Boolean))];
}
// Typed as "->"; "→" is read too.
const mappingArrow = "->";

// PLG-api-session: null when both are empty (VERA's default); undefined when they make no limit.
function requestLimitOf(values: {
  limitRequests: string;
  limitMinutes: string;
}): RequestLimit | null | undefined {
  const requests = values.limitRequests.trim();
  const minutes = values.limitMinutes.trim();
  if (requests === "" && minutes === "") return null;
  const parsed = requestLimitSchema.safeParse({
    requests: /^\d+$/.test(requests) ? Number(requests) : Number.NaN,
    minutes: /^\d+$/.test(minutes) ? Number(minutes) : Number.NaN,
  });
  return parsed.success ? parsed.data : undefined;
}

// A role by its name, as reference data lists them.
interface NamedRole {
  readonly id: string;
  readonly name: string;
}

interface InstanceForm {
  names: Names;
  configuration: Record<string, string>;
  // PLG-bases: separated by spaces or commas; empty for every record.
  catalogBases: string;
  // PLG-api-session: both empty for VERA's default.
  limitRequests: string;
  limitMinutes: string;
  labels: Names;
  order: string;
  userIdClaim: string;
  defaultRoleId: string;
  matchByEmail: boolean;
  mappings: string;
  // A custody rule's custody; empty until one is picked.
  custodyId: string;
  // PLG-upgrade: by property key.
  tiers: Record<string, string>;
  copyStates: string[];
  // EXPORT-records: the records an export profile is offered on.
  exportRecords: string[];
  agentName: string;
  agentEntryPoint: EntryPoint;
}

export function refusalTextsFor(
  t: (key: string, values?: Record<string, unknown>) => string,
  maxInstances?: number | null,
) {
  return {
    "plugin.instance_limit": t("refusals:plugin.instance_limit", {
      max: maxInstances,
      count: maxInstances,
    }),
    "plugin.name_taken": t("instanceEditor.refusalNameTaken"),
    "plugin.config_missing": t("instanceEditor.refusalConfigMissing"),
    "plugin.config_invalid": t("instanceEditor.refusalConfigInvalid"),
    "plugin.user_claim_fixed": t("instanceEditor.refusalClaimFixed"),
    "plugin.last_identity": t("instanceEditor.refusalLastIdentity"),
    "plugin.contract": t("pluginsPage.refusalContract"),
    "plugin.policy": t("instanceEditor.refusalPolicy"),
    "plugin.no_such_custody": t("instanceEditor.refusalCustody"),
    "plugin.identifier": t("instanceEditor.refusalIdentifier"),
    "plugin.identifier_taken": t("instanceEditor.refusalIdentifierTaken"),
    403: t("instanceEditor.refusalForbidden"),
  };
}

// PLG-config-check: a refused configuration value goes beside its field.
function fieldOfRefusal(
  refusal: Refusal,
  fields: readonly { readonly key: string }[],
): Path<InstanceForm> | null {
  if (refusal.code === "plugin.name_taken") return "names";
  if (refusal.code !== "plugin.config_invalid") return null;
  const key = (refusal.errors ?? [])
    .map((error) => /^\/configuration\/(.+)$/.exec(error.pointer)?.[1])
    .find((candidate) => candidate !== undefined);
  return key !== undefined && fields.some((field) => field.key === key)
    ? `configuration.${key}`
    : null;
}

// "group mzk-staff → staff", one a line, the role by its name.
function mappingsOf(text: string, roles: readonly NamedRole[]) {
  return text
    .split("\n")
    .map((line) => line.trim())
    .filter((line) => line !== "")
    .map((line) => {
      const [claim = "", roleName = ""] = line.split(/→|->/).map((part) => part.trim());
      return { claim, roleId: roles.find((role) => role.name === roleName)?.id ?? null, roleName };
    });
}

function formSchemaOf(
  t: (key: string, values?: Record<string, unknown>) => string,
  version: PluginVersion,
  isNew: boolean,
  roles: readonly NamedRole[],
  // A custody rule's choices; null for any other kind.
  custodyIds: ReadonlySet<string> | null,
  // A login's button needs its text.
  isIdentity: boolean,
) {
  return z
    .object({
      names: z
        .object({ cs: z.string().optional(), en: z.string().optional() })
        .refine(
          (names) => !!names.cs?.trim() || !!names.en?.trim(),
          t("instanceEditor.validationName"),
        ),
      configuration: z.record(z.string(), z.string()),
      catalogBases: z
        .string()
        .refine(
          (bases) => basesOf(bases).every((base) => catalogBaseSchema.safeParse(base).success),
          t("instanceEditor.validationBases"),
        ),
      limitRequests: z.string(),
      limitMinutes: z.string(),
      labels: z.object({ cs: z.string().optional(), en: z.string().optional() }),
      order: z.string(),
      userIdClaim: z.string(),
      defaultRoleId: z.string(),
      matchByEmail: z.boolean(),
      mappings: z.string(),
      custodyId: z.string(),
      tiers: z.record(z.string(), z.string()),
      copyStates: z.array(z.string()),
      exportRecords: z.array(z.string()),
      agentName: z.string(),
      agentEntryPoint: z.enum(entryPoints),
    })
    .superRefine((values, context) => {
      for (const field of version.configFields) {
        const value = values.configuration[field.key] ?? "";
        const isEmpty = value.trim() === "";
        // A secret left blank keeps the one set; a new instance has none to keep.
        const isKept = field.isSecret && !isNew;
        if (field.isRequired && isEmpty && !isKept) {
          context.addIssue({
            code: "custom",
            path: ["configuration", field.key],
            message: t("instanceEditor.validationRequired", {
              label: textIn(field.label, interfaceLanguage()),
            }),
          });
        }
        if (!isEmpty && field.type === "number" && !Number.isFinite(Number(value))) {
          context.addIssue({
            code: "custom",
            path: ["configuration", field.key],
            message: t("instanceEditor.validationNumber"),
          });
        }
        if (!isEmpty && field.type === "boolean" && value !== "true" && value !== "false") {
          context.addIssue({
            code: "custom",
            path: ["configuration", field.key],
            message: t("instanceEditor.validationBoolean"),
          });
        }
        if (
          !isEmpty &&
          field.type === "choice" &&
          !(field.options ?? []).some((option) => option.value === value)
        ) {
          context.addIssue({
            code: "custom",
            path: ["configuration", field.key],
            message: t("instanceEditor.validationChoice"),
          });
        }
      }

      for (const { key } of version.declares.properties) {
        const tier = Number(values.tiers[key]);
        if (!Number.isInteger(tier) || tier < 0 || tier > maxPluginTier) {
          context.addIssue({
            code: "custom",
            path: ["tiers", key],
            message: t("instanceEditor.validationTier", { max: maxPluginTier }),
          });
        }
      }

      if ((version.declares.exportRecords ?? []).length > 0 && values.exportRecords.length === 0) {
        context.addIssue({
          code: "custom",
          path: ["exportRecords"],
          message: t("instanceEditor.validationExportRecords"),
        });
      }

      if (requestLimitOf(values) === undefined) {
        context.addIssue({
          code: "custom",
          path: ["limitRequests"],
          message: t("instanceEditor.validationRequestLimit"),
        });
      }

      if (isIdentity && !values.labels.cs?.trim() && !values.labels.en?.trim()) {
        context.addIssue({
          code: "custom",
          path: ["labels"],
          message: t("instanceEditor.validationLabel"),
        });
      }

      if (custodyIds !== null && !custodyIds.has(values.custodyId)) {
        context.addIssue({
          code: "custom",
          path: ["custodyId"],
          message: t("instanceEditor.validationCustody"),
        });
      }

      if (version.declares.agent !== null && values.agentName.trim() === "") {
        context.addIssue({
          code: "custom",
          path: ["agentName"],
          message: t("instanceEditor.validationAgent"),
        });
      }

      const unknown = mappingsOf(values.mappings, roles).find(
        (mapping) => mapping.claim === "" || mapping.roleId === null,
      );
      if (unknown !== undefined) {
        context.addIssue({
          code: "custom",
          path: ["mappings"],
          message: t("instanceEditor.validationMapping", {
            role: unknown.roleName || t("instanceEditor.aRole"),
          }),
        });
      }
    });
}

function settingsOf(
  kind: PluginImplementation["kind"],
  values: InstanceForm,
  roles: readonly NamedRole[],
  declared: readonly ExportRecord[],
): InstanceSettings | null {
  const order = Math.max(1, Number.parseInt(values.order, 10) || 1);
  switch (kind) {
    case "Identity":
      return {
        kind,
        labels: namesToSave(values.labels),
        order,
        userIdClaim: values.userIdClaim.trim(),
        defaultRoleId: values.defaultRoleId === noRole ? null : values.defaultRoleId,
        matchByEmail: values.matchByEmail,
        mappings: mappingsOf(values.mappings, roles).flatMap((mapping) =>
          mapping.roleId === null ? [] : [{ claim: mapping.claim, roleId: mapping.roleId }],
        ),
      };
    case "Custody":
      return { kind, custodyId: values.custodyId };
    case "Message":
    case "Classifier":
    case "Identifier":
      return { kind, order };
    case "ExportProfile": {
      // Every record it declares is no narrowing, so it keeps offering what a new version adds.
      const records = declared.filter((record) => values.exportRecords.includes(record));
      return records.length === declared.length ? null : { kind, records };
    }
    default:
      return null;
  }
}

function policyOf(version: PluginVersion, values: InstanceForm): InstancePolicy {
  return {
    tiers: version.declares.properties.map(({ key }) => ({
      key,
      tier: Number(values.tiers[key]),
    })),
    copyStates: version.declares.rawStates
      .map(({ raw }) => raw)
      .filter((raw) => values.copyStates.includes(raw)),
    agent:
      version.declares.agent === null
        ? null
        : { name: values.agentName.trim(), entryPoint: values.agentEntryPoint },
  };
}

interface InstanceEditorDialogProps {
  onClose: () => void;
  implementation: PluginImplementation;
  // Null for a new one.
  instance: PluginInstanceDetail | null;
  // Instances of its kind, for a new one's place in the order.
  kindCount: number;
  onSaved: (notice: PluginNotice, instanceId: string) => void;
}

export function InstanceEditorDialog({
  onClose,
  implementation,
  instance,
  kindCount,
  onSaved,
}: InstanceEditorDialogProps) {
  const { t } = useTranslation("plugins");
  const exportFields = useQuery({ queryKey: ["exportFields"], queryFn: getExportFields });
  const documentTypes = useQuery({
    queryKey: ["plugins", "suggestions", "documentType"],
    queryFn: getDocumentTypeSuggestions,
  });
  const custodyInputs = useQuery({
    queryKey: ["plugins", "inputs", "custody"],
    queryFn: getCustodyInputFields,
  });
  const jqInputs = useRef<Record<string, HTMLTextAreaElement | null>>({});
  const [tryDocumentId, setTryDocumentId] = useState("");
  const [tryAnswer, setTryAnswer] = useState<{
    result: string;
    detail: string;
    publicText?: Record<string, string>;
    internalText?: Record<string, string>;
  } | null>(null);
  const [trying, setTrying] = useState(false);
  const id = useId();
  const { data: roles = [] } = useRolesQuery();
  const { data: categories = [] } = useCategoriesQuery();
  const { data: referenceInstances = [] } = usePluginInstancesQuery();
  const isCustody = implementation.kind === "Custody";
  const { data: custodies = [] } = useRequestCustodiesQuery({ isEnabled: isCustody });
  // ACCESS-fallback: it holds only what no rule placed, so no rule picks it.
  const pickable = custodies.filter((custody) => !custody.isFallback);
  const isNew = instance === null;
  const version =
    implementation.versions.find((candidate) =>
      isNew
        ? isRunnableContract(candidate.contractVersion)
        : candidate.version === instance.version,
    ) ?? implementation.versions[0];
  const save = useActionMutation({
    call: (draft: InstanceDraft) =>
      instance === null
        ? createPluginInstance({ ...draft, implementationId: implementation.id })
        : savePluginInstance(instance.id, draft),
    invalidates: pluginInvalidations,
    refusalTexts: refusalTextsFor(t, version?.maxInstances),
  });
  if (version === undefined) {
    return null;
  }

  const settings = instance?.settings ?? null;
  const identity = settings?.kind === "Identity" ? settings : null;
  const roleName = (roleId: string) => roles.find((role) => role.id === roleId)?.name ?? roleId;
  const isIdentity = implementation.kind === "Identity";
  const readsBases = (baseLimitedKinds as readonly string[]).includes(implementation.kind);
  const hasOrder =
    implementation.kind === "Message" ||
    implementation.kind === "Classifier" ||
    implementation.kind === "Identifier" ||
    implementation.kind === "Identity";
  const configured = new Map(Object.entries(instance?.configuration ?? {}));
  const policy = instance?.policy ?? defaultPolicyOf(version.declares);
  const { declares } = version;

  return (
    <FormDialog<InstanceForm>
      isOpen
      onClose={onClose}
      title={
        isNew
          ? t("instanceEditor.newInstanceTitle", { name: implementation.name })
          : t("instanceEditor.editTitle", { name: instance.name })
      }
      description={t("instanceEditor.description", { name: implementation.name })}
      schema={formSchemaOf(
        t,
        version,
        isNew,
        roles,
        isCustody ? new Set(pickable.map((custody) => custody.id)) : null,
        isIdentity,
      )}
      defaultValues={{
        names: instance?.names ?? {},
        configuration: Object.fromEntries(
          version.configFields.map((field) => [field.key, configured.get(field.key) ?? ""]),
        ),
        catalogBases: (instance?.catalogBases ?? []).join(" "),
        limitRequests: instance?.requestLimit ? String(instance.requestLimit.requests) : "",
        limitMinutes: instance?.requestLimit ? String(instance.requestLimit.minutes) : "",
        labels: identity?.labels ?? {},
        order: String(
          settings !== null && "order" in settings ? settings.order : Math.max(1, kindCount + 1),
        ),
        userIdClaim: identity?.userIdClaim ?? "sub",
        defaultRoleId: identity?.defaultRoleId ?? noRole,
        matchByEmail: identity?.matchByEmail ?? false,
        mappings: (identity?.mappings ?? [])
          .map((mapping) => `${mapping.claim} ${mappingArrow} ${roleName(mapping.roleId)}`)
          .join("\n"),
        // ACCESS-custody-delete: a deleted custody's rule waits for another to be picked.
        custodyId:
          settings?.kind === "Custody" &&
          pickable.some((custody) => custody.id === settings.custodyId)
            ? settings.custodyId
            : "",
        tiers: Object.fromEntries(policy.tiers.map(({ key, tier }) => [key, String(tier)])),
        copyStates: [...policy.copyStates],
        exportRecords:
          settings?.kind === "ExportProfile"
            ? [...settings.records]
            : [...(declares.exportRecords ?? [])],
        agentName: policy.agent?.name ?? "",
        agentEntryPoint: policy.agent?.entryPoint ?? "proposals",
      }}
      submitLabel={isNew ? t("instanceEditor.createInstance") : t("instanceEditor.save")}
      fieldOf={(refusal) => fieldOfRefusal(refusal, version.configFields)}
      onSubmit={async (values) => {
        const secrets = new Set(
          version.configFields.filter((field) => field.isSecret).map((field) => field.key),
        );
        const result = await save.run({
          names: namesToSave(values.names),
          // A secret left blank is not sent, so it keeps its value.
          configuration: Object.fromEntries(
            Object.entries(values.configuration).filter(
              ([key, value]) => !(secrets.has(key) && value.trim() === ""),
            ),
          ),
          ...(readsBases ? { catalogBases: basesOf(values.catalogBases) } : {}),
          requestLimit: requestLimitOf(values) ?? null,
          settings: settingsOf(implementation.kind, values, roles, declares.exportRecords ?? []),
          policy: policyOf(version, values),
        });
        if (result.isDone) {
          onSaved(
            isNew
              ? {
                  title: t("instanceEditor.createdTitle", { name: result.value.name }),
                  text: isIdentity
                    ? t("instanceEditor.createdIdentityText")
                    : result.value.triggers.includes("OnSchedule")
                      ? t("instanceEditor.createdText")
                      : t("instanceEditor.createdSimpleText"),
                  tone: "green",
                }
              : {
                  title: t("instanceEditor.savedTitle", { name: result.value.name }),
                  text: t("instanceEditor.savedText"),
                  tone: "green",
                },
            result.value.id,
          );
        }

        return result;
      }}
      render={(form) => (
        <>
          <NamesField
            id={`${id}-name`}
            label={t("instanceEditor.name")}
            placeholder={t("instanceEditor.namePlaceholder")}
            names={form.watch("names")}
            onChange={(names) =>
              form.setValue("names", names, { shouldDirty: true, shouldValidate: true })
            }
          />
          <FieldError message={form.formState.errors.names?.message} />

          {version.configFields.length > 0 && (
            <fieldset className="grid gap-3">
              <legend className="mb-2 text-xs font-semibold text-muted-foreground">
                {t("instanceEditor.configuration")}
              </legend>
              {version.configFields.map((field) => {
                const isSet = instance?.secretsSet.includes(field.key) === true;
                const path = `configuration.${field.key}` as const;
                const reference = field.reference;
                const choices =
                  reference?.kind === "category"
                    ? leafCategoriesOf(categories).map((category) => ({
                        id: category.id,
                        name: categoryPathOf(categories, category.id)
                          .map((step) => textIn(step.names, interfaceLanguage()))
                          .join(" / "),
                      }))
                    : reference?.kind === "pluginInstance"
                      ? referenceInstances
                          .filter((candidate) => {
                            return (
                              field.reference?.pluginKind === undefined ||
                              candidate.kind === field.reference.pluginKind
                            );
                          })
                          .map((candidate) => ({
                            id: candidate.id,
                            name: textIn(candidate.names, interfaceLanguage()),
                          }))
                      : reference?.kind === "role"
                        ? roles.map((role) => ({ id: role.id, name: role.name }))
                        : reference?.kind === "custody"
                          ? custodies.map((custody) => ({ id: custody.id, name: custody.name }))
                          : reference?.kind === "exportField"
                            ? (exportFields.data?.fields ?? []).map((item) => ({
                                id: item.name,
                                name: textIn(item.label, interfaceLanguage()),
                              }))
                            : [];
                return (
                  <div key={field.key} className="grid gap-2">
                    <Field
                      id={`${id}-config-${field.key}`}
                      label={textIn(field.label, interfaceLanguage())}
                      hint={`${textIn(field.help, interfaceLanguage())}${field.isRequired ? "" : ` · ${t("instanceEditor.optional")}`}`}
                    >
                      {field.type === "choice" ? (
                        <Select
                          value={form.watch(path) || undefined}
                          onValueChange={(value) =>
                            form.setValue(path, value, { shouldDirty: true })
                          }
                        >
                          <SelectTrigger
                            id={`${id}-config-${field.key}`}
                            aria-label={textIn(field.label, interfaceLanguage())}
                          >
                            <SelectValue placeholder={t("instanceEditor.chooseOption")} />
                          </SelectTrigger>
                          <SelectContent>
                            {(field.options ?? []).map((option) => (
                              <SelectItem key={option.value} value={option.value}>
                                {textIn(option.label, interfaceLanguage())}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      ) : field.type === "reference" ? (
                        <Select
                          value={form.watch(path) || undefined}
                          onValueChange={(value) =>
                            form.setValue(path, value, { shouldDirty: true })
                          }
                        >
                          <SelectTrigger
                            id={`${id}-config-${field.key}`}
                            aria-label={textIn(field.label, interfaceLanguage())}
                          >
                            <SelectValue placeholder={t("instanceEditor.chooseReference")} />
                          </SelectTrigger>
                          <SelectContent>
                            {choices.map((choice) => (
                              <SelectItem key={choice.id} value={choice.id}>
                                {choice.name}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      ) : field.type === "boolean" ? (
                        <Switch
                          id={`${id}-config-${field.key}`}
                          checked={form.watch(path) === "true"}
                          onCheckedChange={(checked) =>
                            form.setValue(path, String(checked), { shouldDirty: true })
                          }
                        />
                      ) : field.type === "jq" ? (
                        <div className="grid gap-2">
                          <div className="flex flex-wrap gap-1">
                            {(custodyInputs.data?.fields ?? []).map((input) => (
                              <Button
                                key={input.path}
                                type="button"
                                variant="outline"
                                size="sm"
                                onClick={() => {
                                  const target = jqInputs.current[field.key];
                                  const current = form.getValues(path);
                                  const start = target?.selectionStart ?? current.length;
                                  const end = target?.selectionEnd ?? start;
                                  const next = `${current.slice(0, start)}${input.path}${current.slice(end)}`;
                                  form.setValue(path, next, { shouldDirty: true });
                                  requestAnimationFrame(() =>
                                    target?.setSelectionRange(
                                      start + input.path.length,
                                      start + input.path.length,
                                    ),
                                  );
                                }}
                              >
                                {input.path}
                              </Button>
                            ))}
                          </div>
                          <Textarea
                            ref={(element) => {
                              jqInputs.current[field.key] = element;
                            }}
                            id={`${id}-config-${field.key}`}
                            className="font-mono text-xs"
                            value={form.watch(path)}
                            onChange={(event) =>
                              form.setValue(path, event.target.value, { shouldDirty: true })
                            }
                          />
                          {(field.input === "custody" || field.input === "document") && (
                            <div className="grid gap-2 sm:grid-cols-[1fr_auto]">
                              <Input
                                aria-label={t("instanceEditor.tryDocumentId")}
                                value={tryDocumentId}
                                onChange={(event) => setTryDocumentId(event.target.value)}
                              />
                              <Button
                                type="button"
                                disabled={trying || tryDocumentId.trim() === ""}
                                onClick={async () => {
                                  setTrying(true);
                                  setTryAnswer(null);
                                  try {
                                    const answer = await tryPluginOnDocument({
                                      implementationId: implementation.id,
                                      version: version.version,
                                      configuration: form.getValues("configuration"),
                                      documentId: tryDocumentId.trim(),
                                    });
                                    setTryAnswer(
                                      answer.result === "match" && isCustody
                                        ? {
                                            ...answer,
                                            detail:
                                              pickable.find(
                                                (custody) =>
                                                  custody.id === form.getValues("custodyId"),
                                              )?.name ?? answer.detail,
                                          }
                                        : answer,
                                    );
                                  } catch (error) {
                                    setTryAnswer({
                                      result: "error",
                                      detail:
                                        error instanceof Error ? error.message : String(error),
                                    });
                                  } finally {
                                    setTrying(false);
                                  }
                                }}
                              >
                                {t("instanceEditor.try")}
                              </Button>
                              {tryAnswer && (
                                <p role="status" className="text-sm sm:col-span-2">
                                  {tryAnswer.result === "match"
                                    ? isCustody
                                      ? t("instanceEditor.tryMatch", {
                                          custody:
                                            pickable.find(
                                              (custody) => custody.id === form.watch("custodyId"),
                                            )?.name ?? t("instanceEditor.pickCustody"),
                                        })
                                      : t("instanceEditor.tryRestrictionMatch")
                                    : tryAnswer.result === "no_match"
                                      ? t("instanceEditor.tryNoMatch")
                                      : tryAnswer.detail}
                                  {tryAnswer.result === "match" && !isCustody && (
                                    <span className="mt-1 block">
                                      {Object.entries(tryAnswer.publicText ?? {}).map(
                                        ([language, text]) => (
                                          <span key={`public-${language}`} className="block">
                                            {t("instanceEditor.tryPublicText", { language, text })}
                                          </span>
                                        ),
                                      )}
                                      {Object.entries(tryAnswer.internalText ?? {}).map(
                                        ([language, text]) => (
                                          <span key={`internal-${language}`} className="block">
                                            {t("instanceEditor.tryInternalText", {
                                              language,
                                              text,
                                            })}
                                          </span>
                                        ),
                                      )}
                                    </span>
                                  )}
                                </p>
                              )}
                            </div>
                          )}
                        </div>
                      ) : field.type === "table" ? (
                        (() => {
                          const columns = field.columns ?? [];
                          const rows = form
                            .watch(path)
                            .split("\n")
                            .filter((row) => row !== "")
                            .map((row) => row.split("->"));
                          const saveRows = (next: string[][]) =>
                            form.setValue(path, next.map((row) => row.join("->")).join("\n"), {
                              shouldDirty: true,
                            });
                          return (
                            <div className="grid gap-2">
                              {rows.map((row, rowIndex) => (
                                <div
                                  key={`${field.key}-${row.join("->")}`}
                                  className="grid gap-2 sm:grid-cols-[1fr_1fr_auto]"
                                >
                                  {columns.map((column, columnIndex) => {
                                    const ref = column.reference;
                                    const options =
                                      ref?.kind === "category"
                                        ? leafCategoriesOf(categories).map((category) => ({
                                            id: category.id,
                                            name: categoryPathOf(categories, category.id)
                                              .map((step) =>
                                                textIn(step.names, interfaceLanguage()),
                                              )
                                              .join(" / "),
                                          }))
                                        : ref?.kind === "pluginInstance"
                                          ? referenceInstances
                                              .filter(
                                                (candidate) =>
                                                  ref.pluginKind === undefined ||
                                                  candidate.kind === ref.pluginKind,
                                              )
                                              .map((candidate) => ({
                                                id: candidate.id,
                                                name: textIn(candidate.names, interfaceLanguage()),
                                              }))
                                          : ref?.kind === "role"
                                            ? roles.map((role) => ({
                                                id: role.id,
                                                name: role.name,
                                              }))
                                            : ref?.kind === "custody"
                                              ? custodies.map((custody) => ({
                                                  id: custody.id,
                                                  name: custody.name,
                                                }))
                                              : ref?.kind === "exportField"
                                                ? (exportFields.data?.fields ?? []).map((item) => ({
                                                    id: item.name,
                                                    name: textIn(item.label, interfaceLanguage()),
                                                  }))
                                                : [];
                                    return ref === undefined ? (
                                      <div key={column.key} className="grid gap-1">
                                        <Input
                                          aria-label={textIn(column.label, interfaceLanguage())}
                                          type={column.type === "number" ? "number" : "text"}
                                          list={
                                            column.suggest === "documentType"
                                              ? `${id}-document-types`
                                              : undefined
                                          }
                                          value={row[columnIndex] ?? ""}
                                          onChange={(event) => {
                                            const next = rows.map((item) => [...item]);
                                            next[rowIndex][columnIndex] = event.target.value;
                                            saveRows(next);
                                          }}
                                        />
                                        {column.suggest === "documentType" && (
                                          <datalist id={`${id}-document-types`}>
                                            {(documentTypes.data ?? []).map((value) => (
                                              <option key={value} value={value} />
                                            ))}
                                          </datalist>
                                        )}
                                        {column.suggest === "documentType" &&
                                          row[columnIndex] &&
                                          !documentTypes.data?.includes(row[columnIndex]) && (
                                            <span className="text-xs text-muted-foreground">
                                              {t("instanceEditor.documentTypeUnseen")}
                                            </span>
                                          )}
                                      </div>
                                    ) : (
                                      <Select
                                        key={column.key}
                                        value={row[columnIndex] || undefined}
                                        onValueChange={(value) => {
                                          const next = rows.map((item) => [...item]);
                                          next[rowIndex][columnIndex] = value;
                                          saveRows(next);
                                        }}
                                      >
                                        <SelectTrigger
                                          aria-label={textIn(column.label, interfaceLanguage())}
                                        >
                                          <SelectValue
                                            placeholder={textIn(column.label, interfaceLanguage())}
                                          />
                                        </SelectTrigger>
                                        <SelectContent>
                                          {options.map((option) => (
                                            <SelectItem key={option.id} value={option.id}>
                                              {option.name}
                                            </SelectItem>
                                          ))}
                                        </SelectContent>
                                      </Select>
                                    );
                                  })}
                                  <Button
                                    type="button"
                                    variant="outline"
                                    size="sm"
                                    onClick={() =>
                                      saveRows(rows.filter((_, index) => index !== rowIndex))
                                    }
                                  >
                                    {t("instanceEditor.removeRow")}
                                  </Button>
                                </div>
                              ))}
                              <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                onClick={() => saveRows([...rows, columns.map(() => "")])}
                              >
                                {t("instanceEditor.addRow")}
                              </Button>
                            </div>
                          );
                        })()
                      ) : (
                        <Input
                          id={`${id}-config-${field.key}`}
                          className="font-mono text-xs"
                          type={
                            field.isSecret
                              ? "password"
                              : field.type === "number"
                                ? "number"
                                : "text"
                          }
                          autoComplete="off"
                          placeholder={
                            field.isSecret && isSet
                              ? t("instanceEditor.secretPlaceholder")
                              : undefined
                          }
                          {...form.register(`configuration.${field.key}`)}
                        />
                      )}
                    </Field>
                    <FieldError
                      message={form.formState.errors.configuration?.[field.key]?.message}
                    />
                  </div>
                );
              })}
            </fieldset>
          )}

          {readsBases && (
            <div className="grid gap-1.5">
              <Field
                id={`${id}-bases`}
                label={t("instanceEditor.catalogBases")}
                hint={t("instanceEditor.catalogBasesHint")}
              >
                <Input
                  id={`${id}-bases`}
                  placeholder="MZK01 MZK03"
                  className="font-mono"
                  {...form.register("catalogBases")}
                />
              </Field>
              <FieldError message={form.formState.errors.catalogBases?.message} />
            </div>
          )}

          <div className="grid gap-1.5">
            <Field
              id={`${id}-limit`}
              label={t("instanceEditor.requestLimit")}
              hint={t("instanceEditor.requestLimitHint", defaultRequestLimit)}
            >
              <div className="flex items-center gap-2 text-sm">
                <Input
                  id={`${id}-limit`}
                  inputMode="numeric"
                  placeholder={String(defaultRequestLimit.requests)}
                  className="w-24 tabular-nums"
                  aria-label={t("instanceEditor.requestLimitRequests")}
                  {...form.register("limitRequests")}
                />
                <span className="text-muted-foreground">{t("instanceEditor.requestLimitPer")}</span>
                <Input
                  inputMode="numeric"
                  placeholder={String(defaultRequestLimit.minutes)}
                  className="w-20 tabular-nums"
                  aria-label={t("instanceEditor.requestLimitMinutes")}
                  {...form.register("limitMinutes")}
                />
                <span className="text-muted-foreground">
                  {t("instanceEditor.requestLimitUnit")}
                </span>
              </div>
            </Field>
            <FieldError message={form.formState.errors.limitRequests?.message} />
          </div>

          {isIdentity && (
            <fieldset className="grid gap-3">
              <legend className="mb-2 text-xs font-semibold text-muted-foreground">
                {t("instanceEditor.login")}
              </legend>
              <NamesField
                id={`${id}-label`}
                label={t("instanceEditor.buttonOnLoginPage")}
                names={form.watch("labels")}
                onChange={(labels) =>
                  form.setValue("labels", labels, { shouldDirty: true, shouldValidate: true })
                }
              />
              <FieldError message={form.formState.errors.labels?.message} />
              <Field
                id={`${id}-claim`}
                label={t("instanceEditor.userIdClaim")}
                hint={isNew ? t("instanceEditor.claimFixed") : undefined}
              >
                {isNew ? (
                  <Input
                    id={`${id}-claim`}
                    className="font-mono text-xs"
                    {...form.register("userIdClaim")}
                  />
                ) : (
                  <p id={`${id}-claim`} className="font-mono text-xs">
                    {identity?.userIdClaim}{" "}
                    <span className="font-sans text-muted-foreground">
                      · {t("instanceEditor.claimFixedText")}
                    </span>
                  </p>
                )}
              </Field>
              <Field id={`${id}-role`} label={t("instanceEditor.defaultRole")}>
                <Controller
                  control={form.control}
                  name="defaultRoleId"
                  render={({ field }) => (
                    <Select value={field.value} onValueChange={field.onChange}>
                      <SelectTrigger id={`${id}-role`} className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value={noRole}>{t("instanceEditor.noRole")}</SelectItem>
                        {roles.map((role) => (
                          <SelectItem key={role.id} value={role.id}>
                            {role.name}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  )}
                />
              </Field>
              <Controller
                control={form.control}
                name="matchByEmail"
                render={({ field }) => (
                  <label htmlFor={`${id}-email`} className="flex items-start gap-2 text-sm">
                    <Checkbox
                      id={`${id}-email`}
                      checked={field.value}
                      onCheckedChange={(checked) => field.onChange(checked === true)}
                      className="mt-0.5"
                    />
                    <span>
                      {t("instanceEditor.matchByEmail")}
                      <span className="block text-xs text-muted-foreground">
                        {t("instanceEditor.matchByEmailHint")}
                      </span>
                    </span>
                  </label>
                )}
              />
              <Field
                id={`${id}-mappings`}
                label={t("instanceEditor.claimsToRoles")}
                hint={t("instanceEditor.mappingHint")}
              >
                <Textarea
                  id={`${id}-mappings`}
                  rows={4}
                  className="font-mono text-xs"
                  placeholder={t("instanceEditor.mappingPlaceholder")}
                  {...form.register("mappings")}
                />
              </Field>
              <FieldError message={form.formState.errors.mappings?.message} />
              <p className="text-xs text-muted-foreground">
                {t("instanceEditor.mappingFinePrint")}
              </p>
            </fieldset>
          )}

          {isCustody && (
            <>
              <Field id={`${id}-custody`} label={t("instanceEditor.placesInto")}>
                <Controller
                  control={form.control}
                  name="custodyId"
                  render={({ field }) => (
                    <Select value={field.value} onValueChange={field.onChange}>
                      <SelectTrigger id={`${id}-custody`} className="w-full">
                        <SelectValue placeholder={t("instanceEditor.pickCustody")} />
                      </SelectTrigger>
                      <SelectContent>
                        {pickable.map((custody) => (
                          <SelectItem key={custody.id} value={custody.id}>
                            {custody.name}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  )}
                />
              </Field>
              <FieldError message={form.formState.errors.custodyId?.message} />
              <p className="text-xs text-muted-foreground">
                {t("instanceEditor.custodyFinePrint")}
              </p>
            </>
          )}

          {hasOrder && (
            <Field
              id={`${id}-order`}
              label={isIdentity ? t("instanceEditor.loginPageOrder") : t("instanceEditor.order")}
              hint={
                implementation.kind === "Classifier"
                  ? t("instanceEditor.firstSuggestionWins")
                  : implementation.kind === "Identifier"
                    ? t("instanceEditor.firstIdentifierWins")
                    : undefined
              }
            >
              <Input
                id={`${id}-order`}
                type="number"
                min={1}
                className="w-24"
                {...form.register("order")}
              />
            </Field>
          )}

          {declares.properties.length > 0 && (
            <fieldset className="grid gap-2">
              <legend className="mb-2 text-xs font-semibold text-muted-foreground">
                {t("instanceEditor.tiersSupplied")}
              </legend>
              {declares.properties.map(({ key, tier }) => (
                <div key={key} className="grid gap-1">
                  <Field
                    id={`${id}-tier-${key}`}
                    label={key}
                    hint={t("instanceEditor.declaredTier", { name: implementation.name, tier })}
                  >
                    <Input
                      id={`${id}-tier-${key}`}
                      type="number"
                      min={0}
                      max={maxPluginTier}
                      className="w-24"
                      {...form.register(`tiers.${key}`)}
                    />
                  </Field>
                  <FieldError message={form.formState.errors.tiers?.[key]?.message} />
                </div>
              ))}
              <p className="text-xs text-muted-foreground">{t("instanceEditor.tierFinePrint")}</p>
            </fieldset>
          )}

          {implementation.kind === "ExportProfile" && (declares.exportRecords ?? []).length > 0 && (
            <fieldset className="grid gap-2">
              <legend className="mb-2 text-xs font-semibold text-muted-foreground">
                {t("instanceEditor.offeredOn")}
              </legend>
              <Controller
                control={form.control}
                name="exportRecords"
                render={({ field }) => (
                  <div className="grid gap-1.5">
                    {(declares.exportRecords ?? []).map((record) => (
                      <label
                        key={record}
                        htmlFor={`${id}-records-${record}`}
                        className="flex items-center gap-2 text-sm"
                      >
                        <Checkbox
                          id={`${id}-records-${record}`}
                          checked={field.value.includes(record)}
                          onCheckedChange={(checked) =>
                            field.onChange(
                              checked === true
                                ? [...field.value, record]
                                : field.value.filter((value) => value !== record),
                            )
                          }
                        />
                        {t(`exportRecord.${record}`)}
                      </label>
                    ))}
                  </div>
                )}
              />
              <FieldError message={form.formState.errors.exportRecords?.message} />
              <p className="text-xs text-muted-foreground">
                {t("instanceEditor.offeredOnFinePrint")}
              </p>
            </fieldset>
          )}

          {declares.rawStates.length > 0 && (
            <fieldset className="grid gap-2">
              <legend className="mb-2 text-xs font-semibold text-muted-foreground">
                {t("instanceEditor.countsAsCopy")}
              </legend>
              <Controller
                control={form.control}
                name="copyStates"
                render={({ field }) => (
                  <div className="grid gap-1.5">
                    {declares.rawStates.map((state) => (
                      <label
                        key={state.raw}
                        htmlFor={`${id}-copy-${state.raw}`}
                        className="flex items-center gap-2 text-sm"
                      >
                        <Checkbox
                          id={`${id}-copy-${state.raw}`}
                          checked={field.value.includes(state.raw)}
                          onCheckedChange={(checked) =>
                            field.onChange(
                              checked === true
                                ? [...field.value, state.raw]
                                : field.value.filter((raw) => raw !== state.raw),
                            )
                          }
                        />
                        <span className="font-mono text-xs">{state.raw}</span>
                        <span className="text-xs text-muted-foreground">
                          {state.state ?? t("pluginDrawers.unmapped")}
                        </span>
                      </label>
                    ))}
                  </div>
                )}
              />
              <p className="text-xs text-muted-foreground">{t("instanceEditor.copyFinePrint")}</p>
            </fieldset>
          )}

          {declares.agent !== null && (
            <fieldset className="grid gap-3">
              <legend className="mb-2 text-xs font-semibold text-muted-foreground">
                {t("instanceEditor.agent")}
              </legend>
              <Field
                id={`${id}-agent`}
                label={t("instanceEditor.name")}
                hint={t("instanceEditor.agentHint")}
              >
                <Input id={`${id}-agent`} {...form.register("agentName")} />
              </Field>
              <FieldError message={form.formState.errors.agentName?.message} />
              <Field id={`${id}-entry`} label={t("instanceEditor.whatItFindsEnters")}>
                <Controller
                  control={form.control}
                  name="agentEntryPoint"
                  render={({ field }) => (
                    <Select value={field.value} onValueChange={field.onChange}>
                      <SelectTrigger id={`${id}-entry`} className="w-full">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {entryPoints.map((entryPoint) => (
                          <SelectItem key={entryPoint} value={entryPoint}>
                            {entryPointText(entryPoint)}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  )}
                />
              </Field>
            </fieldset>
          )}

          {(schedulableKinds as readonly string[]).includes(implementation.kind) && (
            <p className="text-xs text-muted-foreground">{t("instanceEditor.scheduleFinePrint")}</p>
          )}
        </>
      )}
    />
  );
}
