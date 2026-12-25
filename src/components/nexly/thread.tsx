import { PostCard } from "@/components/nexly/post-card";
import { scopeFor, buildThread } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";

export function ThreadView({ id }: { id: string }) {
  const posts = useNexly((state) => state.posts);
  const scopes = useNexly((state) => state.scopes);
  const activeId = useNexly((state) => state.activeAccountId);
  const model = buildThread(posts, id);
  if (!model) return <p className="px-5 py-10 text-sm text-muted">This post is no longer here.</p>;

  const pinnedId = scopeFor(scopes, activeId).pinnedPostId;

  return (
    <div>
      {model.ancestors.map((post) => (
        <PostCard key={post.id} post={post} pinned={post.id === pinnedId} />
      ))}
      <PostCard post={model.focus} pinned={model.focus.id === pinnedId} />
      <h2 className="px-4 pt-4 text-sm font-medium text-muted">Replies</h2>
      {model.replies.length === 0 ? (
        <p className="px-4 py-6 text-sm text-muted">No replies yet.</p>
      ) : (
        model.replies.map((post) => <PostCard key={post.id} post={post} pinned={post.id === pinnedId} />)
      )}
    </div>
  );
}
