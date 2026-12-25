import { useState } from "react";
import { CHAR_LIMIT } from "@/lib/nexly/format";
import { xApi } from "@/lib/nexly/x-auth";
import { accountById } from "@/lib/nexly/select";
import { useNexly } from "@/lib/nexly/store";
import type { Media } from "@/lib/nexly/types";
import { cn } from "@/lib/cn";
import { MediaFrame } from "@/components/nexly/media-frame";

const FRAMES: Media[] = [
  { id: "f-ink", tone: "ink", kicker: "Local", title: "Note" },
  { id: "f-line", tone: "line", kicker: "Local", title: "Diagram" },
  { id: "f-dusk", tone: "dusk", kicker: "Local", title: "Study" },
];

const MAX_PARTS = 5;

export function Composer() {
  const screen = useNexly((state) => state.screen);
  const draft = useNexly((state) => (state.activeAccountId ? (state.drafts[state.activeAccountId] ?? "") : ""));
  const setDraft = useNexly((state) => state.setDraft);
  const publishChain = useNexly((state) => state.publishChain);
  const confirmPost = useNexly((state) => state.privacy.confirmPost);
  const account = useNexly((state) => accountById(state.accounts, state.activeAccountId));
  const session = useNexly((state) => state.xSession);
  const posts = useNexly((state) => state.posts);
  const accounts = useNexly((state) => state.accounts);
  const [extraParts, setExtraParts] = useState<string[]>([]);
  const [frameId, setFrameId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [ask, setAsk] = useState(false);

  const replyToId = screen.name === "compose" ? screen.replyToId : undefined;
  const quoteId = screen.name === "compose" ? screen.quoteId : undefined;
  const parent = replyToId ? posts.find((post) => post.id === replyToId) : undefined;
  const parentAuthor = parent ? accountById(accounts, parent.authorId) : null;
  const quote = quoteId ? posts.find((post) => post.id === quoteId) : undefined;
  const parts = [draft, ...extraParts];
  const counts = parts.map((text) => [...text].length);
  const over = counts.some((count) => count > CHAR_LIMIT);
  const postCount = parts.filter((text) => text.trim()).length;
  const frame = FRAMES.find((item) => item.id === frameId) ?? null;
  const draftCount = counts[0] ?? 0;

  async function send() {
    const text = parts.map((part) => part.trim()).filter(Boolean)[0] ?? "";
    if (!session) {
      setError("Sign in with X first.");
      setAsk(false);
      return;
    }
    if (!text) {
      setError("Write something first.");
      setAsk(false);
      return;
    }
    try {
      await xApi(session.accessToken, "/2/tweets", { method: "POST", body: { text } });
      setDraft("");
      setExtraParts([]);
      setFrameId(null);
      setError(null);
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "X rejected the post");
    }
    setAsk(false);
  }

  return (
    <div className="px-4 py-4">
      {account ? (
        <p className="text-sm text-muted">
          Posting as <span className="text-fg">@{account.handle}</span>
        </p>
      ) : null}
      {parent && parentAuthor ? (
        <p className="mt-3 rounded-xl border border-line px-3 py-2 text-sm text-muted">
          Replying to @{parentAuthor.handle}. {parent.removed ? "This post was removed." : parent.text}
        </p>
      ) : null}
      {quote ? (
        <p className="mt-3 rounded-xl border border-line px-3 py-2 text-sm text-muted">
          {quote.removed ? "Quoting a removed post." : `Quoting. ${quote.text}`}
        </p>
      ) : null}
      <label className="mt-4 block">
        <span className="sr-only">Post text</span>
        <textarea
          value={draft}
          onChange={(event) => {
            setDraft(event.target.value);
            setError(null);
          }}
          rows={6}
          placeholder="What is worth keeping?"
          className="w-full rounded-xl border border-line bg-surface px-3 py-3 outline-none"
        />
      </label>
      <p className={cn("nx-num mt-2 text-sm", draftCount > CHAR_LIMIT ? "text-danger" : "text-muted")}>
        {draftCount}/{CHAR_LIMIT}
      </p>
      {extraParts.map((part, index) => {
        const count = counts[index + 1] ?? 0;
        return (
          <div key={index} className="mt-3">
            <label className="block">
              <span className="sr-only">Part {index + 2}</span>
              <textarea
                value={part}
                onChange={(event) => {
                  const value = event.target.value;
                  setExtraParts((current) => current.map((item, itemIndex) => (itemIndex === index ? value : item)));
                  setError(null);
                }}
                rows={4}
                placeholder="Continue"
                className="w-full rounded-xl border border-line bg-surface px-3 py-3 outline-none"
              />
            </label>
            <div className="mt-2 flex items-center justify-between">
              <p className={cn("nx-num text-sm", count > CHAR_LIMIT ? "text-danger" : "text-muted")}>
                {count}/{CHAR_LIMIT}
              </p>
              <button
                type="button"
                onClick={() => setExtraParts((current) => current.filter((_, itemIndex) => itemIndex !== index))}
                className="min-h-11 text-sm text-muted"
              >
                Remove part
              </button>
            </div>
          </div>
        );
      })}
      <div className="mt-2 flex items-center justify-between">
        <button
          type="button"
          disabled={extraParts.length >= MAX_PARTS - 1}
          onClick={() => setExtraParts((current) => (current.length >= MAX_PARTS - 1 ? current : [...current, ""]))}
          className="min-h-11 text-sm text-muted"
        >
          Add part
        </button>
        <button
          type="button"
          disabled={postCount === 0 || over}
          onClick={() => {
            if (confirmPost) setAsk(true);
            else send();
          }}
          className="min-h-11 rounded-xl bg-fg px-4 text-sm font-medium text-bg"
        >
          Post
        </button>
      </div>
      {error ? <p className="mt-2 text-sm text-danger">{error}</p> : null}
      <p className="mt-6 text-xs font-medium tracking-wide text-muted uppercase">Local frame</p>
      <div className="mt-2 grid grid-cols-3 gap-2">
        {FRAMES.map((item) => (
          <button
            key={item.id}
            type="button"
            aria-pressed={frameId === item.id}
            onClick={() => setFrameId((current) => (current === item.id ? null : item.id))}
            className={cn("rounded-xl", frameId === item.id && "ring-2 ring-fg")}
          >
            <MediaFrame media={item} className="mt-0 p-3" />
          </button>
        ))}
      </div>
      {extraParts.length > 0 ? (
        <p className="mt-2 text-xs text-subtle">The frame attaches to the first part only.</p>
      ) : null}
      <p className="mt-3 text-xs leading-relaxed text-subtle">
        Frames stay on this device. Nothing is uploaded to X. A real upload needs official media access and is not claimed here.
      </p>
      {ask && account ? (
        <div className="fixed inset-0 z-50 grid place-items-end bg-stage/80 px-4 pb-6 sm:place-items-center" role="dialog" aria-modal="true">
          <div className="nx-in w-full max-w-sm rounded-3xl bg-surface p-3">
            <h2 className="px-2 pt-2 font-display text-xl font-semibold">Post as @{account.handle}?</h2>
            <p className="mt-1 px-2 text-sm text-muted">
              {postCount} {postCount === 1 ? "post" : "posts"}
            </p>
            <div className="mt-2 max-h-32 overflow-auto px-2 text-sm text-muted">
              {parts
                .filter((part) => part.trim())
                .map((part, index) => (
                  <p key={index} className={cn("whitespace-pre-wrap", index > 0 && "mt-2")}>
                    {part}
                  </p>
                ))}
            </div>
            <div className="mt-4 grid grid-cols-2 gap-2">
              <button type="button" className="min-h-11 rounded-xl border border-line" onClick={() => setAsk(false)}>
                Cancel
              </button>
              <button type="button" className="min-h-11 rounded-xl bg-fg text-bg" onClick={send}>
                Post
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}
