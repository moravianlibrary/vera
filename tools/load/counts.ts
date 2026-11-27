const path = process.argv[2];
if (!path) throw new Error("Usage: bun tools/load/counts.ts <seed.json>");
const seed = await Bun.file(path).json();
const collections = seed.collections ?? {};
const counts = {
  documents: collections.documents?.length ?? 0,
  requests: collections.requests?.length ?? 0,
  iterations: collections.iterations?.length ?? 0,
  lists: collections.lists?.length ?? 0,
};
console.log(JSON.stringify(counts));
