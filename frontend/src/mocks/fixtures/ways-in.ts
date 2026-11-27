// What the mock photo reader sees and recognises: English only, as the seed's fake reader.
import type { PhotoFake } from "@vera/contract/queries/ways-in";

export const photoFake: PhotoFake = {
  seen: { en: "a catalog card" },
  read: [
    { label: { en: "Author" }, value: "Kratochvíl, Josef", confidence: 0.94 },
    { label: { en: "Title" }, value: "Moravské kostely", confidence: 0.97 },
    {
      label: { en: "Published" },
      value: "Brno : Moravský kraj, 1932",
      confidence: 0.71,
    },
    { label: { en: "Shelf mark" }, value: "MB2-0433", confidence: 0.62 },
  ],
  best: "Moravské kostely",
  near: "Kniha o Brně",
};
