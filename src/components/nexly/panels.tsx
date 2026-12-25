import { useMemo, useState } from "react";
import { Avatar, EmptyState } from "@/components/nexly/identity";
import { PostCard } from "@/components/nexly/post-card";
import { accountById, scopeFor } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";
import { relTime } from "@/lib/nexly/format";
import type { Account } from "@/lib/nexly/types";

const NOTICE: Record<string, string> = {
  like: "liked your post",
  repost: "reposted you",
  reply: "replied to you",
  follow: "followed you",
};

export function NotificationsView() {
  const allNotices = useNexly((state) => state.notices);
  const activeId = useNexly((state) => state.activeAccountId);
  const notices = useMemo(
    () => allNotices.filter((notice) => notice.accountId === activeId),
    [allNotices, activeId],
  );
  const accounts = useNexly((state) => state.accounts);
  const markAllRead = useNexly((state) => state.markAllRead);
  const pushScreen = useNexly((state) => state.pushScreen);
  return (
    <div>
      <div className="flex justify-end px-4">
        <button type="button" className="min-h-11 text-sm text-muted" onClick={markAllRead}>
          Mark read
        </button>
      </div>
      {notices.length === 0 ? (
        <EmptyState title="Quiet" detail="Notifications for this account will show here. Other accounts keep theirs." />
      ) : (
        <ul>
          {notices
            .slice()
            .sort((a, b) => b.createdAt - a.createdAt)
            .map((notice) => {
              const actor = accountById(accounts, notice.actorId);
              return (
                <li key={notice.id}>
                  <button
                    type="button"
                    onClick={() => {
                      if (notice.postId) pushScreen({ name: "thread", id: notice.postId });
                      else if (actor) pushScreen({ name: "profile", handle: actor.handle });
                    }}
                    className="flex min-h-16 w-full items-start gap-3 border-b border-line px-4 py-3 text-left"
                  >
                    {actor ? <Avatar account={actor} className="size-9 text-xs" /> : null}
                    <span className="min-w-0 flex-1">
                      <span className="flex items-start gap-2">
                        {notice.read ? null : <span aria-hidden="true" className="mt-2 size-1.5 shrink-0 rounded-full bg-fg" />}
                        <span className={notice.read ? "text-muted" : "font-medium"}>
                          {actor?.name ?? "Someone"} {NOTICE[notice.kind]}
                        </span>
                      </span>
                      <span className="mt-1 block text-xs text-subtle">{relTime(notice.createdAt)}</span>
                    </span>
                  </button>
                </li>
              );
            })}
        </ul>
      )}
      <p className="px-4 py-4 text-xs leading-relaxed text-subtle">
        Push delivery like the official app is not available on the public client API. These are events stored with the account.
      </p>
    </div>
  );
}

export function BookmarksView() {
  const allPosts = useNexly((state) => state.posts);
  const activeId = useNexly((state) => state.activeAccountId);
  const posts = useMemo(
    () => allPosts.filter((post) => activeId && post.bookmarkIds.includes(activeId) && !post.removed),
    [allPosts, activeId],
  );
  if (posts.length === 0) {
    return <EmptyState title="No bookmarks" detail="Saved posts belong to the active account. Switch accounts and this list changes." />;
  }
  return (
    <div>
      {posts.map((post) => (
        <PostCard key={post.id} post={post} />
      ))}
    </div>
  );
}

export function ListsView() {
  const allLists = useNexly((state) => state.lists);
  const activeId = useNexly((state) => state.activeAccountId);
  const lists = useMemo(() => allLists.filter((list) => list.ownerId === activeId), [allLists, activeId]);
  const addList = useNexly((state) => state.addList);
  const pushScreen = useNexly((state) => state.pushScreen);
  const [name, setName] = useState("");
  return (
    <div className="px-4 py-3">
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          addList(name);
          setName("");
        }}
      >
        <input
          value={name}
          onChange={(event) => setName(event.target.value)}
          placeholder="New list"
          className="min-h-11 min-w-0 flex-1 rounded-xl border border-line bg-surface px-3"
        />
        <button type="submit" className="min-h-11 rounded-xl bg-fg px-4 text-sm font-medium text-bg">
          Add
        </button>
      </form>
      {lists.length === 0 ? (
        <EmptyState title="No lists" detail="Lists you create stay with this account." />
      ) : (
        <ul className="mt-3">
          {lists.map((list) => (
            <li key={list.id}>
              <button
                type="button"
                onClick={() => pushScreen({ name: "list", id: list.id })}
                className="flex min-h-16 w-full flex-col justify-center border-b border-line text-left"
              >
                <span className="font-medium">{list.name}</span>
                <span className="text-sm text-muted">{list.description || `${list.memberIds.length} members`}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function MemberRow({
  account,
  label,
  onOpen,
  onToggle,
}: {
  account: Account;
  label: string;
  onOpen: () => void;
  onToggle: () => void;
}) {
  return (
    <li className="flex items-center gap-3 border-b border-line px-4">
      <button type="button" onClick={onOpen} className="flex min-h-11 min-w-0 flex-1 items-center gap-3 text-left">
        <Avatar account={account} className="size-9" />
        <span className="truncate font-medium">{account.name}</span>
      </button>
      <button type="button" onClick={onToggle} className="min-h-11 shrink-0 px-1 text-sm text-muted">
        {label}
      </button>
    </li>
  );
}

export function ListDetail({ id }: { id: string }) {
  const list = useNexly((state) => state.lists.find((item) => item.id === id) ?? null);
  const activeId = useNexly((state) => state.activeAccountId);
  const accounts = useNexly((state) => state.accounts);
  const posts = useNexly((state) => state.posts);
  const scopes = useNexly((state) => state.scopes);
  const toggleListMember = useNexly((state) => state.toggleListMember);
  const pushScreen = useNexly((state) => state.pushScreen);
  if (!list || list.ownerId !== activeId) {
    return <EmptyState title="Wrong account" detail="This list belongs to another account. Switch back to open it." />;
  }
  const blocked = new Set(scopeFor(scopes, activeId).blockedIds);
  const members = list.memberIds
    .map((memberId) => accountById(accounts, memberId))
    .filter((account): account is Account => account !== null && account.id !== list.ownerId);
  const addable = accounts.filter((account) => account.id !== list.ownerId && !list.memberIds.includes(account.id));
  const memberPosts = posts.filter(
    (post) => !post.replyToId && !post.removed && list.memberIds.includes(post.authorId) && !blocked.has(post.authorId),
  );
  return (
    <div>
      <div className="px-4 py-4">
        <h2 className="font-display text-2xl font-semibold">{list.name}</h2>
        {list.description ? <p className="mt-1 text-sm text-muted">{list.description}</p> : null}
      </div>
      {members.length > 0 ? (
        <ul>
          {members.map((account) => (
            <MemberRow
              key={account.id}
              account={account}
              label="Remove"
              onOpen={() => pushScreen({ name: "profile", handle: account.handle })}
              onToggle={() => toggleListMember(list.id, account.id)}
            />
          ))}
        </ul>
      ) : null}
      {addable.length > 0 ? (
        <>
          <p className="px-4 pt-4 text-sm font-medium text-muted">Add</p>
          <ul>
            {addable.map((account) => (
              <MemberRow
                key={account.id}
                account={account}
                label="Add"
                onOpen={() => pushScreen({ name: "profile", handle: account.handle })}
                onToggle={() => toggleListMember(list.id, account.id)}
              />
            ))}
          </ul>
        </>
      ) : null}
      {memberPosts.map((post) => (
        <PostCard key={post.id} post={post} />
      ))}
    </div>
  );
}
