import { z } from "zod";
import { textIn } from "./names";

export const languageTextSchema = z.object({ en: z.string().trim().min(1) }).catchall(z.string().trim().min(1));
export type LanguageText = z.infer<typeof languageTextSchema>;

export function languageTextOf(texts: Readonly<Record<string, string>>, language: string): string {
  return textIn(texts, language);
}
