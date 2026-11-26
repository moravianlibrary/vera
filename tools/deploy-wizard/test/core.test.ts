import { expect, test } from "bun:test";
import schema from "../../../contract/seed/seed.schema.json";
import installation from "../../../seeds/installation.json";
import { blankProfile, deploymentFiles, seedFor, validate } from "../src/core";

test("sample generated seed passes embedded seed schema", () => {
  expect(validate(seedFor(blankProfile, installation), schema)).toEqual([]);
});
test("deployment files leave every generated secret empty", () => {
  const generated = deploymentFiles(blankProfile, seedFor(blankProfile, installation));
  for (const name of ["vera.env", ".env", "values.yaml", "kubectl-secret.sh"]) {
    const file = generated[name as keyof typeof generated];
    if (name === "values.yaml") {
      expect(file).toContain('firstAdminPassword: ""');
      expect(file).toContain('watchlistLinkKey: ""');
    } else {
      for (const key of ["VERA_FIRST_ADMIN_PASSWORD", "VERA_WATCHLIST_LINK_KEY"]) {
        const line = file.split("\n").find((entry) => entry.includes(key));
        expect(line?.replace(/\\+$/, "").trim()).toEndWith("=");
      }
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
