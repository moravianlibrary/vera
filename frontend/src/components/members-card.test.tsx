import { render, screen } from "@testing-library/react";
import { I18nextProvider } from "react-i18next";
import { expect, it } from "vitest";
import { MembersCard } from "@/components/members-card";
import { i18n } from "@/i18n";

it("shows a member's project access marker beside their name", () => {
  render(
    <I18nextProvider i18n={i18n}>
      <MembersCard
        title="Members"
        emptyText="Nobody yet"
        members={[
          {
            kind: "user",
            id: "member",
            label: "Marta",
            role: "member",
            note: <span className="text-tone-amber-foreground">no role reaches this project</span>,
          },
        ]}
      />
    </I18nextProvider>,
  );

  expect(screen.getByText("no role reaches this project").className).toContain(
    "text-tone-amber-foreground",
  );
});
