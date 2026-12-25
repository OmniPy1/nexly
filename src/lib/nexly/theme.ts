import type { FluidityPrefs, LabsPrefs, ThemePrefs } from "@/lib/nexly/types";

export const defaultTheme: ThemePrefs = {
  appearance: "dark",
  accent: "ice",
  amoled: true,
  reducedMotion: false,
  radius: 22,
  typeScale: "md",
  density: "regular",
  mediaFirst: true,
  captions: true,
  iconStyle: "outline",
  font: "manrope",
};

export const defaultLabs: LabsPrefs = {
  stories: true,
  swipeBookmark: false,
  swipeMute: false,
  swipeThreshold: 72,
  dataSaver: false,
  experimentalAssist: true,
  showForYou: true,
};

export const defaultFluidity: FluidityPrefs = {
  fps: 60,
  smoothness: "balanced",
  matchPhone: true,
  model: "This device",
  panelHz: 60,
};

export function applyFluidity(prefs: FluidityPrefs) {
  if (typeof document === "undefined") return;
  const root = document.documentElement;
  root.dataset.fps = String(prefs.fps);
  root.dataset.smooth = prefs.smoothness;
  const ms = prefs.smoothness === "fluid" ? 90 : prefs.smoothness === "calm" ? 220 : 150;
  root.style.setProperty("--nx-motion", `${ms}ms`);
  const native = (window as Window & { NexlyAndroid?: { setFluid?: (fps: number, smooth: string) => void } }).NexlyAndroid;
  native?.setFluid?.(prefs.fps, prefs.smoothness);
}

export function applyTheme(theme: ThemePrefs) {
  if (typeof document === "undefined") return;
  const root = document.documentElement;
  const media = window.matchMedia("(prefers-color-scheme: dark)");
  const dark = theme.appearance === "dark" || (theme.appearance === "system" && media.matches);
  root.dataset.appearance = dark ? "dark" : "light";
  root.dataset.accent = theme.accent;
  root.dataset.amoled = theme.amoled && dark ? "1" : "0";
  root.dataset.motion = theme.reducedMotion ? "reduce" : "full";
  root.dataset.font = theme.font;
  root.dataset.density = theme.density;
  root.style.setProperty("--nx-radius", `${theme.radius}px`);
  root.style.fontSize = theme.typeScale === "sm" ? "15px" : theme.typeScale === "lg" ? "18px" : "16px";
}
