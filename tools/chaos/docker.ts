// Compose operations run in the same project as the caller's stack.
export async function compose(
  action: "stop" | "kill" | "start" | "restart",
  service: string,
): Promise<void> {
  const result = await Bun.spawn(
    ["docker", "compose", "--project-directory", "deploy/compose", action, service],
    { stdout: "inherit", stderr: "inherit" },
  ).exited;
  if (result !== 0) throw new Error(`docker compose ${action} ${service} exited ${result}`);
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
