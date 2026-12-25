import { emptyScope, type Account, type Post, type Scope, type SmartPrefs } from "@/lib/nexly/types";

export type HomeItem = { post: Post; viaName?: string };

type HomeSource = {
  activeAccountId: string | null;
  accounts: Account[];
  posts: Post[];
  smart: SmartPrefs;
  scopes: Record<string, Scope>;
};

export function scopeFor(scopes: Record<string, Scope> | undefined, id: string | null | undefined): Scope {
  if (!scopes || !id) return emptyScope;
  return scopes[id] ?? emptyScope;
}

function hitsMuteWord(text: string, words: string[]) {
  const hay = text.toLowerCase();
  return words.some((word) => {
    const needle = word.trim().toLowerCase();
    return needle.length > 1 && hay.includes(needle);
  });
}

export function isVisible(post: Post, scope: Scope, smart: SmartPrefs) {
  if (post.removed) return false;
  if (scope.mutedIds.includes(post.authorId) || scope.blockedIds.includes(post.authorId)) return false;
  if (hitsMuteWord(post.text, smart.muteWords)) return false;
  if (smart.mediaOnly && !(post.media && post.media.length > 0)) return false;
  return true;
}

export function accountById(accounts: Account[], id: string | undefined | null) {
  if (!id) return null;
  return accounts.find((account) => account.id === id) ?? null;
}

export function accountByHandle(accounts: Account[], handle: string) {
  const key = handle.replace(/^@/, "").toLowerCase();
  return accounts.find((account) => account.handle.toLowerCase() === key) ?? null;
}

export function selectHome(state: HomeSource): HomeItem[] {
  const me = accountById(state.accounts, state.activeAccountId);
  if (!me) return [];
  const scope = scopeFor(state.scopes, me.id);
  const allow = new Set([me.id, ...me.followingIds]);
  const ordered = [...state.posts].sort((a, b) => b.createdAt - a.createdAt);
  const items: HomeItem[] = [];
  const seen = new Set<string>();
  for (const post of ordered) {
    if (post.replyToId || !isVisible(post, scope, state.smart)) continue;
    if (allow.has(post.authorId)) {
      items.push({ post });
      seen.add(post.id);
    }
  }
  if (!state.smart.hideReposts) {
    for (const post of ordered) {
      if (post.replyToId || seen.has(post.id) || !isVisible(post, scope, state.smart)) continue;
      const viaId = post.repostIds.find((id) => allow.has(id) && id !== post.authorId);
      if (!viaId) continue;
      items.push({ post, viaName: accountById(state.accounts, viaId)?.name });
    }
  }
  return items.sort((a, b) => b.post.createdAt - a.post.createdAt);
}

export function buildThread(posts: Post[], id: string) {
  const focus = posts.find((post) => post.id === id);
  if (!focus) return null;
  const ancestors: Post[] = [];
  let cursor = focus;
  const guard = new Set<string>();
  while (cursor.replyToId && !guard.has(cursor.id)) {
    guard.add(cursor.id);
    const parent = posts.find((post) => post.id === cursor.replyToId);
    if (!parent) break;
    ancestors.unshift(parent);
    cursor = parent;
  }
  const replies = posts
    .filter((post) => post.replyToId === focus.id)
    .sort((a, b) => a.createdAt - b.createdAt);
  return { ancestors, focus, replies };
}

export function replyCount(posts: Post[], id: string) {
  return posts.filter((post) => post.replyToId === id).length;
}

export function selectTopics(posts: Post[]) {
  const counts = new Map<string, number>();
  for (const post of posts) {
    const tags = post.text.match(/#([\p{L}\p{N}_]+)/gu) ?? [];
    for (const tag of tags) {
      const key = tag.slice(1).toLowerCase();
      counts.set(key, (counts.get(key) ?? 0) + 1);
    }
  }
  if (counts.size === 0) {
    return [
      { tag: "clients", count: 4 },
      { tag: "motion", count: 3 },
      { tag: "folds", count: 2 },
    ];
  }
  return [...counts.entries()]
    .map(([tag, count]) => ({ tag, count }))
    .sort((a, b) => b.count - a.count)
    .slice(0, 6);
}
