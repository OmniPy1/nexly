import type { ReactNode } from "react";
import type { Account } from "@/lib/nexly/types";
import { cn } from "@/lib/cn";

export function Mark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 32 32" className={className} aria-hidden="true">
      <path
        fill="currentColor"
        d="M5.5 26V6h4.4l6.1 11.1L22.1 6H26.5v20h-3.8V13.2L17.1 23h-2.2l-5.6-9.8V26H5.5z"
      />
    </svg>
  );
}

export function Avatar({ account, className }: { account: Account; className?: string }) {
  const initials = account.name
    .split(" ")
    .map((part) => part[0])
    .slice(0, 2)
    .join("");
  const outline = account.handle.charCodeAt(0) % 2 === 0;
  if (account.portrait) {
    return (
      <span className={cn("relative grid size-11 shrink-0 place-items-center overflow-hidden rounded-full", className)}>
        <img src={account.portrait} alt="" className="size-full object-cover" />
      </span>
    );
  }
  return (
    <span
      className={cn(
        "grid size-11 shrink-0 place-items-center rounded-full text-sm font-semibold",
        outline ? "border border-fg bg-bg text-fg" : "bg-fg text-bg",
        className,
      )}
    >
      {initials}
    </span>
  );
}

export function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="mt-6">
      <p className="px-1 text-xs font-medium tracking-wide text-muted uppercase">{title}</p>
      <div className="mt-2 overflow-hidden rounded-[var(--nx-radius)] border border-line bg-surface">{children}</div>
    </section>
  );
}

export function Row({
  title,
  detail,
  action,
  onClick,
}: {
  title: string;
  detail?: string;
  action?: string;
  onClick?: () => void;
}) {
  const body = (
    <>
      <span className="min-w-0 flex-1">
        <span className="block font-medium">{title}</span>
        {detail ? <span className="block text-sm text-muted">{detail}</span> : null}
      </span>
      {action ? <span className="text-sm text-muted">{action}</span> : null}
    </>
  );
  if (!onClick) {
    return <div className="flex min-h-14 items-center gap-3 border-b border-line px-4 last:border-b-0">{body}</div>;
  }
  return (
    <button type="button" onClick={onClick} className="flex min-h-14 w-full items-center gap-3 border-b border-line px-4 text-left last:border-b-0">
      {body}
    </button>
  );
}

export function EmptyState({ title, detail }: { title: string; detail: string }) {
  return (
    <div className="px-5 py-12">
      <h2 className="font-display text-xl font-semibold tracking-tight">{title}</h2>
      <p className="mt-2 max-w-[40ch] text-sm leading-relaxed text-muted">{detail}</p>
    </div>
  );
}
