// Keep the Documents to Lists handover out of the URL and across a reload in this tab.
const key = "vera:list-handover";

export function saveListHandover(value: unknown): void {
  sessionStorage.setItem(key, JSON.stringify(value));
}

export function takeListHandover(): unknown {
  const raw = sessionStorage.getItem(key);
  sessionStorage.removeItem(key);
  if (raw === null) return null;
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}
