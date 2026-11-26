import { blankProfile, deploymentFiles, type Profile, seedFor, validate } from "./core";

const data = (window as any).VERA_DATA;
let profile: Profile = structuredClone(blankProfile);
let active = "Bare metal";
const app = document.querySelector<HTMLElement>("#app")!;
const esc = (s: string) =>
  s.replace(
    /[&<>"']/g,
    (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]!,
  );
function field(label: string, key: string, value: string, type = "text") {
  return `<label>${label}<input data-key="${key}" type="${type}" value="${esc(value)}"></label>`;
}
function download(name: string, text: string) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([text], { type: "application/json" }));
  a.download = name;
  a.click();
  URL.revokeObjectURL(a.href);
}

function render() {
  const seed = seedFor(profile, data.installation);
  const errors = validate(seed, data.schema);
  const generated = deploymentFiles(profile, seed);
  app.innerHTML = `<section><h2>Library profile</h2><div class="row">${field("Library name", "library", profile.library)}${field("Public URL", "publicUrl", profile.publicUrl)}${field("First administrator email", "adminEmail", profile.adminEmail, "email")}</div><h3>Aleph OAI catalogs</h3>${profile.aleph.map((a, i) => `<div class="row">${field("OAI URL", `aleph.${i}.url`, a.url)}${field("Base", `aleph.${i}.base`, a.base)}${field("Set", `aleph.${i}.set`, a.set)}</div>`).join("")}<button id="add-aleph">Add Aleph base</button><h3>Kramerius</h3>${profile.kramerius.map((a, i) => `<div class="row">${field("API URL", `kramerius.${i}.apiUrl`, a.apiUrl)}${field("Client URL", `kramerius.${i}.clientUrl`, a.clientUrl)}</div>`).join("")}<button id="add-kramerius">Add Kramerius</button><h3>SMTP</h3><div class="row">${field("Host", "smtp.host", profile.smtp.host)}${field("Port", "smtp.port", profile.smtp.port)}${field("Sender", "smtp.from", profile.smtp.from)}<label>TLS<select data-key="smtp.tls"><option>starttls</option><option>ssl</option><option>none</option></select></label></div><h3>OpenID Connect</h3><div class="row">${field("Issuer", "oidc.issuer", profile.oidc.issuer)}${field("Client ID", "oidc.client", profile.oidc.client)}${field("Groups claim", "oidc.groupsClaim", profile.oidc.groupsClaim)}${field("Default role", "oidc.defaultRole", profile.oidc.defaultRole)}</div>${profile.oidc.mappings.map((m, i) => `<div class="row">${field("Group name", `oidc.mappings.${i}.group`, m.group)}${field("VERA role", `oidc.mappings.${i}.role`, m.role)}</div>`).join("")}<button id="add-map">Add group mapping</button><p><label><span><input type="checkbox" data-key="signup" ${profile.signup ? "checked" : ""}> Local account sign-up</span></label><label><span><input type="checkbox" data-key="observability" ${profile.observability ? "checked" : ""}> Observability</span></label></p><button id="save-profile">Save profile JSON</button><label>Load profile or installation seed<input id="load-profile" type="file" accept="application/json"></label></section><section><div class="tabs">${["Bare metal", "Docker Compose", "Helm"].map((n) => `<button data-tab="${n}">${n}</button>`).join("")}</div><div id="steps"></div></section><section><h2>Seed validation</h2>${
    errors.length
      ? `<ul class="error">${errors
          .map(esc)
          .map((x) => `<li>${x}</li>`)
          .join("")}</ul>`
      : `<p>Seed matches the embedded schema.</p>`
  }<button id="download-seed" ${errors.length ? "disabled" : ""}>Download my-library.json</button><h2>Generated files</h2>${Object.entries(
    generated,
  )
    .filter(([n]) =>
      active === "Bare metal"
        ? n === "vera.env"
        : active === "Docker Compose"
          ? n === ".env"
          : n.startsWith("values") || n.startsWith("kubectl"),
    )
    .map(
      ([n, c]) =>
        `<article><h3>${n}</h3><button data-download="${n}">Download</button><pre>${esc(c)}</pre></article>`,
    )
    .join(
      "",
    )}<h2>Secrets to fill</h2><ul>${["VERA_DB_PASSWORD", "VERA_FIRST_ADMIN_PASSWORD", "VERA_WATCHLIST_LINK_KEY"].map((x) => `<li>${x} — ${active === "Bare metal" ? "vera.env" : active === "Docker Compose" ? ".env" : "Kubernetes Secret"}: leave blank here, then fill with <code>openssl rand -base64 32</code>. Use a password of at least 12 characters.</li>`).join("")}</ul></section>`;
  app.querySelectorAll<HTMLInputElement | HTMLSelectElement>("[data-key]").forEach((el) => {
    if (el.dataset.key === "smtp.tls") el.value = profile.smtp.tls;
    el.addEventListener("change", () => {
      const k = el.dataset.key!;
      const val = el instanceof HTMLInputElement && el.type === "checkbox" ? el.checked : el.value;
      const path = k.split(".");
      let o: any = profile;
      for (const part of path.slice(0, -1)) o = o[part];
      o[path.at(-1)!] = val;
      render();
    });
  });
  app.querySelectorAll<HTMLButtonElement>("[data-tab]").forEach((b) => {
    b.onclick = () => {
      active = b.dataset.tab!;
      render();
    };
  });
  app.querySelectorAll<HTMLButtonElement>("[data-download]").forEach((b) => {
    b.onclick = () =>
      download(b.dataset.download!, generated[b.dataset.download! as keyof typeof generated]);
  });
  app.querySelector<HTMLButtonElement>("#download-seed")!.onclick = () =>
    download("my-library.json", JSON.stringify(seed, null, 2));
  app.querySelector<HTMLButtonElement>("#add-aleph")!.onclick = () => {
    profile.aleph.push({ url: "", base: "", set: "" });
    render();
  };
  app.querySelector<HTMLButtonElement>("#add-kramerius")!.onclick = () => {
    profile.kramerius.push({ apiUrl: "", clientUrl: "" });
    render();
  };
  app.querySelector<HTMLButtonElement>("#add-map")!.onclick = () => {
    profile.oidc.mappings.push({ group: "", role: "reader" });
    render();
  };
  app.querySelector<HTMLButtonElement>("#save-profile")!.onclick = () =>
    download("vera-profile.json", JSON.stringify(profile, null, 2));
  app.querySelector<HTMLInputElement>("#load-profile")!.onchange = async (e) => {
    const f = (e.target as HTMLInputElement).files?.[0];
    if (f) {
      const x = JSON.parse(await f.text());
      if (x.aleph) profile = { ...blankProfile, ...x };
      else alert("Seed loaded as a starting point. Edit its profile fields to regenerate it.");
      render();
    }
  };
  const steps: Record<string, string[]> = {
    "Bare metal": [
      "1. Install Java 25, PostgreSQL and nginx; create the vera system user.",
      "2. Download vera.env, systemd units, nginx.conf and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.",
      "3. Place files in /etc/vera and /opt/vera; enable vera-migrate.service, vera-api.service and vera-worker.service.",
      "4. Check service logs and the API health endpoint as in INSTALLATION.md chapter 5.",
      "5. Open the public URL and sign in as the first administrator.",
      "6. Set plugin secrets on Plugins, resume catalog mirrors after the first fetch, and set the observability ingestion key.",
    ],
    "Docker Compose": [
      "1. Install Docker Compose v2 and place compose.yaml on the host.",
      "2. Download .env and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.",
      "3. Mount ./my-library.json:/app/seeds/my-library.json:ro and set VERA_INSTALLATION_SEED=/app/seeds/my-library.json.",
      "4. Run docker compose up -d --wait.",
      "5. Check api logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.",
      "6. Set plugin secrets on Plugins, resume catalog mirrors, and configure the observability ingestion key.",
    ],
    Helm: [
      "1. Install Kubernetes, Helm and the CloudNativePG operator.",
      "2. Download values.yaml and my-library.json; create the Kubernetes secret with the generated command.",
      "3. Use --set-file vera.installationSeedFile=my-library.json to mount a custom seed.",
      "4. Run helm upgrade --install vera deploy/helm/vera -f values.yaml --namespace vera --create-namespace --wait.",
      "5. Check API logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.",
      "6. Set plugin secrets on Plugins, resume catalog mirrors, and configure the observability ingestion key.",
    ],
  };
  document.querySelector("#steps")!.innerHTML = steps[active]
    .map((s) => `<div class="step">${s}</div>`)
    .join("");
}
render();
