// Compose operations run in the isolated chaos project and overlay.
const composePrefix = [
  "docker",
  "compose",
  "-p",
  "vera-chaos",
  "--project-directory",
  "deploy/compose",
];

const defaultComposeFiles = ["compose.yaml", "compose.chaos.yaml", "compose.chaos-publish.yaml"];

// -f resolves from the working directory, not from --project-directory.
const fileArgs = (files: string[]) => files.flatMap((file) => ["-f", `deploy/compose/${file}`]);

const composeArgs = [...composePrefix, ...fileArgs(defaultComposeFiles)];

export function composeFileArgs(extraFiles: string[] = []) {
  return [...composePrefix, ...fileArgs([...defaultComposeFiles, ...extraFiles])];
}

function command(extraFiles: string[]) {
  return composeFileArgs(extraFiles);
}

export function scaleArgs(service: string, replicas: number): string[] {
  return ["-d", "--scale", `${service}=${replicas}`, service];
}

export function psqlArgs(sql: string, user = "vera"): string[] {
  return ["psql", "-X", "-U", user, "-d", "vera", "-Atc", sql];
}

async function runCompose(args: string[], output: "inherit" | "pipe") {
  return Bun.spawn(args, {
    stdout: output,
    stderr: output,
    env: {
      ...process.env,
      VERA_INSTALLATION_SEED: "/app/installation-mzk.json",
      VERA_DB_HOST: "toxiproxy",
      COMPOSE_PROFILES: process.env.COMPOSE_PROFILES || "local,chaos",
    },
  });
}

export async function compose(
  action: "stop" | "kill" | "start" | "restart" | "up" | "exec" | "down" | "run",
  service: string,
  ...args: string[]
): Promise<void> {
  const result = await runCompose([...composeArgs, action, service, ...args], "inherit").then(
    (proc) => proc.exited,
  );
  if (result !== 0) throw new Error(`docker compose ${action} ${service} exited ${result}`);
}

export async function composeWithOverlay(
  overlay: string,
  action: "up" | "down" | "exec" | "run" | "stop" | "start" | "restart",
  service: string,
  ...args: string[]
): Promise<void> {
  const result = await runCompose(
    [...command([overlay]), action, service, ...args],
    "inherit",
  ).then((proc) => proc.exited);
  if (result !== 0) throw new Error(`docker compose ${action} ${service} exited ${result}`);
}

export async function composeOutput(action: "exec" | "ps", service: string, ...args: string[]) {
  const proc = await runCompose([...composeArgs, action, service, ...args], "pipe");
  const [stdout, stderr, code] = await Promise.all([
    new Response(proc.stdout).text(),
    new Response(proc.stderr).text(),
    proc.exited,
  ]);
  if (code !== 0) throw new Error(`docker compose ${action} ${service} exited ${code}: ${stderr}`);
  return stdout;
}

export async function composeOutputWithOverlay(
  overlay: string,
  action: "exec" | "ps" | "logs" | "port",
  service: string,
  ...args: string[]
) {
  const proc = await runCompose([...command([overlay]), action, service, ...args], "pipe");
  const [stdout, stderr, code] = await Promise.all([
    new Response(proc.stdout).text(),
    new Response(proc.stderr).text(),
    proc.exited,
  ]);
  if (code !== 0) throw new Error(`docker compose ${action} ${service} exited ${code}: ${stderr}`);
  return stdout;
}

export async function waitFor<T>(
  read: () => Promise<T>,
  ready: (value: T) => boolean,
  timeoutMs = 60_000,
): Promise<T> {
  const until = Date.now() + timeoutMs;
  let latest = await read();
  while (true) {
    if (ready(latest)) return latest;
    if (Date.now() >= until) return latest;
    await Bun.sleep(1000);
    latest = await read();
  }
}
