// What the mock photo reader sees and recognises.
import type { PhotoFake } from "@vera/contract/queries/ways-in";

export const photoFake: PhotoFake = {
  seen: { en: "a catalog card", cs: "katalogový lístek" },
  read: [
    { label: { en: "Author", cs: "Autor" }, value: "Kratochvíl, Josef", confidence: 0.94 },
    { label: { en: "Title", cs: "Název" }, value: "Moravské kostely", confidence: 0.97 },
    {
      label: { en: "Published", cs: "Vydáno" },
      value: "Brno : Moravský kraj, 1932",
      confidence: 0.71,
    },
    { label: { en: "Shelf mark", cs: "Signatura" }, value: "MB2-0433", confidence: 0.62 },
  ],
  best: "Moravské kostely",
  near: "Kniha o Brně",
};
