import { useEffect, useState } from "react";
import { defaultNav, useNexly } from "@/lib/nexly/store";
import { defaultTheme } from "@/lib/nexly/theme";
import type { AccentId, Appearance, NavKey, NavPrefs } from "@/lib/nexly/types";
import { cn } from "@/lib/cn";

function Choice<T extends string>({
  value,
  current,
  onPick,
  label,
}: {
  value: T;
  current: T;
  onPick: (value: T) => void;
  label: string;
}) {
  const on = value === current;
  return (
    <button
      type="button"
      aria-pressed={on}
      onClick={() => onPick(value)}
      className={cn("min-h-11 flex-1 rounded-xl border border-line text-sm", on ? "bg-fg text-bg" : "text-muted")}
    >
      {label}
    </button>
  );
}

function Slider({
  label,
  min,
  max,
  step,
  value,
  onChange,
}: {
  label: string;
  min: number;
  max: number;
  step: number;
  value: number;
  onChange: (value: number) => void;
}) {
  return (
    <label className="mt-4 block">
      <span className="flex justify-between text-sm">
        <span>{label}</span>
        <span className="nx-num text-muted">{value}</span>
      </span>
      <input
        type="range"
        min={min}
        max={max}
        step={step}
        value={value}
        onChange={(event) => onChange(Number(event.target.value))}
        className="mt-2"
      />
    </label>
  );
}

export function ThemeStudio() {
  const theme = useNexly((state) => state.theme);
  const patchTheme = useNexly((state) => state.patchTheme);
  const resetAppearance = useNexly((state) => state.resetAppearance);
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">Nexly starts as AMOLED black and gray. Accent, type, and radius stay inside that system.</p>
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Appearance</p>
      <div className="mt-2 flex gap-2">
        {(["system", "dark", "light"] as Appearance[]).map((value) => (
          <Choice key={value} value={value} current={theme.appearance} onPick={(appearance) => patchTheme({ appearance })} label={value} />
        ))}
      </div>
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Accent</p>
      <div className="mt-2 flex gap-2">
        {(["ice", "ink", "amber", "violet"] as AccentId[]).map((value) => (
          <Choice key={value} value={value} current={theme.accent} onPick={(accent) => patchTheme({ accent })} label={value} />
        ))}
      </div>
      <button
        type="button"
        aria-pressed={theme.amoled}
        onClick={() => patchTheme({ amoled: !theme.amoled })}
        className="mt-4 flex min-h-11 w-full items-center justify-between border-b border-line text-left"
      >
        <span>AMOLED black</span>
        <span className="text-sm text-muted">{theme.amoled ? "On" : "Off"}</span>
      </button>
      <button
        type="button"
        aria-pressed={theme.reducedMotion}
        onClick={() => patchTheme({ reducedMotion: !theme.reducedMotion })}
        className="flex min-h-11 w-full items-center justify-between border-b border-line text-left"
      >
        <span>Reduced motion</span>
        <span className="text-sm text-muted">{theme.reducedMotion ? "On" : "Off"}</span>
      </button>
      <Slider label="Radius" min={16} max={28} step={1} value={theme.radius} onChange={(radius) => patchTheme({ radius })} />
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Type</p>
      <div className="mt-2 flex gap-2">
        {(["sm", "md", "lg"] as const).map((typeScale) => (
          <Choice key={typeScale} value={typeScale} current={theme.typeScale} onPick={(value) => patchTheme({ typeScale: value })} label={typeScale} />
        ))}
      </div>
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Font</p>
      <div className="mt-2 flex gap-2">
        {(["manrope", "system"] as const).map((font) => (
          <Choice key={font} value={font} current={theme.font} onPick={(value) => patchTheme({ font: value })} label={font} />
        ))}
      </div>
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Icons</p>
      <div className="mt-2 flex gap-2">
        {(["outline", "filled"] as const).map((iconStyle) => (
          <Choice key={iconStyle} value={iconStyle} current={theme.iconStyle} onPick={(value) => patchTheme({ iconStyle: value })} label={iconStyle} />
        ))}
      </div>
      <button type="button" className="mt-4 flex min-h-11 w-full items-center justify-between border-b border-line text-left" onClick={() => patchTheme({ mediaFirst: !theme.mediaFirst })}>
        <span>Media first</span>
        <span className="text-sm text-muted">{theme.mediaFirst ? "On" : "Off"}</span>
      </button>
      <button type="button" className="flex min-h-11 w-full items-center justify-between border-b border-line text-left" onClick={() => patchTheme({ captions: !theme.captions })}>
        <span>Frame captions</span>
        <span className="text-sm text-muted">{theme.captions ? "On" : "Off"}</span>
      </button>
      <div className="mt-6 rounded-card border border-line bg-surface p-4">
        <p className="text-xs text-muted">Preview</p>
        <p className="mt-2 font-display text-xl font-semibold">The page keeps its place.</p>
        <button type="button" className="mt-4 min-h-11 rounded-xl bg-fg px-4 text-sm text-bg">
          Primary
        </button>
      </div>
      <button type="button" className="mt-4 min-h-11 text-sm text-muted" onClick={resetAppearance}>
        Reset appearance
      </button>
      <p className="sr-only">{defaultTheme.accent}</p>
    </div>
  );
}

const LABELS: Record<NavKey, string> = {
  home: "Home",
  search: "Search",
  alerts: "Alerts",
  bookmarks: "Saved",
  lists: "Lists",
};

function NavControls({
  prefs,
  onChange,
}: {
  prefs: NavPrefs;
  onChange: (patch: Partial<NavPrefs>) => void;
}) {
  const move = (key: NavKey, dir: -1 | 1) => {
    const order = [...prefs.order];
    const index = order.indexOf(key);
    const next = index + dir;
    if (index < 0 || next < 0 || next >= order.length) return;
    const swap = order[next];
    if (!swap) return;
    order[next] = key;
    order[index] = swap;
    onChange({ order });
  };
  return (
    <div>
      <p className="text-sm text-muted">The bar is solid and takes the current theme. The mark uses the accent. Glass is optional.</p>
      <ul className="mt-3">
        {prefs.order.map((key) => {
          const hidden = prefs.hidden.includes(key);
          return (
            <li key={key} className="flex min-h-12 items-center gap-2 border-b border-line">
              <span className="flex-1 text-sm">{LABELS[key]}</span>
              <button type="button" className="min-h-11 px-2 text-sm text-muted" onClick={() => move(key, -1)}>
                Up
              </button>
              <button type="button" className="min-h-11 px-2 text-sm text-muted" onClick={() => move(key, 1)}>
                Down
              </button>
              <button
                type="button"
                className="min-h-11 px-2 text-sm"
                onClick={() =>
                  onChange({
                    hidden: hidden ? prefs.hidden.filter((item) => item !== key) : [...prefs.hidden, key],
                  })
                }
              >
                {hidden ? "Show" : "Hide"}
              </button>
            </li>
          );
        })}
      </ul>
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Material</p>
      <div className="mt-2 flex gap-2">
        {(["solid", "glass"] as const).map((material) => (
          <Choice
            key={material}
            value={material}
            current={prefs.material ?? "solid"}
            onPick={(value) => onChange({ material: value, blur: value === "solid" ? 0 : prefs.blur || 16 })}
            label={material}
          />
        ))}
      </div>
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Side</p>
      <div className="mt-2 flex gap-2">
        {(["bottom", "left", "right"] as const).map((side) => (
          <Choice key={side} value={side} current={prefs.side} onPick={(value) => onChange({ side: value })} label={side} />
        ))}
      </div>
      <Slider label="Offset" min={8} max={28} step={1} value={prefs.offset} onChange={(offset) => onChange({ offset })} />
      <Slider label="Size" min={44} max={64} step={1} value={prefs.size} onChange={(size) => onChange({ size })} />
      <Slider label="Opacity" min={0.72} max={1} step={0.02} value={Number(prefs.opacity.toFixed(2))} onChange={(opacity) => onChange({ opacity })} />
      <Slider label="Blur" min={0} max={24} step={1} value={prefs.blur} onChange={(blur) => onChange({ blur })} />
      <Slider label="Bar radius" min={12} max={32} step={1} value={prefs.radius} onChange={(radius) => onChange({ radius })} />
      <button
        type="button"
        className="mt-4 flex min-h-11 w-full items-center justify-between"
        onClick={() => onChange({ showLabels: !prefs.showLabels })}
      >
        <span>Labels</span>
        <span className="text-sm text-muted">{prefs.showLabels ? "On" : "Off"}</span>
      </button>
    </div>
  );
}

export function NavStudio() {
  const nav = useNexly((state) => state.nav);
  const patchNav = useNexly((state) => state.patchNav);
  return (
    <div className="px-4 py-4">
      <NavControls prefs={nav} onChange={patchNav} />
    </div>
  );
}

export function Playground() {
  const nav = useNexly((state) => state.nav);
  const draft = useNexly((state) => state.navDraft);
  const setNavDraft = useNexly((state) => state.setNavDraft);
  const applyNavDraft = useNexly((state) => state.applyNavDraft);
  const [saved, setSaved] = useState<NavPrefs | null>(null);

  useEffect(() => {
    setNavDraft({ ...useNexly.getState().nav });
    return () => setNavDraft(null);
  }, [setNavDraft]);

  const prefs = draft ?? nav;
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">This preview does not replace your navigation until you keep it.</p>
      <div className="mt-4">
        <NavControls
          prefs={prefs}
          onChange={(patch) => setNavDraft({ ...prefs, ...patch })}
        />
      </div>
      <div className="mt-4 flex gap-2">
        <button
          type="button"
          className="min-h-11 flex-1 rounded-xl border border-line"
          onClick={() => {
            setSaved(nav);
            setNavDraft({ ...defaultNav, hidden: [] });
          }}
        >
          Experiment
        </button>
        <button type="button" className="min-h-11 flex-1 rounded-xl bg-fg text-sm font-medium text-bg" onClick={applyNavDraft}>
          Keep
        </button>
      </div>
      <button
        type="button"
        className="mt-2 min-h-11 w-full text-sm text-muted"
        onClick={() => setNavDraft({ ...(saved ?? nav) })}
      >
        Restore
      </button>
    </div>
  );
}
