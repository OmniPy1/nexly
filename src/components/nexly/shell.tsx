import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { ArrowLeft, Plus, Settings } from "lucide-react";
import { Toaster } from "sonner";
import { Composer } from "@/components/nexly/composer";
import { Feed, ForYouNotice } from "@/components/nexly/feed";
import { Avatar, Mark } from "@/components/nexly/identity";
import { MediaViewer } from "@/components/nexly/media-viewer";
import { AiView, DiagnosticsView, MediaLab, ModView, PrivacyView, SmartView } from "@/components/nexly/modules";
import { DownloadsView } from "@/components/nexly/downloads";
import { FeedStudio, GestureStudio, LabsHub, PerformanceView, StoreView } from "@/components/nexly/labs";
import { FloatingNav, Rail } from "@/components/nexly/nav";
import { BookmarksView, ListDetail, ListsView, NotificationsView } from "@/components/nexly/panels";
import { ProfileView } from "@/components/nexly/profile";
import { SearchView } from "@/components/nexly/search";
import { SettingsHub } from "@/components/nexly/settings-hub";
import { NavStudio, Playground, ThemeStudio } from "@/components/nexly/studio";
import { ThreadView } from "@/components/nexly/thread";
import { Welcome } from "@/components/nexly/welcome";
import { scopeFor, selectTopics } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";
import { applyTheme } from "@/lib/nexly/theme";
import type { Screen } from "@/lib/nexly/types";

export function Splash() {
  return (
    <div className="grid min-h-dvh place-items-center bg-bg text-fg">
      <div className="flex flex-col items-center gap-4">
        <Mark className="size-12" />
        <p className="font-display text-lg font-semibold tracking-tight">Nexly</p>
      </div>
    </div>
  );
}

function titleFor(screen: Screen) {
  switch (screen.name) {
    case "home":
      return "Following";
    case "foryou":
      return "For you";
    case "search":
      return "Search";
    case "notifications":
      return "Notifications";
    case "bookmarks":
      return "Bookmarks";
    case "lists":
      return "Lists";
    case "list":
      return "List";
    case "profile":
      return "Profile";
    case "thread":
      return "Post";
    case "compose":
      return screen.replyToId ? "Reply" : screen.quoteId ? "Quote" : "New post";
    case "media":
      return "Media";
    case "settings":
      return "Settings";
    case "theme":
      return "Theme";
    case "navstudio":
      return "Navigation";
    case "playground":
      return "Playground";
    case "smart":
      return "Smart";
    case "ai":
      return "Assist";
    case "medialab":
      return "Media";
    case "mod":
      return "Profiles";
    case "privacy":
      return "Privacy";
    case "diagnostics":
      return "Diagnostics";
    case "accounts":
      return "Accounts";
    case "communities":
      return "Communities";
    case "messages":
      return "Messages";
    case "labs":
      return "Labs";
    case "feedstudio":
      return "Feed";
    case "gestures":
      return "Gestures";
    case "performance":
      return "Performance";
    case "store":
      return "Store";
    case "downloads":
      return "Downloads";
    default:
      return "Nexly";
  }
}

function ScreenBody() {
  const screen = useNexly((state) => state.screen);
  switch (screen.name) {
    case "welcome":
      return <Welcome />;
    case "home":
      return <Feed />;
    case "foryou":
      return <ForYouNotice />;
    case "search":
      return <SearchView />;
    case "notifications":
      return <NotificationsView />;
    case "bookmarks":
      return <BookmarksView />;
    case "lists":
      return <ListsView />;
    case "list":
      return <ListDetail id={screen.id} />;
    case "profile":
      return <ProfileView handle={screen.handle} />;
    case "thread":
      return <ThreadView id={screen.id} />;
    case "compose":
      return <Composer />;
    case "media":
      return <MediaViewer postId={screen.postId} index={screen.index} />;
    case "settings":
      return <SettingsHub />;
    case "theme":
      return <ThemeStudio />;
    case "navstudio":
      return <NavStudio />;
    case "playground":
      return <Playground />;
    case "smart":
      return <SmartView />;
    case "ai":
      return <AiView />;
    case "medialab":
      return <MediaLab />;
    case "mod":
      return <ModView />;
    case "privacy":
      return <PrivacyView />;
    case "diagnostics":
      return <DiagnosticsView />;
    case "accounts":
      return <Accounts />;
    case "communities":
      return (
        <div className="px-5 py-10">
          <p className="text-xs font-medium tracking-wide text-muted uppercase">Unavailable</p>
          <h2 className="mt-2 font-display text-2xl font-semibold tracking-tight">Communities</h2>
          <p className="mt-3 max-w-[38ch] text-sm leading-relaxed text-muted">
            Communities are not part of the public client API. Nexly will not invent them.
          </p>
        </div>
      );
    case "messages":
      return (
        <div className="px-5 py-10">
          <p className="text-xs font-medium tracking-wide text-muted uppercase">Unavailable</p>
          <h2 className="mt-2 font-display text-2xl font-semibold tracking-tight">Messages</h2>
          <p className="mt-3 max-w-[38ch] text-sm leading-relaxed text-muted">
            Direct messages are limited on the public API and are not connected here.
          </p>
        </div>
      );
    case "labs":
      return <LabsHub />;
    case "feedstudio":
      return <FeedStudio />;
    case "gestures":
      return <GestureStudio />;
    case "performance":
      return <PerformanceView />;
    case "store":
      return <StoreView />;
    case "downloads":
      return <DownloadsView />;
    default:
      return null;
  }
}

function Accounts() {
  const accounts = useNexly((state) => state.accounts);
  const connectedIds = useNexly((state) => state.connectedIds);
  const activeId = useNexly((state) => state.activeAccountId);
  const connect = useNexly((state) => state.connect);
  const switchAccount = useNexly((state) => state.switchAccount);
  const disconnect = useNexly((state) => state.disconnect);
  const connected = accounts.filter((account) => connectedIds.includes(account.id));
  const available = accounts.filter((account) => !connectedIds.includes(account.id));
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">Actions use the active account only. Switching does not post as the previous one.</p>
      <ul className="mt-4">
        {connected.map((account) => (
          <li key={account.id} className="flex items-center gap-3 border-b border-line py-3">
            <Avatar account={account} />
            <span className="min-w-0 flex-1">
              <span className="block font-medium">{account.name}</span>
              <span className="block text-sm text-muted">@{account.handle}</span>
            </span>
            {account.id === activeId ? (
              <span className="text-sm">Active</span>
            ) : (
              <button type="button" className="min-h-11 text-sm" onClick={() => switchAccount(account.id)}>
                Switch
              </button>
            )}
            <button type="button" className="min-h-11 text-sm text-muted" onClick={() => disconnect(account.id)}>
              Remove
            </button>
          </li>
        ))}
      </ul>
      {available.length > 0 ? <h2 className="mt-6 text-sm font-medium text-muted">Add</h2> : null}
      <ul>
        {available.map((account) => (
          <li key={account.id}>
            <button type="button" onClick={() => connect(account.id)} className="flex min-h-16 w-full items-center gap-3 text-left">
              <Avatar account={account} />
              <span>
                <span className="block font-medium">{account.name}</span>
                <span className="block text-sm text-muted">@{account.handle}</span>
              </span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

function Context() {
  const account = useNexly((state) => state.accounts.find((item) => item.id === state.activeAccountId) ?? null);
  const posts = useNexly((state) => state.posts);
  const scope = useNexly((state) => scopeFor(state.scopes, state.activeAccountId));
  const topics = selectTopics(posts);
  if (!account) return null;
  return (
    <aside className="hidden w-[300px] shrink-0 px-5 py-6 xl:block">
      <p className="text-xs font-medium tracking-wide text-muted uppercase">Active</p>
      <p className="mt-2 font-display text-xl font-semibold">{account.name}</p>
      <p className="text-sm text-muted">@{account.handle}</p>
      <p className="mt-8 text-xs font-medium tracking-wide text-muted uppercase">On this device</p>
      <ul className="mt-3">
        {topics.map((topic) => (
          <li key={topic.tag} className="flex min-h-10 items-center justify-between text-sm">
            <span>#{topic.tag}</span>
            <span className="nx-num text-muted">{topic.count}</span>
          </li>
        ))}
      </ul>
      <ul className="mt-6">
        <li className="flex min-h-10 items-center justify-between text-sm">
          <span>Muted</span>
          <span className="nx-num text-muted">{scope.mutedIds.length}</span>
        </li>
        <li className="flex min-h-10 items-center justify-between text-sm">
          <span>Blocked</span>
          <span className="nx-num text-muted">{scope.blockedIds.length}</span>
        </li>
      </ul>
      <p className="mt-4 text-xs leading-relaxed text-subtle">
        Counted from loaded posts. Live trends and For You are not available here.
      </p>
      <p className="mt-4 text-xs text-subtle">N new post · Esc back</p>
    </aside>
  );
}

export function Shell() {
  const screen = useNexly((state) => state.screen);
  const stack = useNexly((state) => state.stack);
  const back = useNexly((state) => state.back);
  const pushScreen = useNexly((state) => state.pushScreen);
  const account = useNexly((state) => state.accounts.find((item) => item.id === state.activeAccountId) ?? null);
  const theme = useNexly((state) => state.theme);
  const hideOnLeave = useNexly((state) => state.privacy.hideOnLeave);
  const dark = theme.appearance === "dark" || theme.amoled;
  const [covered, setCovered] = useState(false);
  const scroller = useRef<HTMLDivElement>(null);
  const positions = useRef<Record<string, number>>({});
  const screenKey = JSON.stringify(screen);

  useLayoutEffect(() => {
    applyTheme(theme);
  }, [theme]);

  useEffect(() => {
    if (!hideOnLeave) return;
    const onHide = () => {
      if (document.hidden) setCovered(true);
    };
    document.addEventListener("visibilitychange", onHide);
    return () => document.removeEventListener("visibilitychange", onHide);
  }, [hideOnLeave]);

  useEffect(() => {
    const el = scroller.current;
    if (!el) return;
    el.scrollTop = positions.current[screenKey] ?? 0;
    return () => {
      positions.current[screenKey] = el.scrollTop;
    };
  }, [screenKey]);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      if (target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA" || target.isContentEditable)) return;
      if (event.key === "Escape") back();
      if (event.key.toLowerCase() === "n" && account) pushScreen({ name: "compose" });
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [account, back, pushScreen]);

  if (covered) {
    return (
      <div className="grid min-h-dvh place-items-center bg-bg text-fg">
        <div className="flex flex-col items-center gap-4">
          <Mark className="size-10" />
          <button type="button" className="min-h-11 rounded-xl bg-fg px-4 text-sm text-bg" onClick={() => setCovered(false)}>
            Show Nexly
          </button>
        </div>
      </div>
    );
  }

  if (screen.name === "welcome") return <Welcome />;

  const canBack = stack.length > 0;
  return (
    <div className="min-h-dvh bg-stage text-fg">
      <div className="mx-auto flex min-h-dvh w-full max-w-[1120px] bg-bg lg:border-x lg:border-line">
        <Rail />
        <section className="relative flex min-h-dvh min-w-0 flex-1 flex-col lg:border-r lg:border-line">
          <header className="nx-safe-top sticky top-0 z-20 flex items-center gap-2 border-b border-line bg-bg px-2 py-2">
            {canBack ? (
              <button type="button" aria-label="Back" onClick={back} className="grid size-11 place-items-center">
                <ArrowLeft className="size-5" />
              </button>
            ) : (
              <button type="button" aria-label="Settings" onClick={() => pushScreen({ name: "settings" })} className="grid size-11 place-items-center">
                <Mark className="size-6" />
              </button>
            )}
            <div className="min-w-0 flex-1">
              <h1 className="truncate font-display text-lg font-semibold leading-tight tracking-tight">{titleFor(screen)}</h1>
              {account ? <p className="truncate text-xs text-muted">@{account.handle}</p> : null}
            </div>
            {screen.name === "home" ? (
              <button type="button" aria-label="New post" onClick={() => pushScreen({ name: "compose" })} className="grid size-11 place-items-center">
                <Plus className="size-5" />
              </button>
            ) : (
              <button type="button" aria-label="Settings" onClick={() => pushScreen({ name: "settings" })} className="grid size-11 place-items-center">
                <Settings className="size-5" />
              </button>
            )}
            {account ? (
              <button type="button" aria-label="Accounts" onClick={() => pushScreen({ name: "accounts" })}>
                <Avatar account={account} className="size-9 text-xs" />
              </button>
            ) : null}
          </header>
          <div ref={scroller} className="min-h-0 flex-1 overflow-y-auto pb-28 lg:pb-8">
            <div key={screenKey} className="nx-in">
              <ScreenBody />
            </div>
          </div>
          <FloatingNav />
        </section>
        <Context />
      </div>
      <Toaster theme={dark ? "dark" : "light"} position="top-center" />
    </div>
  );
}
