import { useMemo, useState } from "react";
import { useNexly } from "@/lib/nexly/store";
import { packs } from "@/lib/nexly/packs";
import type { FrameRate, Screen, Smoothness } from "@/lib/nexly/types";
import { cn } from "@/lib/cn";

type Row = { title: string; detail: string; category: string; screen: Screen };

const ROWS: Row[] = [
  { title: "Appearance", detail: "Theme, type, density, icons", category: "Appearance", screen: { name: "theme" } },
  { title: "Navigation", detail: "Bar, placement, material", category: "Navigation", screen: { name: "navstudio" } },
  { title: "Playground", detail: "Try a bar, then keep or drop it", category: "Navigation", screen: { name: "playground" } },
  { title: "Feed", detail: "Stories, density, For You", category: "Feed", screen: { name: "feedstudio" } },
  { title: "Gestures", detail: "Swipe bookmark and mute", category: "Feed", screen: { name: "gestures" } },
  { title: "Downloads", detail: "Queue, upscale, format", category: "Media", screen: { name: "downloads" } },
  { title: "Smart", detail: "Filters and saved searches", category: "Smart", screen: { name: "smart" } },
  { title: "Assist", detail: "On-device writing tools", category: "Smart", screen: { name: "ai" } },
  { title: "Accounts", detail: "Rooms stay separate", category: "Accounts", screen: { name: "accounts" } },
  { title: "Privacy", detail: "Confirm, hide, clear", category: "Privacy", screen: { name: "privacy" } },
  { title: "Performance", detail: "This device and storage", category: "Performance", screen: { name: "performance" } },
  { title: "Profiles", detail: "Save, export, restore", category: "Recovery", screen: { name: "mod" } },
  { title: "Store", detail: "Verified packs, no downloaded code", category: "Store", screen: { name: "store" } },
  { title: "Diagnostics", detail: "API limits", category: "Performance", screen: { name: "diagnostics" } },
];

function Toggle({ label, on, onToggle, detail }: { label: string; on: boolean; onToggle: () => void; detail?: string }) {
  return (
    <button type="button" onClick={onToggle} className="flex min-h-12 w-full items-center justify-between gap-3 border-b border-line text-left">
      <span>
        <span className="block">{label}</span>
        {detail ? <span className="block text-sm text-muted">{detail}</span> : null}
      </span>
      <span className="text-sm text-muted">{on ? "On" : "Off"}</span>
    </button>
  );
}

export function LabsHub() {
  const pushScreen = useNexly((state) => state.pushScreen);
  const theme = useNexly((state) => state.theme);
  const nav = useNexly((state) => state.nav);
  const labs = useNexly((state) => state.labs);
  const [query, setQuery] = useState("");
  const rows = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return ROWS;
    return ROWS.filter((row) => `${row.title} ${row.detail} ${row.category}`.toLowerCase().includes(q));
  }, [query]);
  const notes: string[] = [];
  if (nav.material === "glass" && theme.amoled) notes.push("Glass softens AMOLED black.");
  if (labs.dataSaver && theme.mediaFirst) notes.push("Data Saver hides frames even when media-first is on.");
  if ((labs.swipeBookmark || labs.swipeMute) && theme.reducedMotion) notes.push("Swipes still run. Motion is reduced.");
  return (
    <div className="px-4 py-4">
      <p className="text-xs font-medium tracking-wide text-muted uppercase">Labs 1.0</p>
      <p className="mt-2 text-sm text-muted">Every control here changes this client and is saved on this device.</p>
      <input
        value={query}
        onChange={(event) => setQuery(event.target.value)}
        placeholder="Search labs"
        className="mt-4 min-h-11 w-full rounded-xl border border-line bg-surface px-3"
      />
      {notes.length > 0 ? (
        <ul className="mt-3">
          {notes.map((note) => (
            <li key={note} className="text-sm text-muted">{note}</li>
          ))}
        </ul>
      ) : null}
      <ul className="mt-3">
        {rows.map((row) => (
          <li key={row.title}>
            <button type="button" onClick={() => pushScreen(row.screen)} className="flex min-h-16 w-full items-center gap-3 border-b border-line text-left">
              <span className="min-w-0 flex-1">
                <span className="block text-xs text-subtle">{row.category}</span>
                <span className="block font-medium">{row.title}</span>
                <span className="block text-sm text-muted">{row.detail}</span>
              </span>
            </button>
          </li>
        ))}
      </ul>
      {rows.length === 0 ? <p className="mt-4 text-sm text-muted">No match.</p> : null}
    </div>
  );
}

export function FeedStudio() {
  const theme = useNexly((state) => state.theme);
  const labs = useNexly((state) => state.labs);
  const smart = useNexly((state) => state.smart);
  const patchTheme = useNexly((state) => state.patchTheme);
  const patchLabs = useNexly((state) => state.patchLabs);
  const patchSmart = useNexly((state) => state.patchSmart);
  return (
    <div className="px-4 py-4">
      <Toggle label="Stories" detail="Following accounts above the feed" on={labs.stories} onToggle={() => patchLabs({ stories: !labs.stories })} />
      <Toggle label="For You entry" detail="The button stays honest. The feed is not invented." on={labs.showForYou} onToggle={() => patchLabs({ showForYou: !labs.showForYou })} />
      <Toggle label="Media first" detail="Frames sit above the text" on={theme.mediaFirst} onToggle={() => patchTheme({ mediaFirst: !theme.mediaFirst })} />
      <Toggle label="Hide reposts" on={smart.hideReposts} onToggle={() => patchSmart({ hideReposts: !smart.hideReposts })} />
      <Toggle label="Frames only" on={smart.mediaOnly} onToggle={() => patchSmart({ mediaOnly: !smart.mediaOnly })} />
      <p className="mt-5 text-xs font-medium tracking-wide text-muted uppercase">Density</p>
      <div className="mt-2 flex gap-2">
        {(["compact", "regular", "roomy"] as const).map((density) => (
          <button
            key={density}
            type="button"
            onClick={() => patchTheme({ density })}
            className={cn("min-h-11 flex-1 rounded-xl border border-line text-sm", theme.density === density && "bg-fg text-bg")}
          >
            {density}
          </button>
        ))}
      </div>
    </div>
  );
}

export function GestureStudio() {
  const labs = useNexly((state) => state.labs);
  const patchLabs = useNexly((state) => state.patchLabs);
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">A sideways swipe acts. A vertical drag still scrolls. System back is unchanged.</p>
      <div className="mt-4">
        <Toggle label="Swipe right to bookmark" on={labs.swipeBookmark} onToggle={() => patchLabs({ swipeBookmark: !labs.swipeBookmark })} />
        <Toggle label="Swipe left to mute" on={labs.swipeMute} onToggle={() => patchLabs({ swipeMute: !labs.swipeMute })} />
      </div>
      <label className="mt-4 block">
        <span className="flex justify-between text-sm">
          <span>Threshold</span>
          <span className="nx-num text-muted">{labs.swipeThreshold}</span>
        </span>
        <input
          type="range"
          min={48}
          max={140}
          step={4}
          value={labs.swipeThreshold}
          onChange={(event) => patchLabs({ swipeThreshold: Number(event.target.value) })}
          className="mt-2"
        />
      </label>
      {labs.swipeBookmark && labs.swipeMute ? <p className="mt-3 text-sm text-muted">No conflict. Right and left do different things.</p> : null}
    </div>
  );
}

export function PerformanceView() {
  const posts = useNexly((state) => state.posts.length);
  const connected = useNexly((state) => state.connectedIds.length);
  const labs = useNexly((state) => state.labs);
  const fluidity = useNexly((state) => state.fluidity);
  const patchLabs = useNexly((state) => state.patchLabs);
  const patchFluidity = useNexly((state) => state.patchFluidity);
  const matchPhone = useNexly((state) => state.matchPhone);
  const clearDrafts = useNexly((state) => state.clearDrafts);
  const clearSearches = useNexly((state) => state.clearSearches);
  const stored = typeof window === "undefined" ? 0 : new Blob([localStorage.getItem("nexly-v5") ?? ""]).size;
  const rates: FrameRate[] = [30, 60, 90, 120];
  const feels: Smoothness[] = ["calm", "balanced", "fluid"];
  return (
    <div className="px-4 py-4">
      <p className="text-xs font-medium tracking-wide text-muted uppercase">This phone</p>
      <p className="mt-2 font-medium">{fluidity.model}</p>
      <p className="text-sm text-muted">Panel {fluidity.panelHz} Hz. App target {fluidity.fps} fps.</p>
      <button type="button" className="mt-3 min-h-11 rounded-xl bg-fg px-4 text-sm text-bg" onClick={matchPhone}>
        Match this phone
      </button>
      <p className="mt-6 text-sm text-muted">Frame rate</p>
      <div className="mt-2 flex gap-2">
        {rates.map((rate) => (
          <button
            key={rate}
            type="button"
            aria-pressed={fluidity.fps === rate}
            onClick={() => patchFluidity({ fps: rate })}
            className={cn("min-h-11 flex-1 rounded-xl border text-sm", fluidity.fps === rate ? "border-fg bg-fg text-bg" : "border-line")}
          >
            {rate}
          </button>
        ))}
      </div>
      <p className="mt-6 text-sm text-muted">Smoothness</p>
      <div className="mt-2 flex gap-2">
        {feels.map((feel) => (
          <button
            key={feel}
            type="button"
            aria-pressed={fluidity.smoothness === feel}
            onClick={() => patchFluidity({ smoothness: feel })}
            className={cn("min-h-11 flex-1 rounded-xl border text-sm capitalize", fluidity.smoothness === feel ? "border-fg bg-fg text-bg" : "border-line")}
          >
            {feel}
          </button>
        ))}
      </div>
      <ul className="mt-6">
        <li className="flex min-h-11 items-center justify-between border-b border-line text-sm"><span className="text-muted">Saved state</span><span className="nx-num">{stored} bytes</span></li>
        <li className="flex min-h-11 items-center justify-between border-b border-line text-sm"><span className="text-muted">Posts on device</span><span className="nx-num">{posts}</span></li>
        <li className="flex min-h-11 items-center justify-between border-b border-line text-sm"><span className="text-muted">Connected rooms</span><span className="nx-num">{connected}</span></li>
      </ul>
      <div className="mt-4">
        <Toggle label="Data Saver" detail="Hides frame images. Titles stay." on={labs.dataSaver} onToggle={() => patchLabs({ dataSaver: !labs.dataSaver })} />
      </div>
      <button type="button" className="mt-4 min-h-11 w-full text-left text-sm" onClick={clearDrafts}>Clear this account's draft</button>
      <button type="button" className="min-h-11 w-full text-left text-sm" onClick={clearSearches}>Clear this account's searches</button>
    </div>
  );
}

export function StoreView() {
  const applyPack = useNexly((state) => state.applyPack);
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">Verified packs only. Nothing here downloads or runs code.</p>
      <ul className="mt-3">
        {packs.map((pack) => (
          <li key={pack.id} className="border-b border-line py-3">
            <span className="flex items-baseline justify-between gap-3">
              <span className="font-medium">{pack.name}</span>
              <span className="nx-num text-xs text-muted">{pack.version}</span>
            </span>
            <p className="mt-1 text-sm text-muted">{pack.detail}</p>
            <button
              type="button"
              className="mt-2 min-h-11 rounded-xl bg-fg px-4 text-sm text-bg"
              onClick={() => applyPack(pack.theme, pack.nav, pack.labs)}
            >
              Use
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}
