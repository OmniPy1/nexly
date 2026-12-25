import { useMemo, useState } from "react";
import { MediaFrame } from "@/components/nexly/media-frame";
import { EmptyState } from "@/components/nexly/identity";
import { CHAR_LIMIT } from "@/lib/nexly/format";
import { useNexly } from "@/lib/nexly/store";
import { scopeFor } from "@/lib/nexly/select";
import { cn } from "@/lib/cn";

function ToggleRow({ label, on, onToggle }: { label: string; on: boolean; onToggle: () => void }) {
  return (
    <button type="button" onClick={onToggle} className="flex min-h-12 w-full items-center justify-between border-b border-line text-left">
      <span>{label}</span>
      <span className="text-sm text-muted">{on ? "On" : "Off"}</span>
    </button>
  );
}

export function SmartView() {
  const smart = useNexly((state) => state.smart);
  const patchSmart = useNexly((state) => state.patchSmart);
  const searchesMap = useNexly((state) => state.searches);
  const activeId = useNexly((state) => state.activeAccountId);
  const searches = activeId ? (searchesMap[activeId] ?? []) : [];
  const pushScreen = useNexly((state) => state.pushScreen);
  const [muteInput, setMuteInput] = useState("");
  const shortcuts: { label: string; go: () => void }[] = [
    { label: "New post", go: () => pushScreen({ name: "compose" }) },
    { label: "Bookmarks", go: () => pushScreen({ name: "bookmarks" }) },
    { label: "Accounts", go: () => pushScreen({ name: "accounts" }) },
  ];

  const saveMuteWords = () => {
    if (!muteInput.trim()) return;
    const muteWords = muteInput
      .split(",")
      .map((word) => word.trim())
      .filter((word) => word.length > 1)
      .slice(0, 12);
    patchSmart({ muteWords });
    setMuteInput("");
  };

  return (
    <div className="px-4 py-4">
      <ToggleRow label="Hide reposts in Following" on={smart.hideReposts} onToggle={() => patchSmart({ hideReposts: !smart.hideReposts })} />
      <ToggleRow label="Only posts with frames" on={smart.mediaOnly} onToggle={() => patchSmart({ mediaOnly: !smart.mediaOnly })} />
      <h2 className="mt-6 text-sm font-medium text-muted">Mute words</h2>
      <p className="mt-2 text-sm leading-relaxed text-muted">
        These words hide posts in Following on this account's device. They are not sent anywhere.
      </p>
      <form
        className="mt-3 flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          saveMuteWords();
        }}
      >
        <input
          value={muteInput}
          onChange={(event) => setMuteInput(event.target.value)}
          placeholder="comma separated"
          className="min-h-11 min-w-0 flex-1 rounded-xl border border-line bg-surface px-3"
        />
        <button type="submit" className="min-h-11 rounded-xl bg-fg px-4 text-sm text-bg">
          Save
        </button>
      </form>
      <ul>
        {smart.muteWords.map((word, index) => (
          <li key={`${word}-${index}`} className="flex min-h-11 items-center justify-between gap-3 border-b border-line">
            <span className="text-sm">{word}</span>
            <button
              type="button"
              className="min-h-11 px-2 text-sm text-muted"
              onClick={() => patchSmart({ muteWords: smart.muteWords.filter((_, itemIndex) => itemIndex !== index) })}
            >
              Remove
            </button>
          </li>
        ))}
      </ul>
      <h2 className="mt-6 text-sm font-medium text-muted">Shortcuts</h2>
      <div className="mt-2 grid gap-2">
        {shortcuts.map((item) => (
          <button key={item.label} type="button" onClick={item.go} className="min-h-11 rounded-xl border border-line text-left px-3">
            {item.label}
          </button>
        ))}
      </div>
      <h2 className="mt-6 text-sm font-medium text-muted">Saved searches</h2>
      {searches.length === 0 ? <p className="mt-2 text-sm text-subtle">Search once and it stays with this account.</p> : null}
      <ul>
        {searches.map((item) => (
          <li key={item} className="min-h-11 border-b border-line py-3 text-sm">
            {item}
          </li>
        ))}
      </ul>
    </div>
  );
}

function tighten(text: string) {
  return text
    .replace(/\b(very|really|just|actually|basically|literally)\b/gi, "")
    .replace(/\s+/g, " ")
    .trim();
}

function splitThread(text: string) {
  const sentences = text.split(/(?<=[.!?])\s+/).filter(Boolean);
  const chunks: string[] = [];
  let current = "";
  for (const sentence of sentences.length ? sentences : [text]) {
    const next = current ? `${current} ${sentence}` : sentence;
    if ([...next].length > CHAR_LIMIT) {
      if (current) chunks.push(current);
      current = sentence;
    } else current = next;
  }
  if (current) chunks.push(current);
  return chunks.length ? chunks : [text];
}

export function AiView() {
  const enabled = useNexly((state) => state.labs.experimentalAssist);
  const patchLabs = useNexly((state) => state.patchLabs);
  const draft = useNexly((state) => (state.activeAccountId ? (state.drafts[state.activeAccountId] ?? "") : ""));
  const setDraft = useNexly((state) => state.setDraft);
  const pushScreen = useNexly((state) => state.pushScreen);
  const [text, setText] = useState(draft);
  const [parts, setParts] = useState<string[]>([]);
  const joined = parts.join("\n\n");
  const multi = parts.length > 1;
  const fits = [...joined].length <= CHAR_LIMIT;
  return (
    <div className="px-4 py-4">
      {!enabled ? (
        <div>
          <p className="text-sm text-muted">Assist is off. It stays on this device when you turn it on.</p>
          <button type="button" className="mt-4 min-h-11 rounded-xl bg-fg px-4 text-sm text-bg" onClick={() => patchLabs({ experimentalAssist: true })}>
            Turn on
          </button>
        </div>
      ) : null}
      {enabled ? (
        <>
      <p className="text-sm text-muted">On this device. Nothing is sent to a model. It will not post for you.</p>
      <button type="button" className="mt-2 min-h-11 text-sm text-muted" onClick={() => patchLabs({ experimentalAssist: false })}>Turn off</button>
      <textarea value={text} onChange={(event) => setText(event.target.value)} rows={5} className="mt-4 w-full rounded-xl border border-line bg-surface px-3 py-3" />
      <div className="mt-3 flex gap-2">
        <button type="button" className="min-h-11 flex-1 rounded-xl border border-line" onClick={() => setText(tighten(text))}>
          Tighten
        </button>
        <button type="button" className="min-h-11 flex-1 rounded-xl border border-line" onClick={() => setParts(splitThread(text))}>
          Split
        </button>
      </div>
      {parts.length > 0 ? (
        <ol className="mt-4 space-y-2">
          {parts.map((part, index) => (
            <li key={index} className="rounded-xl border border-line px-3 py-2 text-sm">
              <span className="nx-num text-xs text-muted">{index + 1}/{parts.length}</span>
              <p className="mt-1">{part}</p>
            </li>
          ))}
        </ol>
      ) : null}
      {multi && !fits ? (
        <p className="mt-3 text-sm text-muted">Extra parts must be added in the composer. It can hold a chain.</p>
      ) : null}
      <button
        type="button"
        className="mt-4 min-h-11 w-full rounded-xl bg-fg text-sm font-medium text-bg"
        onClick={() => {
          if (multi) setDraft(fits ? joined : (parts[0] ?? ""));
          else setDraft(parts[0] ?? text);
          pushScreen({ name: "compose" });
        }}
      >
        Use in composer
      </button>
        </>
      ) : null}
    </div>
  );
}

export function MediaLab() {
  const posts = useNexly((state) => state.posts);
  const pushScreen = useNexly((state) => state.pushScreen);
  const frames = posts.flatMap((post) => (post.media ?? []).map((media, index) => ({ post, media, index })));
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">Local frames only. Protected posts are not downloaded.</p>
      {frames.length === 0 ? <EmptyState title="No frames" detail="Attach one from the composer." /> : null}
      <div className="mt-4 grid grid-cols-2 gap-3">
        {frames.map((frame) => (
          <MediaFrame
            key={frame.media.id}
            media={frame.media}
            onOpen={() => pushScreen({ name: "media", postId: frame.post.id, index: frame.index })}
          />
        ))}
      </div>
    </div>
  );
}

export function ModView() {
  const profiles = useNexly((state) => state.profiles);
  const saveProfile = useNexly((state) => state.saveProfile);
  const applyProfile = useNexly((state) => state.applyProfile);
  const deleteProfile = useNexly((state) => state.deleteProfile);
  const resetAppearance = useNexly((state) => state.resetAppearance);
  const importBundle = useNexly((state) => state.importBundle);
  const theme = useNexly((state) => state.theme);
  const nav = useNexly((state) => state.nav);
  const privacySnap = useNexly((state) => state.privacy);
  const smartSnap = useNexly((state) => state.smart);
  const labsSnap = useNexly((state) => state.labs);
  const snapshot = useMemo(
    () => ({ theme, nav, privacy: privacySnap, smart: smartSnap, labs: labsSnap }),
    [theme, nav, privacySnap, smartSnap, labsSnap],
  );
  const [name, setName] = useState("");
  const [message, setMessage] = useState<string | null>(null);
  return (
    <div className="px-4 py-4">
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          saveProfile(name);
          setName("");
        }}
      >
        <input value={name} onChange={(event) => setName(event.target.value)} placeholder="Profile name" className="min-h-11 min-w-0 flex-1 rounded-xl border border-line bg-surface px-3" />
        <button type="submit" className="min-h-11 rounded-xl bg-fg px-4 text-sm text-bg">Save</button>
      </form>
      <ul className="mt-3">
        {profiles.map((profile) => (
          <li key={profile.id} className="flex min-h-12 items-center gap-2 border-b border-line">
            <span className="flex-1 text-sm">{profile.name}</span>
            <button type="button" className="min-h-11 px-2 text-sm" onClick={() => applyProfile(profile.id)}>Use</button>
            <button type="button" className="min-h-11 px-2 text-sm text-muted" onClick={() => deleteProfile(profile.id)}>Remove</button>
          </li>
        ))}
      </ul>
      <div className="mt-4 flex gap-2">
        <button
          type="button"
          className="min-h-11 flex-1 rounded-xl border border-line text-sm"
          onClick={() => {
            const blob = new Blob([JSON.stringify(snapshot, null, 2)], { type: "application/json" });
            const url = URL.createObjectURL(blob);
            const link = document.createElement("a");
            link.href = url;
            link.download = "nexly-profile.json";
            link.click();
            URL.revokeObjectURL(url);
          }}
        >
          Export
        </button>
        <label className="flex min-h-11 flex-1 cursor-pointer items-center justify-center rounded-xl border border-line text-sm">
          Import
          <input
            type="file"
            accept="application/json"
            className="sr-only"
            onChange={async (event) => {
              const file = event.target.files?.[0];
              if (!file) return;
              try {
                const data: unknown = JSON.parse(await file.text());
                setMessage(importBundle(data) ? "Imported." : "That file is missing theme or navigation.");
              } catch {
                setMessage("Could not read that file.");
              }
            }}
          />
        </label>
      </div>
      {message ? <p className="mt-3 text-sm text-muted">{message}</p> : null}
      <button type="button" className="mt-4 min-h-11 text-sm text-muted" onClick={resetAppearance}>Reset</button>
    </div>
  );
}

export function PrivacyView() {
  const privacy = useNexly((state) => state.privacy);
  const patchPrivacy = useNexly((state) => state.patchPrivacy);
  const clearSearches = useNexly((state) => state.clearSearches);
  const clearDrafts = useNexly((state) => state.clearDrafts);
  const accounts = useNexly((state) => state.accounts);
  const connectedIds = useNexly((state) => state.connectedIds);
  const connected = useMemo(
    () => accounts.filter((account) => connectedIds.includes(account.id)),
    [accounts, connectedIds],
  );
  const disconnect = useNexly((state) => state.disconnect);
  return (
    <div className="px-4 py-4">
      <p className="text-sm leading-relaxed text-muted">
        Sessions, drafts, and searches stay in this browser. There is no token, and nothing is written to a server log.
      </p>
      <div className="mt-4">
        <ToggleRow label="Confirm before posting" on={privacy.confirmPost} onToggle={() => patchPrivacy({ confirmPost: !privacy.confirmPost })} />
        <ToggleRow label="Hide when you leave" on={privacy.hideOnLeave} onToggle={() => patchPrivacy({ hideOnLeave: !privacy.hideOnLeave })} />
      </div>
      <button type="button" className="mt-4 min-h-11 w-full text-left text-sm" onClick={clearSearches}>Clear searches for this account</button>
      <button type="button" className="min-h-11 w-full text-left text-sm" onClick={clearDrafts}>Clear draft for this account</button>
      <h2 className="mt-6 text-sm font-medium text-muted">Connected</h2>
      <ul>
        {connected.map((account) => (
          <li key={account.id} className="flex min-h-12 items-center justify-between border-b border-line">
            <span className="text-sm">@{account.handle}</span>
            <button type="button" className="min-h-11 text-sm text-muted" onClick={() => disconnect(account.id)}>Disconnect</button>
          </li>
        ))}
      </ul>
    </div>
  );
}

export function DiagnosticsView() {
  const theme = useNexly((state) => state.theme);
  const account = useNexly((state) => state.accounts.find((item) => item.id === state.activeAccountId) ?? null);
  const posts = useNexly((state) => state.posts.filter((post) => post.authorId === state.activeAccountId).length);
  const scope = useNexly((state) => scopeFor(state.scopes, state.activeAccountId));
  const facts = useMemo(() => {
    if (typeof window === "undefined") return [];
    const nav = navigator as Navigator & { deviceMemory?: number };
    return [
      ["Viewport", `${window.innerWidth} × ${window.innerHeight}`],
      ["Pixel ratio", String(window.devicePixelRatio)],
      ["Cores", String(nav.hardwareConcurrency ?? "unknown")],
      ["Memory", nav.deviceMemory ? `${nav.deviceMemory} GB` : "Not exposed"],
      ["Motion", window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "Reduce" : "Full"],
      ["Theme", `${theme.appearance} / ${theme.accent}${theme.amoled ? " / AMOLED" : ""}`],
      ["Active", account ? `@${account.handle}` : "None"],
      ["Posts by this account", String(posts)],
      ["Muted", String(scope.mutedIds.length)],
      ["Blocked", String(scope.blockedIds.length)],
    ];
  }, [account, posts, theme, scope]);
  return (
    <div className="px-4 py-4">
      <ul>
        {facts.map(([label, value]) => (
          <li key={label} className="flex min-h-11 items-center justify-between gap-4 border-b border-line text-sm">
            <span className="text-muted">{label}</span>
            <span className="nx-num text-right">{value}</span>
          </li>
        ))}
      </ul>
      <h2 className="mt-6 font-display text-lg font-semibold">API</h2>
      <ul className="mt-2 space-y-2 text-sm text-muted">
        <li className={cn("leading-relaxed")}>Home timeline, search, bookmarks, lists, and posts are supported with official user auth and credits.</li>
        <li>For You is not available. Direct messages and notification parity are limited.</li>
        <li>This preview does not call X. OAuth 2.0 with PKCE is the path for a live account.</li>
        <li>Delete, mute, block, pins, and mute words in this preview stay in the browser until an OAuth 2.0 PKCE session exists. None of that is wired here.</li>
      </ul>
    </div>
  );
}
