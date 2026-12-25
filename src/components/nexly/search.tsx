import { useMemo, useState } from "react";
import { PostCard } from "@/components/nexly/post-card";
import { Avatar, EmptyState } from "@/components/nexly/identity";
import { scopeFor, selectTopics } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";

const emptyQueries: string[] = [];

export function SearchView() {
  const posts = useNexly((state) => state.posts);
  const accounts = useNexly((state) => state.accounts);
  const scopes = useNexly((state) => state.scopes);
  const activeId = useNexly((state) => state.activeAccountId);
  const searches = useNexly((state) => state.searches);
  const recent = activeId ? (searches[activeId] ?? emptyQueries) : emptyQueries;
  const rememberSearch = useNexly((state) => state.rememberSearch);
  const clearSearches = useNexly((state) => state.clearSearches);
  const pushScreen = useNexly((state) => state.pushScreen);
  const [query, setQuery] = useState("");
  const [committed, setCommitted] = useState("");

  const scope = scopeFor(scopes, activeId);
  const hidden = useMemo(() => new Set([...scope.mutedIds, ...scope.blockedIds]), [scope]);
  const needle = committed.trim().toLowerCase();
  const topics = useMemo(() => selectTopics(posts.filter((post) => !post.removed)), [posts]);

  const people = useMemo(() => {
    if (!needle) return [];
    return accounts.filter((account) => {
      if (hidden.has(account.id)) return false;
      return account.name.toLowerCase().includes(needle) || account.handle.toLowerCase().includes(needle);
    });
  }, [accounts, hidden, needle]);

  const matched = useMemo(() => {
    if (!needle) return [];
    return posts.filter((post) => {
      if (post.removed || hidden.has(post.authorId)) return false;
      return post.text.toLowerCase().includes(needle);
    });
  }, [posts, hidden, needle]);

  function run(value: string) {
    const next = value.trim();
    setQuery(value);
    setCommitted(next);
    if (next) rememberSearch(next);
  }

  return (
    <div className="px-4 py-3">
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          run(query);
        }}
      >
        <input
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Search this device"
          aria-label="Search posts and people"
          className="min-h-11 min-w-0 flex-1 rounded-xl border border-line bg-surface px-3"
        />
        <button type="submit" className="min-h-11 rounded-xl bg-fg px-4 text-sm font-medium text-bg">
          Search
        </button>
      </form>
      <p className="mt-2 text-xs leading-relaxed text-subtle">Posts already on this device. Nothing is sent to X.</p>

      {!needle && recent.length > 0 ? (
        <div className="mt-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-medium text-muted">Recent</h2>
            <button type="button" className="min-h-11 text-sm text-muted" onClick={clearSearches}>
              Clear
            </button>
          </div>
          <ul>
            {recent.map((item) => (
              <li key={item}>
                <button type="button" className="min-h-11 w-full text-left text-sm" onClick={() => run(item)}>
                  {item}
                </button>
              </li>
            ))}
          </ul>
        </div>
      ) : null}

      {!needle ? (
        <div className="mt-4">
          <h2 className="text-sm font-medium text-muted">From loaded posts</h2>
          <ul className="mt-1">
            {topics.map((topic) => (
              <li key={topic.tag}>
                <button type="button" className="flex min-h-11 w-full items-center justify-between text-left" onClick={() => run(topic.tag)}>
                  <span>#{topic.tag}</span>
                  <span className="nx-num text-sm text-muted">{topic.count}</span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      ) : null}

      {needle && people.length === 0 && matched.length === 0 ? (
        <EmptyState title="No matches" detail="Try a name, a handle, or a word from a post already loaded." />
      ) : null}

      {people.length > 0 ? (
        <ul className="mt-4">
          {people.map((account) => (
            <li key={account.id}>
              <button
                type="button"
                onClick={() => pushScreen({ name: "profile", handle: account.handle })}
                className="flex min-h-14 w-full items-center gap-3 text-left"
              >
                <Avatar account={account} className="size-9 text-xs" />
                <span>
                  <span className="block font-medium">{account.name}</span>
                  <span className="block text-sm text-muted">@{account.handle}</span>
                </span>
              </button>
            </li>
          ))}
        </ul>
      ) : null}

      {matched.map((post) => (
        <PostCard key={post.id} post={post} />
      ))}
    </div>
  );
}
