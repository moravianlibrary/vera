import { z } from "zod";

// Strict: the API takes Czech and English texts and nothing else, so no other key is ever stored.
export const textSchema = z.strictObject({
  cs: z.string().trim().min(1).optional(),
  en: z.string().trim().min(1).optional(),
});

// minProperties carries the refinement into the contract, where the request check enforces it.
export const namesSchema = textSchema
  .refine(
    (names) => names.cs !== undefined || names.en !== undefined,
    "Give it a name in at least one language",
  )
  .meta({ minProperties: 1 });

export type Names = z.infer<typeof namesSchema>;

export function otherLanguage(language: "cs" | "en"): "cs" | "en" {
  return language === "cs" ? "en" : "cs";
}

export function nameIn(names: Names, language: "cs" | "en"): string {
  return textIn(names, language);
}

export function textIn(
  texts: Readonly<Record<string, string | undefined>>,
  language: string,
): string {
  return (
    texts[language] ?? texts.en ?? Object.values(texts).find((text) => text !== undefined) ?? ""
  );
}

export function namesAfterEdit(names: Names, language: "cs" | "en", value: string): Names {
  return { ...names, [language]: value };
}

export function namesToSave(names: Names): Names {
  const cs = names.cs?.trim();
  const en = names.en?.trim();
  return {
    ...(cs ? { cs } : {}),
    ...(en ? { en } : {}),
  };
}

export function textsToSave(texts: z.infer<typeof textSchema>): z.infer<typeof textSchema> {
  const cs = texts.cs?.trim();
  const en = texts.en?.trim();
  return {
    ...(cs ? { cs } : {}),
    ...(en ? { en } : {}),
  };
}
