import { create } from "zustand";
import { createJSONStorage, persist, type StateStorage } from "zustand/middleware";
import { CHAR_LIMIT, makeId } from "@/lib/nexly/format";
import { buildWorld } from "@/lib/nexly/seed";
import { readDevice, recommend } from "@/lib/nexly/device";
import { defaultFluidity, defaultLabs, defaultTheme } from "@/lib/nexly/theme";
import { emptyScope, type Account, type DownloadJob, type ExperienceProfile, type FluidityPrefs, type LabsPrefs, type Media, type NavKey, type NavPrefs, type NList, type Notice, type Post, type PrivacyPrefs, type Scope, type Screen, type SmartPrefs, type ThemePrefs } from "@/lib/nexly/types";
import type { XConfig, XSession } from "@/lib/nexly/x-auth";

const world = buildWorld(Date.now());

export const defaultNav: NavPrefs = {
  order: ["home", "search", "alerts", "bookmarks", "lists"],
  hidden: [],
  side: "bottom",
  offset: 14,
  size: 52,
  opacity: 1,
  blur: 0,
  showLabels: false,
  radius: 28,
  material: "solid",
};

const defaultPrivacy: PrivacyPrefs = { confirmPost: true, hideOnLeave: false };
const defaultSmart: SmartPrefs = { hideReposts: false, mediaOnly: false, muteWords: [] };

function scopeOf(scopes: Record<string, Scope>, id: string): Scope {
  return scopes[id] ?? emptyScope;
}

const memory = new Map<string, string>();
const safeStorage: StateStorage = {
  getItem: (key) => (typeof window === "undefined" ? (memory.get(key) ?? null) : localStorage.getItem(key)),
  setItem: (key, value) => {
    if (typeof window === "undefined") memory.set(key, value);
    else localStorage.setItem(key, value);
  },
  removeItem: (key) => {
    if (typeof window === "undefined") memory.delete(key);
    else localStorage.removeItem(key);
  },
};

type Result = { ok: true } | { ok: false; error: string };

type Data = {
  connectedIds: string[];
  activeAccountId: string | null;
  accounts: typeof world.accounts;
  posts: Post[];
  notices: Notice[];
  lists: NList[];
  theme: ThemePrefs;
  nav: NavPrefs;
  navDraft: NavPrefs | null;
  drafts: Record<string, string>;
  searches: Record<string, string[]>;
  scopes: Record<string, Scope>;
  profiles: ExperienceProfile[];
  smart: SmartPrefs;
  privacy: PrivacyPrefs;
  labs: LabsPrefs;
  fluidity: FluidityPrefs;
  downloads: DownloadJob[];
  xConfig: XConfig;
  xSession: XSession | null;
  screen: Screen;
  stack: Screen[];
};

type Actions = {
  connect: (id: string) => void;
  disconnect: (id: string) => void;
  switchAccount: (id: string) => void;
  openScreen: (screen: Screen) => void;
  pushScreen: (screen: Screen) => void;
  back: () => void;
  like: (postId: string) => void;
  repost: (postId: string) => void;
  bookmark: (postId: string) => void;
  follow: (accountId: string) => void;
  publish: (text: string, media?: Media[]) => Result;
  publishChain: (parts: string[], media?: Media[]) => Result;
  removePost: (postId: string) => void;
  toggleMute: (accountId: string) => void;
  toggleBlock: (accountId: string) => void;
  pinPost: (postId: string) => void;
  toggleListMember: (listId: string, memberId: string) => void;
  setDraft: (text: string) => void;
  clearDrafts: () => void;
  markAllRead: () => void;
  rememberSearch: (query: string) => void;
  clearSearches: () => void;
  patchTheme: (patch: Partial<ThemePrefs>) => void;
  patchNav: (patch: Partial<NavPrefs>) => void;
  setNavDraft: (draft: NavPrefs | null) => void;
  applyNavDraft: () => void;
  moveNav: (key: NavKey, dir: -1 | 1) => void;
  toggleNavKey: (key: NavKey) => void;
  patchSmart: (patch: Partial<SmartPrefs>) => void;
  patchPrivacy: (patch: Partial<PrivacyPrefs>) => void;
  patchLabs: (patch: Partial<LabsPrefs>) => void;
  patchFluidity: (patch: Partial<FluidityPrefs>) => void;
  matchPhone: () => void;
  applyPack: (theme: Partial<ThemePrefs>, nav: Partial<NavPrefs>, labs: Partial<LabsPrefs>) => void;
  saveProfile: (name: string) => void;
  applyProfile: (id: string) => void;
  deleteProfile: (id: string) => void;
  resetAppearance: () => void;
  addList: (name: string) => void;
  importBundle: (data: unknown) => boolean;
  addDownload: (job: DownloadJob) => void;
  patchDownload: (id: string, patch: Partial<DownloadJob>) => void;
  retryDownload: (id: string) => void;
  removeDownload: (id: string) => void;
  clearDownloads: () => void;
  setXConfig: (patch: Partial<XConfig>) => void;
  finishSignIn: (session: XSession) => void;
  setLiveFeed: (accounts: Account[], posts: Post[]) => void;
  signOut: () => void;
};

export type NexlyState = Data & Actions;

function toggleId(list: string[], id: string) {
  return list.includes(id) ? list.filter((item) => item !== id) : [...list, id];
}

const emptyConfig: XConfig = {
  clientId: "NGFueWVkWEZiUWFhSWp1SHBlYTU6MTpjaQ",
  clientSecret: "",
  redirectUri: "nexly://callback",
};

const initial: Data = {
  connectedIds: [],
  activeAccountId: null,
  accounts: [],
  posts: [],
  notices: [],
  lists: [],
  theme: defaultTheme,
  nav: defaultNav,
  navDraft: null,
  drafts: {},
  searches: {},
  profiles: [],
  scopes: {},
  smart: defaultSmart,
  privacy: defaultPrivacy,
  labs: defaultLabs,
  fluidity: defaultFluidity,
  downloads: [],
  xConfig: emptyConfig,
  xSession: null,
  screen: { name: "welcome" },
  stack: [],
};

export const useNexly = create<NexlyState>()(
  persist(
    (set, get) => ({
      ...initial,
      connect: (id) => {
        if (!get().accounts.some((account) => account.id === id)) return;
        const connectedIds = get().connectedIds.includes(id) ? get().connectedIds : [...get().connectedIds, id];
        set({ connectedIds, activeAccountId: id, screen: { name: "home" }, stack: [] });
      },
      disconnect: (id) => {
        const connectedIds = get().connectedIds.filter((item) => item !== id);
        const activeAccountId = get().activeAccountId === id ? (connectedIds[0] ?? null) : get().activeAccountId;
        set({
          connectedIds,
          activeAccountId,
          screen: activeAccountId ? get().screen : { name: "welcome" },
          stack: activeAccountId ? get().stack : [],
        });
      },
      switchAccount: (id) => {
        if (!get().connectedIds.includes(id)) return;
        set({ activeAccountId: id });
      },
      openScreen: (screen) => set({ screen, stack: [] }),
      pushScreen: (screen) => {
        const current = get().screen;
        set({ stack: [...get().stack, current].slice(-24), screen });
      },
      back: () => {
        const stack = get().stack;
        if (stack.length === 0) {
          set({ screen: get().activeAccountId ? { name: "home" } : { name: "welcome" } });
          return;
        }
        const screen = stack[stack.length - 1] ?? { name: "home" as const };
        set({ stack: stack.slice(0, -1), screen });
      },
      like: (postId) => {
        const me = get().activeAccountId;
        if (!me) return;
        const post = get().posts.find((item) => item.id === postId);
        if (!post) return;
        const adding = !post.likeIds.includes(me);
        const notices = get().notices;
        set({
          posts: get().posts.map((item) =>
            item.id === postId ? { ...item, likeIds: toggleId(item.likeIds, me) } : item,
          ),
          notices:
            adding && post.authorId !== me
              ? [
                  {
                    id: makeId("n"),
                    accountId: post.authorId,
                    kind: "like",
                    actorId: me,
                    postId,
                    createdAt: Date.now(),
                    read: false,
                  },
                  ...notices,
                ]
              : notices,
        });
      },
      repost: (postId) => {
        const me = get().activeAccountId;
        if (!me) return;
        const post = get().posts.find((item) => item.id === postId);
        if (!post) return;
        const adding = !post.repostIds.includes(me);
        set({
          posts: get().posts.map((item) =>
            item.id === postId ? { ...item, repostIds: toggleId(item.repostIds, me) } : item,
          ),
          notices:
            adding && post.authorId !== me
              ? [
                  {
                    id: makeId("n"),
                    accountId: post.authorId,
                    kind: "repost",
                    actorId: me,
                    postId,
                    createdAt: Date.now(),
                    read: false,
                  },
                  ...get().notices,
                ]
              : get().notices,
        });
      },
      bookmark: (postId) => {
        const me = get().activeAccountId;
        if (!me) return;
        set({
          posts: get().posts.map((item) =>
            item.id === postId ? { ...item, bookmarkIds: toggleId(item.bookmarkIds, me) } : item,
          ),
        });
      },
      follow: (accountId) => {
        const me = get().activeAccountId;
        if (!me || me === accountId) return;
        const mine = get().accounts.find((account) => account.id === me);
        if (!mine) return;
        const adding = !mine.followingIds.includes(accountId);
        set({
          accounts: get().accounts.map((account) => {
            if (account.id === me) return { ...account, followingIds: toggleId(account.followingIds, accountId) };
            if (account.id === accountId) {
              return { ...account, followers: Math.max(0, account.followers + (adding ? 1 : -1)) };
            }
            return account;
          }),
          notices: adding
            ? [
                {
                  id: makeId("n"),
                  accountId,
                  kind: "follow" as const,
                  actorId: me,
                  createdAt: Date.now(),
                  read: false,
                },
                ...get().notices,
              ]
            : get().notices,
        });
      },
      publish: (text, media) => get().publishChain([text], media),
      publishChain: (parts, media) => {
        const me = get().activeAccountId;
        if (!me) return { ok: false, error: "Connect an account first." };
        const texts = parts.map((part) => part.trim()).filter(Boolean);
        if (!texts.length) return { ok: false, error: "Write something first." };
        if (texts.length > 5) return { ok: false, error: "A chain stops at five posts." };
        if (texts.some((text) => [...text].length > CHAR_LIMIT)) {
          return { ok: false, error: "One part is over 280 characters." };
        }
        const recent = get().posts.filter((post) => post.authorId === me && !post.removed && Date.now() - post.createdAt < 60_000);
        if (recent.length + texts.length > 5) return { ok: false, error: "Rate limit. Wait a minute before another post." };
        const screen = get().screen;
        const replyToId = screen.name === "compose" ? screen.replyToId : undefined;
        const quoteId = screen.name === "compose" ? screen.quoteId : undefined;
        const created: Post[] = texts.map((text, index) => ({
          id: makeId("p"),
          authorId: me,
          text,
          createdAt: Date.now() + index,
          replyToId: index === 0 ? replyToId : undefined,
          quoteId: index === 0 ? quoteId : undefined,
          media: index === 0 ? media : undefined,
          likeIds: [],
          repostIds: [],
          bookmarkIds: [],
        }));
        for (let index = 1; index < created.length; index += 1) {
          const prev = created[index - 1];
          const current = created[index];
          if (prev && current) current.replyToId = prev.id;
        }
        const parent = replyToId ? get().posts.find((item) => item.id === replyToId) : undefined;
        const root = created[0];
        set({
          posts: [...created.slice().reverse(), ...get().posts],
          drafts: { ...get().drafts, [me]: "" },
          screen: root ? { name: "thread", id: root.id } : get().screen,
          notices:
            parent && parent.authorId !== me
              ? [
                  {
                    id: makeId("n"),
                    accountId: parent.authorId,
                    kind: "reply" as const,
                    actorId: me,
                    postId: parent.id,
                    createdAt: Date.now(),
                    read: false,
                  },
                  ...get().notices,
                ]
              : get().notices,
        });
        return { ok: true };
      },
      removePost: (postId) => {
        const me = get().activeAccountId;
        const post = get().posts.find((item) => item.id === postId);
        if (!me || !post || post.authorId !== me || post.removed) return;
        const scope = scopeOf(get().scopes, me);
        set({
          posts: get().posts.map((item) =>
            item.id === postId ? { ...item, removed: true, text: "", media: undefined, quoteId: undefined } : item,
          ),
          scopes:
            scope.pinnedPostId === postId
              ? { ...get().scopes, [me]: { ...scope, pinnedPostId: null } }
              : get().scopes,
        });
      },
      toggleMute: (accountId) => {
        const me = get().activeAccountId;
        if (!me || me === accountId) return;
        const scope = scopeOf(get().scopes, me);
        if (scope.blockedIds.includes(accountId)) return;
        set({
          scopes: { ...get().scopes, [me]: { ...scope, mutedIds: toggleId(scope.mutedIds, accountId) } },
        });
      },
      toggleBlock: (accountId) => {
        const me = get().activeAccountId;
        if (!me || me === accountId) return;
        const scope = scopeOf(get().scopes, me);
        const adding = !scope.blockedIds.includes(accountId);
        const blockedIds = adding ? [...scope.blockedIds, accountId] : scope.blockedIds.filter((id) => id !== accountId);
        const mutedIds = scope.mutedIds.filter((id) => id !== accountId);
        const mine = get().accounts.find((account) => account.id === me);
        const them = get().accounts.find((account) => account.id === accountId);
        const wasFollowing = mine?.followingIds.includes(accountId) ?? false;
        const followsMe = them?.followingIds.includes(me) ?? false;
        set({
          scopes: { ...get().scopes, [me]: { ...scope, blockedIds, mutedIds } },
          accounts: adding
            ? get().accounts.map((account) => {
                if (account.id === me) {
                  return {
                    ...account,
                    followingIds: account.followingIds.filter((id) => id !== accountId),
                    followers: Math.max(0, account.followers - (followsMe ? 1 : 0)),
                  };
                }
                if (account.id === accountId) {
                  return {
                    ...account,
                    followingIds: account.followingIds.filter((id) => id !== me),
                    followers: Math.max(0, account.followers - (wasFollowing ? 1 : 0)),
                  };
                }
                return account;
              })
            : get().accounts,
        });
      },
      pinPost: (postId) => {
        const me = get().activeAccountId;
        if (!me) return;
        const post = get().posts.find((item) => item.id === postId);
        if (!post || post.authorId !== me || post.removed) return;
        const scope = scopeOf(get().scopes, me);
        set({
          scopes: {
            ...get().scopes,
            [me]: { ...scope, pinnedPostId: scope.pinnedPostId === postId ? null : postId },
          },
        });
      },
      toggleListMember: (listId, memberId) => {
        const me = get().activeAccountId;
        if (!me || memberId === me) return;
        set({
          lists: get().lists.map((list) => {
            if (list.id !== listId || list.ownerId !== me) return list;
            return { ...list, memberIds: toggleId(list.memberIds, memberId) };
          }),
        });
      },
      setDraft: (text) => {
        const me = get().activeAccountId;
        if (!me) return;
        set({ drafts: { ...get().drafts, [me]: text } });
      },
      clearDrafts: () => {
        const me = get().activeAccountId;
        if (!me) return;
        set({ drafts: { ...get().drafts, [me]: "" } });
      },
      markAllRead: () => {
        const me = get().activeAccountId;
        if (!me) return;
        set({
          notices: get().notices.map((notice) => (notice.accountId === me ? { ...notice, read: true } : notice)),
        });
      },
      rememberSearch: (query) => {
        const me = get().activeAccountId;
        const q = query.trim();
        if (!me || !q) return;
        const prev = get().searches[me] ?? [];
        const next = [q, ...prev.filter((item) => item.toLowerCase() !== q.toLowerCase())].slice(0, 8);
        set({ searches: { ...get().searches, [me]: next } });
      },
      clearSearches: () => {
        const me = get().activeAccountId;
        if (!me) return;
        set({ searches: { ...get().searches, [me]: [] } });
      },
      patchTheme: (patch) => set({ theme: { ...get().theme, ...patch } }),
      patchNav: (patch) => set({ nav: { ...get().nav, ...patch } }),
      setNavDraft: (navDraft) => set({ navDraft }),
      applyNavDraft: () => {
        const draft = get().navDraft;
        if (!draft) return;
        set({ nav: draft, navDraft: null });
      },
      moveNav: (key, dir) => {
        const order = [...get().nav.order];
        const index = order.indexOf(key);
        const next = index + dir;
        if (index < 0 || next < 0 || next >= order.length) return;
        const swap = order[next];
        if (!swap) return;
        order[next] = key;
        order[index] = swap;
        set({ nav: { ...get().nav, order } });
      },
      toggleNavKey: (key) => {
        const hidden = get().nav.hidden;
        set({
          nav: {
            ...get().nav,
            hidden: hidden.includes(key) ? hidden.filter((item) => item !== key) : [...hidden, key],
          },
        });
      },
      patchSmart: (patch) => set({ smart: { ...get().smart, ...patch } }),
      patchPrivacy: (patch) => set({ privacy: { ...get().privacy, ...patch } }),
      patchLabs: (patch) => set({ labs: { ...get().labs, ...patch } }),
      patchFluidity: (patch) => set({ fluidity: { ...get().fluidity, ...patch, matchPhone: false } }),
      matchPhone: () => set({ fluidity: recommend(readDevice()) }),
      applyPack: (theme, nav, labs) =>
        set({
          theme: { ...get().theme, ...theme },
          nav: { ...get().nav, ...nav },
          labs: { ...get().labs, ...labs },
          navDraft: null,
        }),
      saveProfile: (name) => {
        const trimmed = name.trim();
        if (!trimmed) return;
        const profile: ExperienceProfile = {
          id: makeId("exp"),
          name: trimmed,
          theme: get().theme,
          nav: get().nav,
          labs: get().labs,
        };
        set({ profiles: [...get().profiles, profile] });
      },
      applyProfile: (id) => {
        const profile = get().profiles.find((item) => item.id === id);
        if (!profile) return;
        set({ theme: profile.theme, nav: profile.nav, labs: profile.labs ? { ...defaultLabs, ...profile.labs } : get().labs, navDraft: null });
      },
      deleteProfile: (id) => set({ profiles: get().profiles.filter((item) => item.id !== id) }),
      resetAppearance: () => set({ theme: { ...defaultTheme }, nav: { ...defaultNav }, labs: { ...defaultLabs }, navDraft: null }),
      addList: (name) => {
        const me = get().activeAccountId;
        const trimmed = name.trim();
        if (!me || !trimmed) return;
        const list: NList = { id: makeId("list"), ownerId: me, name: trimmed, description: "", memberIds: [] };
        set({ lists: [list, ...get().lists] });
      },
      importBundle: (data) => {
        if (!data || typeof data !== "object") return false;
        const bundle = data as Partial<{
          theme: ThemePrefs;
          nav: NavPrefs;
          privacy: PrivacyPrefs;
          smart: SmartPrefs;
          labs: LabsPrefs;
        }>;
        if (!bundle.theme || !bundle.nav) return false;
        set({
          theme: { ...defaultTheme, ...bundle.theme },
          nav: { ...defaultNav, ...bundle.nav },
          privacy: { ...defaultPrivacy, ...(bundle.privacy ?? {}) },
          smart: { ...defaultSmart, ...(bundle.smart ?? {}) },
          labs: { ...defaultLabs, ...(bundle.labs ?? {}) },
          navDraft: null,
        });
        return true;
      },
      addDownload: (job) => set({ downloads: [job, ...get().downloads].slice(0, 40) }),
      patchDownload: (id, patch) =>
        set({ downloads: get().downloads.map((item) => (item.id === id ? { ...item, ...patch } : item)) }),
      retryDownload: (id) =>
        set({ downloads: get().downloads.map((item) => (item.id === id ? { ...item, status: "queued", error: undefined } : item)) }),
      removeDownload: (id) => set({ downloads: get().downloads.filter((item) => item.id !== id) }),
      clearDownloads: () => set({ downloads: get().downloads.filter((item) => item.status === "queued" || item.status === "preparing") }),
      setXConfig: (patch) => set({ xConfig: { ...get().xConfig, ...patch } }),
      finishSignIn: (session) =>
        set({
          xSession: session,
          accounts: [
            {
              id: session.userId,
              handle: session.handle,
              name: session.name,
              bio: "",
              location: "",
              joined: "",
              followers: 0,
              followingIds: [],
              portrait: session.portrait,
            },
          ],
          connectedIds: [session.userId],
          activeAccountId: session.userId,
          screen: { name: "home" },
          stack: [],
        }),
      setLiveFeed: (accounts, posts) => set({ accounts, posts }),
      signOut: () =>
        set({
          xSession: null,
          accounts: [],
          posts: [],
          connectedIds: [],
          activeAccountId: null,
          screen: { name: "welcome" },
          stack: [],
        }),
    }),
    {
      name: "nexly-v5",
      storage: createJSONStorage(() => safeStorage),
      partialize: (state) => ({
        connectedIds: state.connectedIds,
        activeAccountId: state.activeAccountId,
        accounts: state.accounts,
        posts: state.posts,
        notices: state.notices,
        lists: state.lists,
        theme: state.theme,
        nav: state.nav,
        drafts: state.drafts,
        searches: state.searches,
        scopes: state.scopes,
        profiles: state.profiles,
        smart: state.smart,
        privacy: state.privacy,
        labs: state.labs,
        fluidity: state.fluidity,
        downloads: state.downloads,
        xConfig: state.xConfig,
        xSession: state.xSession,
        screen: state.screen,
        stack: state.stack,
      }),
      merge: (persisted, current) => {
        const saved = (persisted ?? {}) as Partial<Data>;
        return {
          ...current,
          ...saved,
          theme: { ...defaultTheme, ...(saved.theme ?? {}) },
          nav: { ...defaultNav, ...(saved.nav ?? {}) },
          smart: { ...defaultSmart, ...(saved.smart ?? {}) },
          privacy: { ...defaultPrivacy, ...(saved.privacy ?? {}) },
          labs: { ...defaultLabs, ...(saved.labs ?? {}) },
          fluidity: { ...defaultFluidity, ...(saved.fluidity ?? {}) },
          downloads: saved.downloads ?? [],
          xConfig: { ...emptyConfig, ...(saved.xConfig ?? {}) },
          xSession: saved.xSession ?? null,
          scopes: saved.scopes ?? current.scopes,
        };
      },
    },
  ),
);

export function bundleSnapshot(state: NexlyState) {
  return {
    theme: state.theme,
    nav: state.nav,
    privacy: state.privacy,
    smart: state.smart,
    labs: state.labs,
  };
}
