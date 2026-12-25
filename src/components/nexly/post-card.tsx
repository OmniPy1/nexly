import { useRef, useState, type ReactNode } from "react";
import { Bookmark, Heart, MessageCircle, Quote, Repeat2, Share2 } from "lucide-react";
import { toast } from "sonner";
import { Avatar } from "@/components/nexly/identity";
import { MediaFrame } from "@/components/nexly/media-frame";
import { cn } from "@/lib/cn";
import { relTime } from "@/lib/nexly/format";
import { accountById, replyCount, scopeFor } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";
import type { Post } from "@/lib/nexly/types";

function Action({
  label,
  count,
  pressed,
  onClick,
  children,
}: {
  label: string;
  count: number;
  pressed?: boolean;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      aria-pressed={pressed}
      aria-label={label}
      onClick={onClick}
      className={cn("flex min-h-11 items-center gap-1 px-1 text-sm text-muted", pressed && "text-fg")}
    >
      {children}
      {count > 0 ? <span className="nx-num text-xs">{count}</span> : null}
    </button>
  );
}

export function PostCard({ post, viaName, pinned }: { post: Post; viaName?: string; pinned?: boolean }) {
  const accounts = useNexly((state) => state.accounts);
  const posts = useNexly((state) => state.posts);
  const activeId = useNexly((state) => state.activeAccountId);
  const scopes = useNexly((state) => state.scopes);
  const pushScreen = useNexly((state) => state.pushScreen);
  const like = useNexly((state) => state.like);
  const repost = useNexly((state) => state.repost);
  const bookmark = useNexly((state) => state.bookmark);
  const removePost = useNexly((state) => state.removePost);
  const toggleMute = useNexly((state) => state.toggleMute);
  const pinPost = useNexly((state) => state.pinPost);
  const theme = useNexly((state) => state.theme);
  const labs = useNexly((state) => state.labs);
  const start = useRef<{ x: number; y: number } | null>(null);
  const [confirming, setConfirming] = useState(false);
  const author = accountById(accounts, post.authorId);
  const quote = post.quoteId ? posts.find((item) => item.id === post.quoteId) : undefined;
  const quoteAuthor = quote ? accountById(accounts, quote.authorId) : null;
  const me = accountById(accounts, activeId);
  const handle = me?.handle ?? "account";
  const scope = scopeFor(scopes, activeId);
  const mine = !!activeId && author?.id === activeId;
  const blocked = !!author && scope.blockedIds.includes(author.id);
  const muted = !!author && scope.mutedIds.includes(author.id);
  const isPinned = scope.pinnedPostId === post.id;
  const showPinned = pinned ?? isPinned;
  if (!author) return null;

  async function share() {
    const text = `${author?.name ?? ""}: ${post.text}`;
    try {
      await navigator.clipboard.writeText(text);
      toast("Copied", { description: "Post text is on the clipboard." });
    } catch {
      toast("Could not copy");
    }
  }

  const frames = post.media?.map((media, index) => (
    <MediaFrame key={media.id} media={media} onOpen={() => pushScreen({ name: "media", postId: post.id, index })} />
  ));
  const textBlock = (
    <button type="button" onClick={() => pushScreen({ name: "thread", id: post.id })} className="block w-full text-left">
      <span className="flex flex-wrap items-baseline gap-x-2">
        <span className="font-semibold">{author.name}</span>
        <span className="text-sm text-muted">
          @{author.handle} · {relTime(post.createdAt)}
        </span>
      </span>
      <p className="mt-1 whitespace-pre-wrap text-base leading-relaxed">{post.text}</p>
    </button>
  );

  return (
    <article
      className={cn(
        "mx-3 overflow-hidden rounded-card border border-line bg-surface",
        theme.density === "compact" && "mb-1 px-2 py-2",
        theme.density === "regular" && "mb-3 px-3 py-3",
        theme.density === "roomy" && "mb-5 px-4 py-4",
      )}
      onPointerDown={(event) => {
        start.current = { x: event.clientX, y: event.clientY };
      }}
      onPointerUp={(event) => {
        if (!start.current || (!labs.swipeBookmark && !labs.swipeMute)) return;
        const dx = event.clientX - start.current.x;
        const dy = event.clientY - start.current.y;
        start.current = null;
        if (Math.abs(dx) < labs.swipeThreshold || Math.abs(dx) < Math.abs(dy) * 1.4) return;
        if (dx > 0 && labs.swipeBookmark) {
          bookmark(post.id);
          toast("Bookmarked", { description: `As @${handle}` });
        }
        if (dx < 0 && labs.swipeMute && !mine) {
          toggleMute(author.id);
          toast(muted ? "Unmuted" : "Muted", { description: `@${author.handle}` });
        }
      }}
    >
      {viaName ? <p className="mb-2 text-xs text-muted">{viaName} reposted</p> : null}
      <div className="flex gap-3">
        <button type="button" onClick={() => pushScreen({ name: "profile", handle: author.handle })} aria-label={author.name}>
          <Avatar account={author} />
        </button>
        <div className="min-w-0 flex-1">
          {showPinned ? <p className="mb-1 text-xs text-muted">Pinned</p> : null}
          {post.removed ? (
            <>
              <span className="flex flex-wrap items-baseline gap-x-2">
                <span className="font-semibold">{author.name}</span>
                <span className="text-sm text-muted">
                  @{author.handle} · {relTime(post.createdAt)}
                </span>
              </span>
              <p className="mt-1 text-base leading-relaxed text-muted">This post was removed.</p>
            </>
          ) : (
            <>
              {theme.mediaFirst ? frames : null}
              {textBlock}
              {theme.mediaFirst ? null : frames}
              {quote && quoteAuthor ? (
                <button
                  type="button"
                  onClick={() => pushScreen({ name: "thread", id: quote.id })}
                  className="mt-3 block w-full rounded-xl border border-line px-3 py-2 text-left"
                >
                  <span className="text-sm font-medium">
                    {quoteAuthor.name} <span className="font-normal text-muted">@{quoteAuthor.handle}</span>
                  </span>
                  <span className="mt-1 line-clamp-3 block text-sm text-muted">
                    {quote.removed ? "This post was removed." : quote.text}
                  </span>
                </button>
              ) : null}
              <div className="mt-1 flex flex-wrap items-center gap-x-1">
                <Action
                  label={`Reply as @${handle}`}
                  count={replyCount(posts, post.id)}
                  onClick={() => pushScreen({ name: "compose", replyToId: post.id })}
                >
                  <MessageCircle className="size-4" strokeWidth={1.75} />
                </Action>
                <Action
                  label={`Repost as @${handle}`}
                  count={post.repostIds.length}
                  pressed={!!activeId && post.repostIds.includes(activeId)}
                  onClick={() => {
                    repost(post.id);
                    toast(post.repostIds.includes(activeId ?? "") ? "Repost removed" : "Reposted", {
                      description: `As @${handle}`,
                    });
                  }}
                >
                  <Repeat2 className="size-4" strokeWidth={1.75} />
                </Action>
                <Action
                  label={`Like as @${handle}`}
                  count={post.likeIds.length}
                  pressed={!!activeId && post.likeIds.includes(activeId)}
                  onClick={() => like(post.id)}
                >
                  <Heart className="size-4" strokeWidth={1.75} />
                </Action>
                <Action
                  label={`Bookmark as @${handle}`}
                  count={post.bookmarkIds.length}
                  pressed={!!activeId && post.bookmarkIds.includes(activeId)}
                  onClick={() => bookmark(post.id)}
                >
                  <Bookmark className="size-4" strokeWidth={1.75} />
                </Action>
                <Action
                  label={`Quote as @${handle}`}
                  count={0}
                  onClick={() => pushScreen({ name: "compose", quoteId: post.id })}
                >
                  <Quote className="size-4" strokeWidth={1.75} />
                </Action>
                <Action label="Copy post" count={0} onClick={() => void share()}>
                  <Share2 className="size-4" strokeWidth={1.75} />
                </Action>
              </div>
              {mine || (activeId && !blocked) ? (
                <div className="flex flex-wrap items-center">
                  {mine ? (
                    confirming ? (
                      <>
                        <span className="text-sm text-muted">Remove this post?</span>
                        <button
                          type="button"
                          className="min-h-11 px-2 text-sm text-danger"
                          onClick={() => {
                            removePost(post.id);
                            setConfirming(false);
                            toast("Removed");
                          }}
                        >
                          Remove
                        </button>
                        <button type="button" className="min-h-11 px-2 text-sm text-muted" onClick={() => setConfirming(false)}>
                          Cancel
                        </button>
                      </>
                    ) : (
                      <button type="button" className="min-h-11 px-1 text-sm text-muted" onClick={() => setConfirming(true)}>
                        Delete
                      </button>
                    )
                  ) : (
                    <button
                      type="button"
                      className="min-h-11 px-1 text-sm text-muted"
                      onClick={() => {
                        toggleMute(author.id);
                        toast(muted ? "Unmuted" : "Muted", { description: `@${author.handle}` });
                      }}
                    >
                      {muted ? "Unmute" : "Mute"}
                    </button>
                  )}
                  {mine && !post.replyToId ? (
                    <button
                      type="button"
                      className="min-h-11 px-1 text-sm text-muted"
                      onClick={() => {
                        pinPost(post.id);
                        toast(isPinned ? "Unpinned" : "Pinned");
                      }}
                    >
                      {isPinned ? "Unpin" : "Pin"}
                    </button>
                  ) : null}
                </div>
              ) : null}
            </>
          )}
        </div>
      </div>
    </article>
  );
}
