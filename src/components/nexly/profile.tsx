import { useState } from "react";
import { DownloadOptions } from "@/components/nexly/downloads";
import { Avatar, EmptyState, Mark } from "@/components/nexly/identity";
import { PostCard } from "@/components/nexly/post-card";
import { cn } from "@/lib/cn";
import { accountByHandle, scopeFor } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";
import type { Post } from "@/lib/nexly/types";

type Tab = "posts" | "replies" | "media";

export function ProfileView({ handle }: { handle: string }) {
  const accounts = useNexly((state) => state.accounts);
  const posts = useNexly((state) => state.posts);
  const scopes = useNexly((state) => state.scopes);
  const activeId = useNexly((state) => state.activeAccountId);
  const follow = useNexly((state) => state.follow);
  const toggleMute = useNexly((state) => state.toggleMute);
  const toggleBlock = useNexly((state) => state.toggleBlock);
  const [tab, setTab] = useState<Tab>("posts");
  const account = accountByHandle(accounts, handle);
  if (!account) return <EmptyState title="No such account" detail="That handle is not in the rooms loaded on this device." />;

  const mine = accounts.find((item) => item.id === activeId);
  const mineScope = scopeFor(scopes, activeId);
  const profileScope = scopeFor(scopes, account.id);
  const following = mine?.followingIds.includes(account.id) ?? false;
  const blocked = mineScope.blockedIds.includes(account.id);
  const muted = mineScope.mutedIds.includes(account.id);
  const self = account.id === activeId;
  const pinLive = posts.some(
    (post) => post.id === profileScope.pinnedPostId && post.authorId === account.id && !post.removed,
  );
  const authored = posts
    .filter((post) => post.authorId === account.id && !post.removed)
    .sort((a, b) => b.createdAt - a.createdAt);
  const visible =
    tab === "replies"
      ? authored.filter((post) => post.replyToId)
      : tab === "media"
        ? authored.filter((post) => post.media && post.media.length > 0)
        : authored.filter((post) => !post.replyToId);
  const pinned: Post | null =
    tab === "posts" ? (visible.find((post) => post.id === profileScope.pinnedPostId) ?? null) : null;
  const pinnedId = pinned?.id;
  const list = pinnedId ? visible.filter((post) => post.id !== pinnedId) : visible;

  return (
    <div>
      <div className="relative h-48 overflow-hidden bg-surface">
        {account.portrait ? (
          <img src={account.portrait} alt="" className="size-full object-cover" />
        ) : (
          <Mark className="absolute right-4 bottom-4 size-8 text-fg/30" />
        )}
      </div>
      <div className="px-4">
        <div className="-mt-6 flex items-end justify-between gap-3">
          <Avatar account={account} className="size-16 text-base" />
          {self ? (
            <span className="mb-1 text-sm text-muted">This room</span>
          ) : blocked ? (
            <div className="mb-1 flex items-center gap-3">
              <span className="text-sm text-muted">Blocked</span>
              <button
                type="button"
                onClick={() => toggleBlock(account.id)}
                className="min-h-11 rounded-xl bg-fg px-4 text-sm font-medium text-bg"
              >
                Unblock
              </button>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => follow(account.id)}
              className="mb-1 min-h-11 rounded-full bg-accent px-4 text-sm font-medium text-accent-fg"
            >
              {following ? "Following" : "Follow"}
            </button>
          )}
        </div>
        <h2 className="mt-3 font-display text-2xl font-semibold tracking-tight">{account.name}</h2>
        <p className="text-sm text-muted">@{account.handle}</p>
        <p className="mt-3 max-w-[42ch] leading-relaxed">{account.bio}</p>
        {account.portrait ? (
          <DownloadOptions title={account.name} kicker="Portrait" src={account.portrait} />
        ) : null}
        <p className="mt-2 text-sm text-muted">
          {account.location} · Joined {account.joined}
        </p>
        <p className="mt-3 text-sm">
          <span className="font-semibold">{account.followingIds.length}</span> <span className="text-muted">Following</span>
          <span className="mx-3 font-semibold">{account.followers.toLocaleString()}</span>
          <span className="text-muted">Followers</span>
        </p>
        {!self && !blocked ? (
          <div className="-ml-3 mt-1 flex">
            <button type="button" onClick={() => toggleMute(account.id)} className="min-h-11 px-3 text-sm text-muted">
              {muted ? "Unmute" : "Mute"}
            </button>
            <button type="button" onClick={() => toggleBlock(account.id)} className="min-h-11 px-3 text-sm text-muted">
              Block
            </button>
          </div>
        ) : null}
        {!self && !blocked && muted ? (
          <p className="text-xs text-subtle">Muting hides them from your home.</p>
        ) : null}
        {!self && blocked ? (
          <p className="mt-3 text-xs leading-relaxed text-subtle">
            Blocked accounts leave your Following and do not come back when you unblock.
          </p>
        ) : null}
        {self && pinLive ? <p className="mt-3 text-xs text-subtle">Pinned posts stay on this profile only.</p> : null}
      </div>
      <div className="mt-4 flex border-b border-line px-2">
        {(
          [
            ["posts", "Posts"],
            ["replies", "Replies"],
            ["media", "Media"],
          ] as const
        ).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={cn("min-h-11 flex-1 text-sm", tab === key ? "font-semibold text-fg" : "text-muted")}
          >
            {label}
          </button>
        ))}
      </div>
      {!pinned && list.length === 0 ? (
        <EmptyState title="Empty" detail="Nothing in this tab for this account." />
      ) : (
        <>
          {pinned ? <PostCard key={pinned.id} post={pinned} pinned /> : null}
          {list.map((post) => (
            <PostCard key={post.id} post={post} />
          ))}
        </>
      )}
    </div>
  );
}
