import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import type { ApiError } from "@/api/http";
import { listLoginEntries, loginWithForm } from "@/api/login";
import { disablePluginInstance } from "@/api/plugins";
import { getSession, logout } from "@/api/session";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => {
  server.resetHandlers();
  window.sessionStorage.clear();
});
afterAll(() => server.close());

describe("mock login", () => {
  it("lists enabled identity entries in order", async () => {
    server.use(...createHandlers("reader"));
    expect(await listLoginEntries()).toEqual([
      {
        instanceId: "00000010-0000-7000-8000-000000000022",
        labels: { cs: "Přihlásit se účtem MZK", en: "Log in with MZK account" },
        entry: "redirect",
        canSignUp: false,
        canResetPassword: false,
      },
      {
        instanceId: "00000010-0000-7000-8000-000000000024",
        labels: { cs: "Přihlásit se účtem VERA", en: "Log in with a VERA account" },
        entry: "form",
        canSignUp: true,
        canResetPassword: true,
      },
      {
        instanceId: "00000010-0000-7000-8000-000000000041",
        labels: { cs: "Přihlásit se přes Google", en: "Log in with Google" },
        entry: "redirect",
        canSignUp: false,
        canResetPassword: false,
      },
      {
        instanceId: "00000010-0000-7000-8000-000000000042",
        labels: { cs: "Přihlásit se přes Seznam", en: "Log in with Seznam" },
        entry: "redirect",
        canSignUp: false,
        canResetPassword: false,
      },
    ]);
  });

  it("signs a profile back in through its local form", async () => {
    server.use(...createHandlers("reader"));
    await logout();
    await expect(getSession()).rejects.toMatchObject({ status: 401 } satisfies Partial<ApiError>);
    await loginWithForm("00000010-0000-7000-8000-000000000024", {
      username: "reader",
      password: "x",
    });
    expect((await getSession()).user.id).toBe("00000001-0000-7000-8000-000000000005");
  });

  it("does not accept a redirect identity as a form", async () => {
    server.use(...createHandlers("reader"));
    await expect(
      loginWithForm("00000010-0000-7000-8000-000000000022", { username: "a", password: "x" }),
    ).rejects.toMatchObject({
      status: 404,
    } satisfies Partial<ApiError>);
  });

  it("leaves a disabled identity off the login page", async () => {
    server.use(...createHandlers("admin"));
    await disablePluginInstance("00000010-0000-7000-8000-000000000041");
    expect(await listLoginEntries()).not.toContainEqual(
      expect.objectContaining({ instanceId: "00000010-0000-7000-8000-000000000041" }),
    );
  });
});
