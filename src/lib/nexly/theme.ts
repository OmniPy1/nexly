import type { ThemePrefs } from "@/lib/nexly/types";

export const defaultTheme: ThemePrefs = {
  appearance: "dark",
  accent: "violet",
  amoled: true,
  reducedMotion: false,
  radius: 22,
};

export function applyTheme(theme: ThemePrefs) {
  if (typeof document === "undefined") return;
  const root = document.documentElement;
  const media = window.matchMedia("(prefers-color-scheme: dark)");
  const dark = theme.appearance === "dark" || (theme.appearance === "system" && media.matches);
  root.dataset.appearance = dark ? "dark" : "light";
  root.dataset.accent = theme.accent;
  root.dataset.amoled = theme.amoled && dark ? "1" : "0";
  root.dataset.motion = theme.reducedMotion ? "reduce" : "full";
  root.style.setProperty("--nx-radius", `${theme.radius}px`);
}
