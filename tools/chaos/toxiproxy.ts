// Small Toxiproxy client; scenarios always remove an injected toxic in finally blocks.
export type Toxic = {
  name: string;
  type: string;
  stream: "upstream" | "downstream";
  toxicity?: number;
  attributes: Record<string, number>;
};

export class Toxiproxy {
  constructor(private readonly base = process.env.TOXIPROXY_API ?? "http://127.0.0.1:8474") {}

  async create(name: string, listen: string, upstream: string): Promise<void> {
    await this.request("/proxies", "POST", { name, listen, upstream, enabled: true });
  }

  async enable(name: string, enabled: boolean): Promise<void> {
    await this.request(`/proxies/${name}`, "POST", { enabled });
  }

  async addToxic(proxy: string, toxic: Toxic): Promise<void> {
    await this.request(`/proxies/${proxy}/toxics`, "POST", toxic);
  }

  async removeToxic(proxy: string, name: string): Promise<void> {
    await this.request(`/proxies/${proxy}/toxics/${name}`, "DELETE");
  }

  private async request(path: string, method: string, body?: unknown): Promise<void> {
    const response = await fetch(`${this.base}${path}`, {
      method,
      headers: body ? { "content-type": "application/json" } : undefined,
      body: body ? JSON.stringify(body) : undefined,
    });
    if (!response.ok)
      throw new Error(`Toxiproxy ${method} ${path}: ${response.status} ${await response.text()}`);
  }
}
