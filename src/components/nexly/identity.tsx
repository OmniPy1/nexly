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

export function EmptyState({ title, detail }: { title: string; detail: string }) {
  return (
    <div className="px-5 py-12">
      <h2 className="font-display text-xl font-semibold tracking-tight">{title}</h2>
      <p className="mt-2 max-w-[40ch] text-sm leading-relaxed text-muted">{detail}</p>
    </div>
  );
}
