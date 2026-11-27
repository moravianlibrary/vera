// PLG-api-kinds, PLG-api-entry: Input; PLG-api-outcome.
import { z } from "zod";
import { languageTextSchema } from "../language-text";
export const inputRefusals = ["unreadable", "origin_not_allowed"] as const;
export const inputRefusalSchema = z.enum(inputRefusals);
export const readBarcodeInputSchema = z.object({ photo: z.string() });
export const readBarcodeAnswerSchema = z.object({ value: z.string().nullable() });
export const readPhotoInputSchema = z.object({ photo: z.string() });
export const readPhotoAnswerSchema = z.object({
  seen: languageTextSchema,
  values: z.array(
    z.object({ label: z.string(), value: z.string(), confidence: z.number().min(0).max(1) }),
  ),
  candidates: z.array(
    z.object({ catalogId: z.string(), title: z.string(), why: languageTextSchema }),
  ),
});
export const entryInputSchema = z.object({
  parameters: z.record(z.string(), z.string()),
  page: z.string().url().nullable(),
});
export const proposalItemSchema = z.discriminatedUnion("kind", [
  z.object({ kind: z.literal("catalogId"), catalogId: z.string() }),
  z.object({ kind: z.literal("identifier"), type: z.string(), value: z.string() }),
]);
export const entryAnswerSchema = z.object({
  item: proposalItemSchema.nullable(),
  unit: z.string().nullable(),
  reason: z.string().nullable(),
  origin: z.string().nullable(),
});
declare const inputPluginKind: unique symbol;
export interface Input {
  readonly [inputPluginKind]?: never;
}
export interface BarcodeReader {
  readBarcode(input: ReadBarcodeInput): Promise<ReadBarcodeAnswer>;
}
export interface PhotoReader {
  readPhoto(input: ReadPhotoInput): Promise<ReadPhotoAnswer>;
}
export interface EntryLinkInput {
  entry(input: EntryInput): Promise<EntryAnswer>;
}
export type ReadBarcodeInput = z.infer<typeof readBarcodeInputSchema>;
export type ReadBarcodeAnswer = z.infer<typeof readBarcodeAnswerSchema>;
export type ReadPhotoInput = z.infer<typeof readPhotoInputSchema>;
export type ReadPhotoAnswer = z.infer<typeof readPhotoAnswerSchema>;
export type EntryInput = z.infer<typeof entryInputSchema>;
export type EntryAnswer = z.infer<typeof entryAnswerSchema>;
