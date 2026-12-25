import { Bell, Bookmark, Home, List, Search } from "lucide-react";
import type { LucideIcon } from "lucide-react";
import { cn } from "@/lib/cn";
import { useNexly } from "@/lib/nexly/store";
import type { NavKey, NavPrefs, Screen } from "@/lib/nexly/types";

const ICONS: Record<NavKey, LucideIcon> = {
  home: Home,
  search: Search,
  alerts: Bell,
  bookmarks: Bookmark,
  lists: List,
};

const LABELS: Record<NavKey, string> = {
  home: "Home",
  search: "Search",
  alerts: "Alerts",
  bookmarks: "Saved",
  lists: "Lists",
};

function screenFor(key: NavKey): Screen {
  switch (key) {
    case "home":
      return { name: "home" };
    case "search":
      return { name: "search" };
    case "alerts":
      return { name: "notifications" };
    case "bookmarks":
      return { name: "bookmarks" };
    case "lists":
      return { name: "lists" };
  }
}

export function currentKey(screen: Screen): NavKey | null {
  switch (screen.name) {
    case "home":
    case "foryou":
    case "thread":
    case "compose":
    case "profile":
    case "media":
      return "home";
    case "search":
      return "search";
    case "notifications":
      return "alerts";
    case "bookmarks":
      return "bookmarks";
    case "lists":
    case "list":
      return "lists";
    default:
      return null;
  }
}

function Items({ prefs, vertical }: { prefs: NavPrefs; vertical?: boolean }) {
  const screen = useNexly((state) => state.screen);
  const openScreen = useNexly((state) => state.openScreen);
  const iconStyle = useNexly((state) => state.theme.iconStyle);
  const unread = useNexly((state) =>
    state.notices.some((notice) => notice.accountId === state.activeAccountId && !notice.read),
  );
  const active = currentKey(screen);
  const keys = prefs.order.filter((key) => !prefs.hidden.includes(key));

  return (
    <>
      {keys.map((key) => {
        const Icon = ICONS[key];
        const current = active === key;
        return (
          <button
            key={key}
            type="button"
            className="nx-nav-btn flex min-h-11 min-w-11 flex-col items-center justify-center gap-0.5"
            data-current={current ? "true" : "false"}
            aria-current={current ? "page" : undefined}
            aria-label={LABELS[key]}
            onClick={() => openScreen(screenFor(key))}
          >
            <span
              className={cn(
                "relative grid size-9 place-items-center rounded-full",
                current && "bg-accent text-accent-fg",
              )}
            >
              <Icon
                className="size-5"
                strokeWidth={iconStyle === "filled" ? 2.4 : current ? 2.25 : 1.75}
                fill={iconStyle === "filled" && current ? "currentColor" : "none"}
              />
              {key === "alerts" && unread ? (
                <span className="absolute -top-0.5 -right-0.5 size-1.5 rounded-full bg-fg" />
              ) : null}
            </span>
            {prefs.showLabels || vertical ? <span className="text-xs leading-none">{LABELS[key]}</span> : null}
          </button>
        );
      })}
    </>
  );
}

export function FloatingNav() {
  const nav = useNexly((state) => state.navDraft ?? state.nav);
  const screen = useNexly((state) => state.screen);
  if (screen.name === "welcome") return null;
  const side = nav.side;
  return (
    <div
      className={cn(
        "nx-safe-bottom pointer-events-none fixed z-30 flex lg:hidden",
        side === "bottom" && "inset-x-0 justify-center",
        side === "left" && "inset-y-0 left-0 items-center",
        side === "right" && "inset-y-0 right-0 items-center",
      )}
      style={{
        paddingBottom: side === "bottom" ? nav.offset : undefined,
        paddingLeft: side === "left" ? nav.offset : undefined,
        paddingRight: side === "right" ? nav.offset : undefined,
      }}
    >
      <nav
        aria-label="Primary"
        className={cn(
          "pointer-events-auto flex border border-line",
          nav.material === "glass" ? "bg-surface/80" : "bg-surface",
          side === "bottom" ? "flex-row px-2" : "flex-col py-2",
        )}
        style={{
          opacity: nav.opacity,
          borderRadius: nav.radius,
          backdropFilter: nav.material === "glass" && nav.blur > 0 ? `blur(${nav.blur}px)` : undefined,
          minHeight: side === "bottom" ? nav.size : undefined,
          minWidth: side === "bottom" ? undefined : nav.size,
        }}
      >
        <Items prefs={nav} />
      </nav>
    </div>
  );
}

export function Rail() {
  const nav = useNexly((state) => state.navDraft ?? state.nav);
  const screen = useNexly((state) => state.screen);
  const pushScreen = useNexly((state) => state.pushScreen);
  if (screen.name === "welcome") return null;
  return (
    <nav aria-label="Primary" className="hidden w-[88px] shrink-0 flex-col items-center gap-1 border-r border-line py-4 lg:flex">
      <Items prefs={{ ...nav, showLabels: true }} vertical />
      <button
        type="button"
        className="nx-nav-btn mt-auto min-h-11 px-2 text-xs"
        onClick={() => pushScreen({ name: "settings" })}
      >
        Settings
      </button>
    </nav>
  );
}
