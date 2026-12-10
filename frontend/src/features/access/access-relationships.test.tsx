import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { AccessRelationships } from "@/features/access/access-relationships";
import { accessIndex } from "@/mocks/access";

const index = accessIndex();
const names = {
  user: (id: string) => `User ${id}`,
  role: (id: string) => `Role ${id}`,
  group: (id: string) => `Group ${id}`,
  custody: (id: string) => `Custody ${id}`,
  instance: (id: string) => `Instance ${id}`,
  project: (id: string) => `Project ${id}`,
  category: (id: string) => `Category ${id}`,
};

describe("AccessRelationships", () => {
  it("shows who signs in through an instance and the roles it gives", () => {
    const instance = index.identityInstances.find((item) =>
      index.users.some((user) =>
        user.identities.some((identity) => identity.instanceId === item.id),
      ),
    );
    expect(instance).toBeDefined();
    const user = index.users.find((item) =>
      item.identities.some((identity) => identity.instanceId === instance?.id),
    );
    expect(user).toBeDefined();
    const onSelect = vi.fn();

    render(
      <AccessRelationships
        index={index}
        names={names}
        selected={{ kind: "identity-instances", id: instance?.id ?? "" }}
        onSelect={onSelect}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: names.user(user?.id ?? "") }));
    expect(onSelect).toHaveBeenCalledWith({ kind: "users", id: user?.id });
    const roleIds = [
      ...(instance?.defaultRoleId ? [instance.defaultRoleId] : []),
      ...(instance?.mappings.map(({ roleId }) => roleId) ?? []),
    ];
    expect(roleIds.length).toBeGreaterThan(0);
    for (const roleId of roleIds) {
      expect(screen.getAllByRole("button", { name: names.role(roleId) }).length).toBeGreaterThan(0);
    }
  });

  it("shows the people a shared watchlist reaches and its audience groups or roles", () => {
    const watchlist = index.sharedWatchlists.find((item) => item.reachedUserIds.length > 0);
    expect(watchlist).toBeDefined();
    const userId = watchlist?.reachedUserIds[0] ?? "";
    const onSelect = vi.fn();

    render(
      <AccessRelationships
        index={index}
        names={names}
        selected={{ kind: "watchlists", id: watchlist?.id ?? "" }}
        onSelect={onSelect}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: names.user(userId) }));
    expect(onSelect).toHaveBeenCalledWith({ kind: "users", id: userId });
    if (watchlist?.audience.kind === "some") {
      for (const roleId of watchlist.audience.roleIds) {
        expect(screen.getByRole("button", { name: names.role(roleId) })).toBeInTheDocument();
      }
      for (const groupId of watchlist.audience.groupIds) {
        expect(screen.getByRole("button", { name: names.group(groupId) })).toBeInTheDocument();
      }
    }
  });
});
