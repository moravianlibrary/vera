export type Profile = {
  library: string;
  publicUrl: string;
  adminEmail: string;
  aleph: { url: string; base: string; set: string }[];
  kramerius: { apiUrl: string; clientUrl: string }[];
  smtp: { host: string; port: string; from: string; tls: string };
  oidc: {
    issuer: string;
    client: string;
    groupsClaim: string;
    defaultRole: string;
    mappings: { group: string; role: string }[];
  };
  signup: boolean;
  observability: boolean;
};
const uid = () => crypto.randomUUID();
export function seedFor(profile: Profile, installation: any) {
  const seed = structuredClone(installation);
  seed.name = profile.library || "my-library";
  seed.extends = "installation";
  const plugins = new Map(seed.shippedPlugins.map((p: any) => [p.package, p]));
  const add = (name: string, instance: any) => (plugins.get(name) as any).instances.push(instance);
  for (const [i, a] of profile.aleph.entries())
    add("aleph-oai-catalog-adapter", {
      id: uid(),
      names: { en: `Aleph ${a.base}`, cs: `Aleph ${a.base}` },
      configuration: { oai_url: a.url, base: a.base, set: a.set },
      settings: null,
      triggers: ["OnProposal", "OnIngest", "OnSchedule", "OnDemand"],
      isEnabled: true,
      schedules: [
        {
          id: uid(),
          names: { en: `${a.base} catalog mirror`, cs: `${a.base} — zrcadlo katalogu` },
          cadence: { every: "hours", interval: 1 },
          overlap: "skip",
          pauseReason: "Shipped off until the first full catalog fetch is complete.",
        },
      ],
    });
  for (const k of profile.kramerius)
    add("kramerius-registry", {
      id: uid(),
      names: { en: "Kramerius", cs: "Kramerius" },
      configuration: { api_url: k.apiUrl, client_url: k.clientUrl },
      settings: null,
      triggers: ["OnProposal", "OnIngest", "OnSchedule"],
      isEnabled: true,
    });
  if (profile.oidc.issuer)
    add("oidc-identity", {
      id: uid(),
      names: { en: "OpenID Connect", cs: "OpenID Connect" },
      configuration: {
        issuer: profile.oidc.issuer,
        client: profile.oidc.client,
        client_secret: "",
        groups_claim: profile.oidc.groupsClaim,
      },
      settings: {
        kind: "Identity",
        label: "Log in with your library",
        order: 2,
        userIdClaim: "sub",
        defaultRoleId: profile.oidc.defaultRole || "reader",
        matchByEmail: true,
        mappings: profile.oidc.mappings
          .filter((x) => x.group)
          .map((x) => ({ claim: x.group, roleId: x.role })),
      },
      triggers: ["OnLogin"],
      isEnabled: true,
    });
  const mail = plugins.get("smtp-mailer") as any;
  const smtp = mail.instances[0];
  Object.assign(smtp.configuration, {
    host: profile.smtp.host,
    port: profile.smtp.port,
    from: profile.smtp.from,
    tls: profile.smtp.tls,
    password: "",
  });
  smtp.isEnabled = !!profile.smtp.host;
  const local = plugins.get("local-accounts") as any;
  if (local?.instances[0]) local.instances[0].configuration.signup = profile.signup ? "on" : "off";
  return seed;
}
export function validate(value: any, schema: any, path = "$", out: string[] = []): string[] {
  const matches = (v: any, s: any) => validate(v, s, path, []).length === 0;
  if (schema.anyOf && !schema.anyOf.some((s: any) => matches(value, s)))
    out.push(`${path} does not match any allowed shape`);
  if (schema.oneOf && schema.oneOf.filter((s: any) => matches(value, s)).length !== 1)
    out.push(`${path} does not match exactly one allowed shape`);
  if (schema.const !== undefined && value !== schema.const)
    out.push(`${path} must be ${schema.const}`);
  if (schema.enum && !schema.enum.includes(value)) out.push(`${path} has an unsupported value`);
  const types = Array.isArray(schema.type) ? schema.type : [schema.type];
  const isObject = !!value && typeof value === "object" && !Array.isArray(value);
  if (types.includes("object") && isObject) {
    for (const key of schema.required || [])
      if (!(key in value)) out.push(`${path}.${key} is required`);
    for (const [k, s] of Object.entries(schema.properties || {}))
      if (k in value) validate(value[k], s, `${path}.${k}`, out);
    if (schema.additionalProperties === false)
      for (const k of Object.keys(value))
        if (!(k in (schema.properties || {}))) out.push(`${path}.${k} is not allowed`);
  }
  if (types.includes("array") && Array.isArray(value)) {
    if (schema.minItems && value.length < schema.minItems) out.push(`${path} needs more items`);
    value.forEach((v, i) => {
      validate(v, schema.items, `${path}[${i}]`, out);
    });
  }
  if (types.includes("string") && typeof value === "string") {
    if (schema.minLength && value.length < schema.minLength) out.push(`${path} is too short`);
    if (schema.pattern && !new RegExp(schema.pattern).test(value))
      out.push(`${path} has an invalid format`);
    if (schema.format === "email" && !/^\S+@\S+\.\S+$/.test(value))
      out.push(`${path} must be an email address`);
  }
  if (types.includes("number") && typeof value !== "number") out.push(`${path} must be a number`);
  if (types.includes("boolean") && typeof value !== "boolean")
    out.push(`${path} must be a boolean`);
  if (types.includes("object") && !isObject && !types.includes("null"))
    out.push(`${path} must be an object`);
  if (types.includes("array") && !Array.isArray(value)) out.push(`${path} must be an array`);
  return out;
}
export const blankProfile: Profile = {
  library: "My Library",
  publicUrl: "https://vera.example.org",
  adminEmail: "admin@example.org",
  aleph: [],
  kramerius: [],
  smtp: { host: "", port: "587", from: "", tls: "starttls" },
  oidc: { issuer: "", client: "", groupsClaim: "groups", defaultRole: "reader", mappings: [] },
  signup: false,
  observability: false,
};
export function deploymentFiles(profile: Profile, seed: any) {
  return {
    "my-library.json": JSON.stringify(seed, null, 2),
    "vera.env": `VERA_DB_URL=jdbc:postgresql://127.0.0.1:5432/vera\nVERA_DB_USER=vera\nVERA_DB_PASSWORD=\nVERA_PUBLIC_URL=${profile.publicUrl}\nVERA_INSTALLATION_SEED=/opt/vera/seeds/my-library.json\nVERA_FIRST_ADMIN_EMAIL=${profile.adminEmail}\nVERA_FIRST_ADMIN_PASSWORD=\nVERA_WATCHLIST_LINK_KEY=\n`,
    ".env": `VERA_TAG=1.0.0\nVERA_PUBLIC_URL=${profile.publicUrl}\nVERA_INSTALLATION_SEED=/app/seeds/my-library.json\nVERA_FIRST_ADMIN_EMAIL=${profile.adminEmail}\nVERA_FIRST_ADMIN_PASSWORD=\nVERA_DB_PASSWORD=\nVERA_WATCHLIST_LINK_KEY=\n`,
    "values.yaml": `vera:\n  publicUrl: ${profile.publicUrl}\n  installationSeed: /app/installation.json\n  installationSeedFile: ""\n  existingSecret: vera-config\n  secret:\n    firstAdminEmail: ""\n    firstAdminPassword: ""\n    watchlistLinkKey: ""\n`,
    "kubectl-secret.sh": `kubectl create secret generic vera-config -n vera \\\n  --from-literal=VERA_FIRST_ADMIN_EMAIL=${profile.adminEmail} \\\n  --from-literal=VERA_FIRST_ADMIN_PASSWORD= \\\n  --from-literal=VERA_WATCHLIST_LINK_KEY=`,
  };
}
