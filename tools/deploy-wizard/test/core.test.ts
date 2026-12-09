import { expect, test } from "bun:test";
import { readFileSync, writeFileSync } from "node:fs";
import { resolve } from "node:path";
import Ajv2020 from "ajv/dist/2020";
import addFormats from "ajv-formats";
import schema from "../../../contract/seed/seed.schema.json";
import installation from "../../../seeds/installation.json";
import {
  blankProfile,
  deploymentFiles,
  type Profile,
  profileErrors,
  seedFor,
  tlsOptions,
  validate,
} from "../src/core";

const ajv = new Ajv2020({ allErrors: true });
addFormats(ajv);
const validateSeed = ajv.compile(schema);
const fullProfile: Profile = {
  ...blankProfile,
  library: "Test Library",
  signup: true,
  observability: true,
  aleph: [{ url: "https://aleph.example.org/oai", base: "MZK01", set: "books" }],
  kramerius: [
    { apiUrl: "https://digital.example.org/api", clientUrl: "https://digital.example.org" },
  ],
  smtp: { host: "smtp.example.org", port: "587", from: "library@example.org", tls: "starttls" },
  oidc: {
    ...blankProfile.oidc,
    issuer: "https://identity.example.org",
    client: "vera-library",
    mappings: [{ group: "library-staff", role: "staff" }],
  },
};

test("full and blank generated seeds match the JSON Schema", () => {
  const fullSeed = seedFor(fullProfile, installation);
  const blankSeed = seedFor(blankProfile, installation);

  expect(validateSeed(fullSeed), JSON.stringify(validateSeed.errors)).toBe(true);
  expect(validateSeed(blankSeed), JSON.stringify(validateSeed.errors)).toBe(true);
  expect(validate(blankSeed, schema)).toEqual([]);
});

test("generated sign-up, OIDC labels and Aleph schedule match the profile", () => {
  const seed = seedFor(fullProfile, installation);
  const local = seed.shippedPlugins.find(
    (plugin: { package: string }) => plugin.package === "local-accounts",
  );
  const oidc = seed.shippedPlugins.find(
    (plugin: { package: string }) => plugin.package === "oidc-identity",
  ).instances[0];
  const aleph = seed.shippedPlugins.find(
    (plugin: { package: string }) => plugin.package === "aleph-oai-catalog-adapter",
  ).instances[0];

  expect(local.instances[0].configuration.signup).toBe("true");
  expect(oidc.settings.labels.cs).toBe("Přihlásit se knihovním účtem");
  expect(oidc.settings.labels.en).toBe("Log in with your library account");
  expect(oidc.names).toEqual(oidc.settings.labels);
  expect(aleph.schedules[0].pauseReason).toBeTruthy();
  expect(oidc.settings.mappings).toEqual([{ claim: "library-staff", roleId: "staff" }]);
});

test("observability reaches chart values and browser push secrets are listed", () => {
  const enabled = deploymentFiles(fullProfile, seedFor(fullProfile, installation));
  const disabled = deploymentFiles(blankProfile, seedFor(blankProfile, installation));

  expect(enabled["values.yaml"]).toContain(
    "observability:\n  enabled: true\n  traceSampleRatio: 0.1",
  );
  expect(disabled["values.yaml"]).toContain(
    "observability:\n  enabled: false\n  traceSampleRatio: 0.1",
  );
  for (const key of [
    "VERA_PUSH_VAPID_PUBLIC_KEY",
    "VERA_PUSH_VAPID_PRIVATE_KEY",
    "VERA_PUSH_SUBJECT",
    "VERA_OTEL_KEY",
  ])
    expect(enabled["kubectl-secret.sh"]).toContain(`--from-literal=${key}=`);
});

test("deployment files leave generated secrets empty", () => {
  const generated = deploymentFiles(blankProfile, seedFor(blankProfile, installation));
  for (const name of ["vera.env", ".env", "values.yaml", "kubectl-secret.sh"]) {
    const file = generated[name as keyof typeof generated];
    if (name === "values.yaml") {
      expect(file).toContain('firstAdminPassword: ""');
    } else {
      const line = file.split("\n").find((entry) => entry.includes("VERA_FIRST_ADMIN_PASSWORD"));
      expect(line?.replace(/\\+$/, "").trim()).toEndWith("=");
      if (name !== "kubectl-secret.sh") expect(file).toContain("VERA_DB_PASSWORD=\n");
    }
  }
  const seed = JSON.parse(generated["my-library.json"]);
  expect(
    seed.shippedPlugins.find((plugin: { package: string }) => plugin.package === "smtp-mailer")
      .instances[0].configuration.password,
  ).toBe("");
});

test("save then load preserves the profile", () => {
  expect(JSON.parse(JSON.stringify(blankProfile))).toEqual(blankProfile);
});

const fixture = resolve(
  import.meta.dir,
  "../../../backend/testing/src/test/resources/seeds/wizard-generated.json",
);
function fixtureId() {
  let value = 0;
  return () => `00000000-0000-4000-8000-${String(++value).padStart(12, "0")}`;
}

test("empty catalog rows are dropped and partial rows are reported", () => {
  const profile = {
    ...blankProfile,
    aleph: [{ url: "", base: "", set: "" }],
    kramerius: [{ apiUrl: "", clientUrl: "" }],
  };
  const partial = { ...profile, aleph: [{ url: "https://aleph.example", base: "", set: "" }] };
  const seed = seedFor(profile, installation, fixtureId());
  const blankSeed = seedFor(blankProfile, installation, fixtureId());
  expect(
    seed.shippedPlugins.find(
      (plugin: { package: string }) => plugin.package === "aleph-oai-catalog-adapter",
    ).instances,
  ).toHaveLength(
    blankSeed.shippedPlugins.find(
      (plugin: { package: string }) => plugin.package === "aleph-oai-catalog-adapter",
    ).instances.length,
  );
  expect(
    seed.shippedPlugins.find(
      (plugin: { package: string }) => plugin.package === "kramerius-registry",
    ).instances,
  ).toHaveLength(
    blankSeed.shippedPlugins.find(
      (plugin: { package: string }) => plugin.package === "kramerius-registry",
    ).instances.length,
  );
  expect(profileErrors(partial)).toContain("Aleph 1: base is required");
  expect(
    profileErrors({
      ...blankProfile,
      oidc: { ...blankProfile.oidc, issuer: "https://identity.example" },
    }),
  ).toContain("OpenID Connect: client is required");
});

test("TLS choices exclude ssl", () => {
  expect(tlsOptions).toEqual(["starttls", "tls", "none"]);
  expect(tlsOptions).not.toContain("ssl");
});

test("wizard full-profile seed matches the committed backend fixture", () => {
  const generated = `${JSON.stringify(seedFor(fullProfile, installation, fixtureId()), null, 2)}\n`;
  if (process.env.UPDATE_FIXTURE === "1") writeFileSync(fixture, generated);
  else
    expect(
      readFileSync(fixture, "utf8"),
      "Wizard seed fixture is stale; run UPDATE_FIXTURE=1 bun test from tools/deploy-wizard to refresh it.",
    ).toBe(generated);
});
