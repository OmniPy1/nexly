import type { LabsPrefs, NavPrefs, ThemePrefs } from "@/lib/nexly/types";

export type Pack = {
  id: string;
  name: string;
  version: string;
  detail: string;
  theme: Partial<ThemePrefs>;
  nav: Partial<NavPrefs>;
  labs: Partial<LabsPrefs>;
};

export const packs: Pack[] = [
  {
    id: "amoled-gray",
    name: "AMOLED Gray",
    version: "1.0",
    detail: "Black page, gray surfaces, solid bar.",
    theme: { appearance: "dark", accent: "ice", amoled: true, mediaFirst: true },
    nav: { material: "solid", blur: 0, opacity: 1 },
    labs: {},
  },
  {
    id: "violet-night",
    name: "Violet Night",
    version: "1.0",
    detail: "Same black page, violet accent.",
    theme: { appearance: "dark", accent: "violet", amoled: true },
    nav: { material: "solid", blur: 0 },
    labs: {},
  },
  {
    id: "ice-light",
    name: "Ice Light",
    version: "1.0",
    detail: "Paper gray, no AMOLED.",
    theme: { appearance: "light", accent: "ice", amoled: false },
    nav: { material: "solid" },
    labs: {},
  },
  {
    id: "compact",
    name: "Compact",
    version: "1.0",
    detail: "Smaller type and tighter cards.",
    theme: { typeScale: "sm", density: "compact", captions: false },
    nav: { showLabels: false, size: 48 },
    labs: { stories: false },
  },
];

export function isBundle(data: unknown) {
  if (!data || typeof data !== "object") return false;
  const bundle = data as { theme?: unknown; nav?: unknown };
  return typeof bundle.theme === "object" && bundle.theme !== null && typeof bundle.nav === "object" && bundle.nav !== null;
}
