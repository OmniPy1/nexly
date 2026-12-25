import { useEffect, useMemo, useState } from "react";
import { Avatar, EmptyState } from "@/components/nexly/identity";
import { PostCard } from "@/components/nexly/post-card";
import { accountById, scopeFor, selectHome } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";
import type { Account, Post, SmartPrefs } from "@/lib/nexly/types";
import { xApi } from "@/lib/nexly/x-auth";

function filterLine(smart: SmartPrefs) {
  const parts: string[] = [];
  if (smart.mediaOnly) parts.push("Media only");
  if (smart.hideReposts) parts.push("Reposts hidden");
  if (smart.muteWords.length) parts.push(`Muted words: ${smart.muteWords.join(", ")}`);
  return parts.join(" · ");
}

function Stories() {
  const accounts = useNexly((state) => state.accounts);
  const activeId = useNexly((state) => state.activeAccountId);
  const pushScreen = useNexly((state) => state.pushScreen);
  const me = accountById(accounts, activeId);
  const people = (me?.followingIds ?? [])
    .map((id) => accountById(accounts, id))
    .filter((account) => account !== null);
  if (people.length === 0) return null;
  return (
    <div className="flex gap-4 overflow-x-auto px-4 py-3">
      {people.map((account) => (
        <button
          key={account.id}
          type="button"
          onClick={() => pushScreen({ name: "profile", handle: account.handle })}
          className="flex w-16 shrink-0 flex-col items-center gap-1"
        >
          <span className="rounded-full p-0.5 ring-1 ring-accent">
            <Avatar account={account} className="size-14" />
          </span>
          <span className="w-full truncate text-center text-xs text-muted">{account.name.split(" ")[0]}</span>
        </button>
      ))}
    </div>
  );
}

export function Feed() {
  const posts = useNexly((state) => state.posts);
  const accounts = useNexly((state) => state.accounts);
  const activeAccountId = useNexly((state) => state.activeAccountId);
  const scopes = useNexly((state) => state.scopes);
  const smart = useNexly((state) => state.smart);
  const labs = useNexly((state) => state.labs);
  const session = useNexly((state) => state.xSession);
  const setLiveFeed = useNexly((state) => state.setLiveFeed);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!session) return;
    let stop = false;
    setLoading(true);
    xApi<{
      data?: { id: string; text: string; author_id?: string; created_at?: string }[];
      includes?: { users?: { id: string; name: string; username: string; profile_image_url?: string }[] };
    }>(
      session.accessToken,
      `/2/users/${session.userId}/timelines/reverse_chronological?max_results=20&tweet.fields=created_at,author_id&expansions=author_id&user.fields=name,username,profile_image_url`,
    )
      .then((result) => {
        if (stop) return;
        const users = result.includes?.users ?? [];
        setLiveFeed(
          [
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
            ...users
              .filter((user) => user.id !== session.userId)
              .map((user) => ({
                id: user.id,
                handle: user.username,
                name: user.name,
                bio: "",
                location: "",
                joined: "",
                followers: 0,
                followingIds: [],
                portrait: user.profile_image_url,
              })),
          ],
          (result.data ?? []).map((tweet) => ({
            id: tweet.id,
            authorId: tweet.author_id ?? session.userId,
            text: tweet.text,
            createdAt: tweet.created_at ? Date.parse(tweet.created_at) : Date.now(),
            likeIds: [],
            repostIds: [],
            bookmarkIds: [],
          })),
        );
        setError(null);
      })
      .catch((caught: unknown) => {
        if (!stop) setError(caught instanceof Error ? caught.message : "Could not load the timeline");
      })
      .finally(() => {
        if (!stop) setLoading(false);
      });
    return () => {
      stop = true;
    };
  }, [session, setLiveFeed]);

  const items = useMemo(
    () => selectHome({ posts, accounts, activeAccountId, smart, scopes }),
    [posts, accounts, activeAccountId, smart, scopes],
  );
  const account = accounts.find((item) => item.id === activeAccountId) ?? null;
  const openScreen = useNexly((state) => state.openScreen);
  const patchSmart = useNexly((state) => state.patchSmart);
  const pinnedId = scopeFor(scopes, activeAccountId).pinnedPostId;
  const filtering = smart.mediaOnly || smart.hideReposts || smart.muteWords.length > 0;

  return (
    <div>
      {labs.stories ? <Stories /> : null}
      <div className="flex items-end justify-between px-4 pb-2 pt-1">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">Following</h2>
          {account ? <p className="text-xs text-muted">@{account.handle}</p> : null}
        </div>
        {labs.showForYou ? (
          <button type="button" className="min-h-11 text-sm text-muted" onClick={() => openScreen({ name: "foryou" })}>
            For you
          </button>
        ) : null}
      </div>
      {loading ? <p className="px-4 py-3 text-sm text-muted">Loading your timeline.</p> : null}
      {error ? <p className="px-4 py-3 text-sm text-danger">{error}</p> : null}
      {filtering ? (
        <div className="flex items-center justify-between gap-3 px-4">
          <p className="min-w-0 text-xs leading-relaxed text-muted">{filterLine(smart)}</p>
          <button
            type="button"
            className="min-h-11 shrink-0 text-sm text-muted"
            onClick={() => patchSmart({ mediaOnly: false, hideReposts: false, muteWords: [] })}
          >
            Clear
          </button>
        </div>
      ) : null}
      {items.length === 0 && !loading ? (
        <EmptyState title="Nothing yet" detail="Your Following timeline will show here after X returns it." />
      ) : (
        items.map((item) => (
          <PostCard key={`${item.viaName ?? "own"}-${item.post.id}`} post={item.post} viaName={item.viaName} pinned={item.post.id === pinnedId} />
        ))
      )}
    </div>
  );
}

export function ForYouNotice() {
  return (
    <div className="px-5 py-10">
      <p className="text-xs font-medium tracking-wide text-muted uppercase">Unavailable</p>
      <h2 className="mt-2 font-display text-2xl font-semibold tracking-tight">For You</h2>
      <p className="mt-3 max-w-[38ch] text-sm leading-relaxed text-muted">
        The algorithmic For You feed is not part of the official client API. Nexly will not invent one.
      </p>
    </div>
  );
}
