import {
  blankProfile,
  deploymentFiles,
  type Profile,
  profileErrors,
  seedFor,
  tlsOptions,
  validate,
} from "./core";

const data = (window as any).VERA_DATA;
const messages = {
  en: {
    "Library profile": "Library profile",
    "Library name": "Library name",
    "Public URL": "Public URL",
    "First administrator email": "First administrator email",
    "Aleph OAI catalogs": "Aleph OAI catalogs",
    "OAI URL": "OAI URL",
    Base: "Base",
    Set: "Set",
    Remove: "Remove",
    "Add Aleph base": "Add Aleph base",
    Kramerius: "Kramerius",
    "API URL": "API URL",
    "Client URL": "Client URL",
    "Add Kramerius": "Add Kramerius",
    SMTP: "SMTP",
    Host: "Host",
    Port: "Port",
    Sender: "Sender",
    TLS: "TLS",
    "OpenID Connect": "OpenID Connect",
    Issuer: "Issuer",
    "Client ID": "Client ID",
    "Groups claim": "Groups claim",
    "Default role": "Default role",
    "No role": "No role",
    "Czech login button": "Czech login button",
    "English login button": "English login button",
    "Group name": "Group name",
    "VERA role": "VERA role",
    "Add group mapping": "Add group mapping",
    "Local account sign-up": "Local account sign-up",
    Observability: "Observability",
    "Save profile JSON": "Save profile JSON",
    "Load profile or installation seed": "Load profile or installation seed",
    "Bare metal": "Bare metal",
    "Docker Compose": "Docker Compose",
    Helm: "Helm",
    "Seed validation": "Seed validation",
    "Seed matches the embedded schema.": "Seed matches the embedded schema.",
    "Download my-library.json": "Download my-library.json",
    "Generated files": "Generated files",
    Download: "Download",
    "Secrets to fill": "Secrets to fill",
    "Kubernetes Secret": "Kubernetes Secret",
    "leave blank here, then fill with": "leave blank here, then fill with",
    "Use a password of at least 12 characters.": "Use a password of at least 12 characters.",
    "1. Install Java 25, PostgreSQL and nginx; create the vera system user.":
      "1. Install Java 25, PostgreSQL and nginx; create the vera system user.",
    "2. Download vera.env, systemd units, nginx.conf and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.":
      "2. Download vera.env, systemd units, nginx.conf and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.",
    "3. Place files in /etc/vera and /opt/vera; enable vera-migrate.service, vera-api.service and vera-worker.service.":
      "3. Place files in /etc/vera and /opt/vera; enable vera-migrate.service, vera-api.service and vera-worker.service.",
    "4. Check service logs and the API health endpoint as in INSTALLATION.md chapter 5.":
      "4. Check service logs and the API health endpoint as in INSTALLATION.md chapter 5.",
    "5. Open the public URL and sign in as the first administrator.":
      "5. Open the public URL and sign in as the first administrator.",
    "6. Set plugin secrets on Plugins, resume catalog mirrors after the first fetch, and set the observability ingestion key.":
      "6. Set plugin secrets on Plugins, resume catalog mirrors after the first fetch, and set the observability ingestion key.",
    "1. Install Docker Compose v2 and place compose.yaml on the host.":
      "1. Install Docker Compose v2 and place compose.yaml on the host.",
    "2. Download .env and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.":
      "2. Download .env and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.",
    "3. Mount ./my-library.json:/app/seeds/my-library.json:ro and set VERA_INSTALLATION_SEED=/app/seeds/my-library.json.":
      "3. Mount ./my-library.json:/app/seeds/my-library.json:ro and set VERA_INSTALLATION_SEED=/app/seeds/my-library.json.",
    "4. Run docker compose up -d --wait.": "4. Run docker compose up -d --wait.",
    "5. Check api logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.":
      "5. Check api logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.",
    "6. Set plugin secrets on Plugins, resume catalog mirrors, and configure the observability ingestion key.":
      "6. Set plugin secrets on Plugins, resume catalog mirrors, and configure the observability ingestion key.",
    "1. Install Kubernetes, Helm and the CloudNativePG operator.":
      "1. Install Kubernetes, Helm and the CloudNativePG operator.",
    "2. Download values.yaml and my-library.json; create the Kubernetes secret with the generated command.":
      "2. Download values.yaml and my-library.json; create the Kubernetes secret with the generated command.",
    "3. Use --set-file vera.installationSeedFile=my-library.json to mount a custom seed.":
      "3. Use --set-file vera.installationSeedFile=my-library.json to mount a custom seed.",
    "4. Run helm upgrade --install vera deploy/helm/vera -f values.yaml --namespace vera --create-namespace --wait.":
      "4. Run helm upgrade --install vera deploy/helm/vera -f values.yaml --namespace vera --create-namespace --wait.",
    "5. Check API logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.":
      "5. Check API logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.",
    "Build a seed and deployment files for your library. Secrets are never collected.":
      "Build a seed and deployment files for your library. Secrets are never collected.",
    "OpenID Connect: client is required": "OpenID Connect: client is required",
    "OpenID Connect: issuer is required": "OpenID Connect: issuer is required",
    "is required": "is required",
    English: "English",
    Čeština: "Čeština",
    "Seed or profile loaded.": "Seed or profile loaded.",
    "Could not load profile JSON.": "Could not load profile JSON.",
    url: "URL",
    base: "base",
    set: "set",
    apiUrl: "API URL",
    clientUrl: "client URL",
  },
  cs: {
    "Library profile": "Profil knihovny",
    "Library name": "Název knihovny",
    "Public URL": "Veřejná URL",
    "First administrator email": "E-mail prvního správce",
    "Aleph OAI catalogs": "Katalogy Aleph OAI",
    "OAI URL": "OAI URL",
    Base: "Báze",
    Set: "Sada",
    Remove: "Odebrat",
    "Add Aleph base": "Přidat bázi Aleph",
    Kramerius: "Kramerius",
    "API URL": "URL API",
    "Client URL": "URL klienta",
    "Add Kramerius": "Přidat Kramerius",
    SMTP: "SMTP",
    Host: "Server",
    Port: "Port",
    Sender: "Odesílatel",
    TLS: "TLS",
    "OpenID Connect": "OpenID Connect",
    Issuer: "Vydavatel",
    "Client ID": "ID klienta",
    "Groups claim": "Claim skupin",
    "Default role": "Výchozí role",
    "No role": "Bez role",
    "Czech login button": "Český text přihlašovacího tlačítka",
    "English login button": "Anglický text přihlašovacího tlačítka",
    "Group name": "Název skupiny",
    "VERA role": "Role ve VEŘE",
    "Add group mapping": "Přidat mapování skupiny",
    "Local account sign-up": "Registrace místního účtu",
    Observability: "Observabilita",
    "Save profile JSON": "Uložit profil JSON",
    "Load profile or installation seed": "Načíst profil nebo instalační seed",
    "Bare metal": "Vlastní server",
    "Docker Compose": "Docker Compose",
    Helm: "Helm",
    "Seed validation": "Kontrola seedu",
    "Seed matches the embedded schema.": "Seed odpovídá vloženému schématu.",
    "Download my-library.json": "Stáhnout my-library.json",
    "Generated files": "Vygenerované soubory",
    Download: "Stáhnout",
    "Secrets to fill": "Tajemství k doplnění",
    "Kubernetes Secret": "Kubernetes Secret",
    "leave blank here, then fill with": "ponechte prázdné a doplňte příkazem",
    "Use a password of at least 12 characters.": "Použijte heslo dlouhé alespoň 12 znaků.",
    "1. Install Java 25, PostgreSQL and nginx; create the vera system user.":
      "1. Nainstalujte Java 25, PostgreSQL a nginx; vytvořte systémového uživatele vera.",
    "2. Download vera.env, systemd units, nginx.conf and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.":
      "2. Stáhněte vera.env, jednotky systemd, nginx.conf a my-library.json. Tajemství vytvořte příkazem openssl rand -base64 32; použijte heslo o 12 znacích.",
    "3. Place files in /etc/vera and /opt/vera; enable vera-migrate.service, vera-api.service and vera-worker.service.":
      "3. Umístěte soubory do /etc/vera a /opt/vera; povolte vera-migrate.service, vera-api.service a vera-worker.service.",
    "4. Check service logs and the API health endpoint as in INSTALLATION.md chapter 5.":
      "4. Zkontrolujte protokoly služeb a stav API podle kapitoly 5 v INSTALLATION.md.",
    "5. Open the public URL and sign in as the first administrator.":
      "5. Otevřete veřejnou URL a přihlaste se jako první správce.",
    "6. Set plugin secrets on Plugins, resume catalog mirrors after the first fetch, and set the observability ingestion key.":
      "6. Doplňte tajemství zásuvných modulů v části Zásuvné moduly, po prvním načtení obnovte zrcadlení katalogů a nastavte klíč observability.",
    "1. Install Docker Compose v2 and place compose.yaml on the host.":
      "1. Nainstalujte Docker Compose v2 a umístěte compose.yaml na hostitele.",
    "2. Download .env and my-library.json. Fill secrets with openssl rand -base64 32; use a 12-character password.":
      "2. Stáhněte .env a my-library.json. Tajemství vytvořte příkazem openssl rand -base64 32; použijte heslo o 12 znacích.",
    "3. Mount ./my-library.json:/app/seeds/my-library.json:ro and set VERA_INSTALLATION_SEED=/app/seeds/my-library.json.":
      "3. Připojte ./my-library.json:/app/seeds/my-library.json:ro a nastavte VERA_INSTALLATION_SEED=/app/seeds/my-library.json.",
    "4. Run docker compose up -d --wait.": "4. Spusťte docker compose up -d --wait.",
    "5. Check api logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.":
      "5. Zkontrolujte protokol API a jeho stav podle kapitoly 5 v INSTALLATION.md; přihlaste se na veřejné URL.",
    "6. Set plugin secrets on Plugins, resume catalog mirrors, and configure the observability ingestion key.":
      "6. Set plugin secrets on Plugins, resume catalog mirrors, and configure the observability ingestion key.",
    "1. Install Kubernetes, Helm and the CloudNativePG operator.":
      "1. Nainstalujte Kubernetes, Helm a operátor CloudNativePG.",
    "2. Download values.yaml and my-library.json; create the Kubernetes secret with the generated command.":
      "2. Stáhněte values.yaml a my-library.json; pomocí vygenerovaného příkazu vytvořte Kubernetes Secret.",
    "3. Use --set-file vera.installationSeedFile=my-library.json to mount a custom seed.":
      "3. Pro připojení vlastního seedu použijte --set-file vera.installationSeedFile=my-library.json.",
    "4. Run helm upgrade --install vera deploy/helm/vera -f values.yaml --namespace vera --create-namespace --wait.":
      "4. Spusťte helm upgrade --install vera deploy/helm/vera -f values.yaml --namespace vera --create-namespace --wait.",
    "5. Check API logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.":
      "5. Zkontrolujte protokol API a jeho stav podle kapitoly 5 v INSTALLATION.md; přihlaste se na veřejnou URL.",
    "Build a seed and deployment files for your library. Secrets are never collected.":
      "Vytvořte seed a instalační soubory pro svou knihovnu. Tajemství se nikdy neshromažďují.",
    "OpenID Connect: client is required": "OpenID Connect: je nutné vyplnit klienta",
    "OpenID Connect: issuer is required": "OpenID Connect: je nutné vyplnit vydavatele",
    "is required": "je povinné",
    English: "English",
    Čeština: "Čeština",
    "Seed or profile loaded.": "Seed nebo profil byl načten.",
    "Could not load profile JSON.": "Profil JSON se nepodařilo načíst.",
    url: "URL",
    base: "báze",
    set: "sada",
    apiUrl: "URL API",
    clientUrl: "URL klienta",
  },
} as const;
type Language = keyof typeof messages;
let language: Language = navigator.language.toLowerCase().startsWith("cs") ? "cs" : "en";
try {
  const saved = localStorage.getItem("vera-deploy-wizard-language");
  if (saved === "cs" || saved === "en") language = saved;
} catch {}
const tr = (key: keyof typeof messages.en) => messages[language][key];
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
function select(label: string, key: string, value: string, options: string[]) {
  return `<label>${label}<select data-key="${key}">${options.map((x) => `<option value="${esc(x)}" ${x === value ? "selected" : ""}>${x === "" && key === "oidc.defaultRole" ? tr("No role") : esc(x)}</option>`).join("")}</select></label>`;
}
function download(name: string, text: string) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([text]));
  a.download = name;
  a.click();
  URL.revokeObjectURL(a.href);
}
const roleIds = (data.installation.collections.roles as { id: string }[]).map((r) => r.id);
function render() {
  const seed = seedFor(profile, data.installation);
  const errors = [
    ...profileErrors(profile).map((x) => {
      const message = x.startsWith("OpenID Connect:") ? tr(x as keyof typeof messages.en) : x;
      return message
        .replace("is required", tr("is required"))
        .replace(/\b(url|base|set|apiUrl|clientUrl)\b/g, (key) =>
          tr(key as keyof typeof messages.en),
        );
    }),
    ...validate(seed, data.schema),
  ];
  const oidcErrors = errors
    .filter((message) => message.startsWith("OpenID Connect:"))
    .map((message) => `<small class="error">${esc(message)}</small>`)
    .join("");
  const generated = deploymentFiles(profile, seed);
  document.documentElement.lang = language;
  document.title = language === "cs" ? "Průvodce instalací VERA" : "VERA deployment wizard";
  document.querySelector("header h1")!.textContent = document.title;
  document.querySelector("header p")!.textContent = tr(
    "Build a seed and deployment files for your library. Secrets are never collected.",
  );
  app.innerHTML = `<section><div class="language"><button id="language-en">${tr("English")}</button><button id="language-cs">${tr("Čeština")}</button></div><h2>${tr("Library profile")}</h2><div class="row">${field(tr("Library name"), "library", profile.library)}${field(tr("Public URL"), "publicUrl", profile.publicUrl)}${field(tr("First administrator email"), "adminEmail", profile.adminEmail, "email")}</div><h3>${tr("Aleph OAI catalogs")}</h3>${profile.aleph.map((a, i) => `<div class="row">${field(tr("OAI URL"), `aleph.${i}.url`, a.url)}${field(tr("Base"), `aleph.${i}.base`, a.base)}${field(tr("Set"), `aleph.${i}.set`, a.set)}${rowError("Aleph", i)}<button data-remove="aleph.${i}">${tr("Remove")}</button></div>`).join("")}<button id="add-aleph">${tr("Add Aleph base")}</button><h3>${tr("Kramerius")}</h3>${profile.kramerius.map((a, i) => `<div class="row">${field(tr("API URL"), `kramerius.${i}.apiUrl`, a.apiUrl)}${field(tr("Client URL"), `kramerius.${i}.clientUrl`, a.clientUrl)}${rowError("Kramerius", i)}<button data-remove="kramerius.${i}">${tr("Remove")}</button></div>`).join("")}<button id="add-kramerius">${tr("Add Kramerius")}</button><h3>${tr("SMTP")}</h3><div class="row">${field(tr("Host"), "smtp.host", profile.smtp.host)}${field(tr("Port"), "smtp.port", profile.smtp.port)}${field(tr("Sender"), "smtp.from", profile.smtp.from)}${select(tr("TLS"), "smtp.tls", profile.smtp.tls, [...tlsOptions])}</div><h3>${tr("OpenID Connect")}</h3><div class="row">${field(tr("Issuer"), "oidc.issuer", profile.oidc.issuer)}${field(tr("Client ID"), "oidc.client", profile.oidc.client)}${oidcErrors}${field(tr("Groups claim"), "oidc.groupsClaim", profile.oidc.groupsClaim)}${select(tr("Default role"), "oidc.defaultRole", profile.oidc.defaultRole, ["", ...roleIds])}${field(tr("Czech login button"), "oidc.labelCs", profile.oidc.labelCs)}${field(tr("English login button"), "oidc.labelEn", profile.oidc.labelEn)}</div>${profile.oidc.mappings.map((m, i) => `<div class="row">${field(tr("Group name"), `oidc.mappings.${i}.group`, m.group)}${select(tr("VERA role"), `oidc.mappings.${i}.role`, m.role, roleIds)}<button data-remove="oidc.mappings.${i}">${tr("Remove")}</button></div>`).join("")}<button id="add-map">${tr("Add group mapping")}</button><p><label><span><input type="checkbox" data-key="signup" ${profile.signup ? "checked" : ""}> ${tr("Local account sign-up")}</span></label><label><span><input type="checkbox" data-key="observability" ${profile.observability ? "checked" : ""}> ${tr("Observability")}</span></label></p><button id="save-profile">${tr("Save profile JSON")}</button><label>${tr("Load profile or installation seed")}<input id="load-profile" type="file" accept="application/json"></label></section><section><div class="tabs">${["Bare metal", "Docker Compose", "Helm"].map((n) => `<button data-tab="${n}">${tr(n as keyof typeof messages.en)}</button>`).join("")}</div><div id="steps"></div></section><section><h2>${tr("Seed validation")}</h2>${errors.length ? `<ul class="error">${errors.map((x) => `<li>${esc(x)}</li>`).join("")}</ul>` : `<p>${tr("Seed matches the embedded schema.")}</p>`}<button id="download-seed" ${errors.length ? "disabled" : ""}>${tr("Download my-library.json")}</button><h2>${tr("Generated files")}</h2>${
    errors.length
      ? `<p class="error">${errors.map(esc).join("; ")}</p>`
      : Object.entries(generated)
          .filter(([n]) =>
            active === "Bare metal"
              ? n === "vera.env"
              : active === "Docker Compose"
                ? n === ".env"
                : n.startsWith("values") || n.startsWith("kubectl"),
          )
          .map(
            ([n, c]) =>
              `<article><h3>${n}</h3><button data-download="${n}">${tr("Download")}</button><pre>${esc(c)}</pre></article>`,
          )
          .join("")
  }<h2>${tr("Secrets to fill")}</h2><ul>${["VERA_DB_PASSWORD", "VERA_FIRST_ADMIN_PASSWORD"].map((x) => `<li>${x} — ${active === "Bare metal" ? "vera.env" : active === "Docker Compose" ? ".env" : tr("Kubernetes Secret")}: ${tr("leave blank here, then fill with")} <code>openssl rand -base64 32</code>. ${tr("Use a password of at least 12 characters.")}</li>`).join("")}</ul></section>`;
  app.querySelectorAll<HTMLInputElement | HTMLSelectElement>("[data-key]").forEach((el) => {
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
  app.querySelectorAll<HTMLButtonElement>("[data-remove]").forEach((b) => {
    b.onclick = () => {
      const [key, index] = b.dataset.remove!.split(".");
      if (key === "oidc") profile.oidc.mappings.splice(Number(index), 1);
      else (profile as any)[key].splice(Number(index), 1);
      render();
    };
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
    profile.oidc.mappings.push({ group: "", role: roleIds[0] ?? "" });
    render();
  };
  app.querySelector<HTMLButtonElement>("#save-profile")!.onclick = () =>
    download("vera-profile.json", JSON.stringify(profile, null, 2));
  app.querySelector<HTMLButtonElement>("#language-en")!.onclick = () => setLanguage("en");
  app.querySelector<HTMLButtonElement>("#language-cs")!.onclick = () => setLanguage("cs");
  app.querySelector<HTMLInputElement>("#load-profile")!.onchange = async (e) => {
    try {
      const f = (e.target as HTMLInputElement).files?.[0];
      if (f) {
        const x = JSON.parse(await f.text());
        if (x.aleph) profile = { ...blankProfile, ...x };
        else alert(tr("Seed or profile loaded."));
        render();
      }
    } catch {
      alert(tr("Could not load profile JSON."));
    }
  };
  const steps: Record<string, (keyof typeof messages.en)[]> = {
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
    ],
    Helm: [
      "1. Install Kubernetes, Helm and the CloudNativePG operator.",
      "2. Download values.yaml and my-library.json; create the Kubernetes secret with the generated command.",
      "3. Use --set-file vera.installationSeedFile=my-library.json to mount a custom seed.",
      "4. Run helm upgrade --install vera deploy/helm/vera -f values.yaml --namespace vera --create-namespace --wait.",
      "5. Check API logs and health as in INSTALLATION.md chapter 5; sign in at the public URL.",
    ],
  };
  document.querySelector("#steps")!.innerHTML = steps[active]
    .map((s) => `<div class="step">${tr(s)}</div>`)
    .join("");
}
function setLanguage(next: Language) {
  language = next;
  try {
    localStorage.setItem("vera-deploy-wizard-language", language);
  } catch {}
  render();
}
render();
