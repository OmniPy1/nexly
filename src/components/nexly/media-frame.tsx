import type { Media } from "@/lib/nexly/types";
import { cn } from "@/lib/cn";
import { Mark } from "@/components/nexly/identity";
import { useNexly } from "@/lib/nexly/store";

const toneClass: Record<Media["tone"], string> = {
  ink: "bg-fg text-bg",
  paper: "bg-surface text-fg",
  line: "bg-bg text-fg",
  dusk: "bg-accent text-accent-fg",
};

export function MediaFrame({
  media,
  onOpen,
  className,
}: {
  media: Media;
  onOpen?: () => void;
  className?: string;
}) {
  const captions = useNexly((state) => state.theme.captions);
  const dataSaver = useNexly((state) => state.labs.dataSaver);
  const body = dataSaver ? (
    <span className={cn("relative block overflow-hidden rounded-card border border-line bg-surface px-4 py-4", className)}>
      <span className="text-xs font-medium tracking-wide text-muted uppercase">{media.kicker}</span>
      <span className="mt-2 block font-display text-lg font-semibold tracking-tight">{media.title}</span>
      <span className="mt-2 block text-xs text-subtle">Data Saver</span>
    </span>
  ) : media.src ? (
    <span className={cn("relative block overflow-hidden rounded-card bg-surface", className)}>
      <img src={media.src} alt={media.title} className="nx-frame" />
      {captions ? (
        <span className="flex items-baseline justify-between gap-3 px-4 py-3">
          <span className="text-xs font-medium tracking-wide text-muted uppercase">{media.kicker}</span>
          <span className="font-display text-base font-semibold tracking-tight">{media.title}</span>
        </span>
      ) : null}
    </span>
  ) : (
    <span className={cn("relative block overflow-hidden rounded-xl border border-line p-4", toneClass[media.tone], className)}>
      <span className="flex items-center justify-between gap-3">
        <span className="text-xs font-medium tracking-wide uppercase">{media.kicker}</span>
        <Mark className="size-4 opacity-70" />
      </span>
      <span className="mt-8 block font-display text-2xl font-semibold tracking-tight">{media.title}</span>
      <span className="mt-6 block h-px w-10 bg-current opacity-40" />
    </span>
  );
  if (!onOpen) return body;
  return (
    <button type="button" onClick={onOpen} className="mt-3 block w-full text-left">
      {body}
    </button>
  );
}
