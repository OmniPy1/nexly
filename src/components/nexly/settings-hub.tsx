import { Section, Row } from "@/components/nexly/identity";
import { useNexly } from "@/lib/nexly/store";
import type { Screen } from "@/lib/nexly/types";

const GROUPS: { title: string; rows: { screen: Screen; title: string; detail: string }[] }[] = [
  {
    title: "Nexly",
    rows: [
      { screen: { name: "labs" }, title: "Labs", detail: "Mods, feed, gestures, performance" },
      { screen: { name: "theme" }, title: "Theme", detail: "AMOLED black, gray, type, radius" },
      { screen: { name: "navstudio" }, title: "Navigation", detail: "Capsule bar, placement, labels" },
    ],
  },
  {
    title: "Account",
    rows: [
      { screen: { name: "accounts" }, title: "Account", detail: "The X account signed in here" },
      { screen: { name: "downloads" }, title: "Downloads", detail: "Queue, scale, and saved files" },
      { screen: { name: "privacy" }, title: "Privacy", detail: "Hide on leave, confirm posts" },
    ],
  },
  {
    title: "Tools",
    rows: [
      { screen: { name: "smart" }, title: "Smart", detail: "Filters and saved searches" },
      { screen: { name: "ai" }, title: "Assist", detail: "On-device writing tools" },
      { screen: { name: "mod" }, title: "Profiles", detail: "Save and restore this setup" },
      { screen: { name: "diagnostics" }, title: "Diagnostics", detail: "This device and API limits" },
    ],
  },
];

export function SettingsHub() {
  const pushScreen = useNexly((state) => state.pushScreen);
  return (
    <div className="px-4 pb-6">
      <p className="px-1 pt-4 text-sm text-muted">Everything here belongs to Nexly on this phone.</p>
      {GROUPS.map((group) => (
        <Section key={group.title} title={group.title}>
          {group.rows.map((row) => (
            <Row
              key={row.title}
              title={row.title}
              detail={row.detail}
              onClick={() => pushScreen(row.screen)}
            />
          ))}
        </Section>
      ))}
    </div>
  );
}