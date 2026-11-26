import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import schema from "../../../contract/seed/seed.schema.json";
import installation from "../../../seeds/installation.json";

const descriptorPaths = [
  ...new Bun.Glob("backend/plugins/*/src/main/resources/META-INF/vera-plugin.json").scanSync(),
];
const descriptors = descriptorPaths
  .map((p) => JSON.parse(readFileSync(p, "utf8")))
  .map(({ implementation, version, configFields }) => ({ implementation, version, configFields }));
const data = JSON.stringify({ installation, schema, descriptors }).replace(/</g, "\\u003c");
const result = await Bun.build({
  entrypoints: ["tools/deploy-wizard/src/app.ts"],
  target: "browser",
  minify: true,
});
if (!result.success) throw new Error("Wizard bundle failed");
const js = await result.outputs[0].text();
const html = readFileSync("tools/deploy-wizard/src/template.html", "utf8")
  .replace("__DATA__", data)
  .replace("__SCRIPT__", js);
mkdirSync("dist", { recursive: true });
writeFileSync("dist/deploy-wizard.html", html);
