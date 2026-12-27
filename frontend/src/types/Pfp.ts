export type PFP =
  | "ace"
  | "brook"
  | "buggy"
  | "choppa"
  | "corazon"
  | "dofi"
  | "enel"
  | "franky"
  | "jimbe"
  | "law"
  | "luffy"
  | "merry"
  | "nami"
  | "robin"
  | "roger"
  | "sanji"
  | "shanks"
  | "sunny"
  | "usopp"
  | "yamato"
  | "zoro";

export const DEFAULT_PFP: PFP = "luffy";

export const PFP_OPTIONS: readonly PFP[] = [
  "luffy",
  "zoro",
  "nami",
  "usopp",
  "sanji",
  "choppa",
  "robin",
  "franky",
  "brook",
  "jimbe",
  "ace",
  "shanks",
  "roger",
  "law",
  "corazon",
  "dofi",
  "enel",
  "buggy",
  "yamato",
  "merry",
  "sunny",
];

export function getPfpSrc(pfp?: PFP | null): string {
  return `/pfps/${pfp ?? DEFAULT_PFP}.webp`;
}

export function formatPfpLabel(pfp: PFP): string {
  return pfp.charAt(0).toUpperCase() + pfp.slice(1);
}
