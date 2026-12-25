import { ChevronRight } from "lucide-react";
import { useNexly } from "@/lib/nexly/store";
import type { Screen } from "@/lib/nexly/types";

const ROWS: { screen: Screen; title: string; detail: string }[] = [
  { screen: { name: "labs" }, title: "Labs", detail: "Searchable mods. Every toggle is real." },
  { screen: { name: "theme" }, title: "Theme", detail: "AMOLED black, gray, or an accent" },
  { screen: { name: "navstudio" }, title: "Navigation", detail: "Solid bar that follows the theme" },
  { screen: { name: "playground" }, title: "Playground", detail: "Try a layout, then keep or drop it" },
  { screen: { name: "smart" }, title: "Smart", detail: "Filters, shortcuts, saved searches" },
  { screen: { name: "ai" }, title: "Assist", detail: "On-device writing tools" },
  { screen: { name: "medialab" }, title: "Media", detail: "Frames already on this device" },
  { screen: { name: "mod" }, title: "Profiles", detail: "Save and restore an experience" },
  { screen: { name: "privacy" }, title: "Privacy", detail: "Hide, drafts, disconnection" },
  { screen: { name: "communities" }, title: "Communities", detail: "Not on the public client API" },
  { screen: { name: "messages" }, title: "Messages", detail: "Not connected" },
  { screen: { name: "diagnostics" }, title: "Diagnostics", detail: "This device and API limits" },
  { screen: { name: "accounts" }, title: "Accounts", detail: "Switch rooms without mixing them" },
];

export function SettingsHub() {
  const pushScreen = useNexly((state) => state.pushScreen);
  return (
    <ul className="px-3 py-3">
      {ROWS.map((row) => (
        <li key={row.title}>
          <button
            type="button"
            onClick={() => pushScreen(row.screen)}
            className="flex min-h-16 w-full items-center gap-3 border-b border-line px-2 text-left"
          >
            <span className="min-w-0 flex-1">
              <span className="block font-medium">{row.title}</span>
              <span className="block text-sm text-muted">{row.detail}</span>
            </span>
            <ChevronRight className="size-4 text-subtle" />
          </button>
        </li>
      ))}
    </ul>
  );
}
