import { Avatar, Mark } from "@/components/nexly/identity";
import { useNexly } from "@/lib/nexly/store";

export function Welcome() {
  const accounts = useNexly((state) => state.accounts);
  const connect = useNexly((state) => state.connect);
  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-md flex-col px-6 py-12">
      <Mark className="size-10" />
      <h1 className="mt-8 font-display text-4xl font-semibold tracking-tight">Nexly</h1>
      <p className="mt-3 max-w-[36ch] text-base leading-relaxed text-muted">
        A client for accounts you already have. This preview keeps every session on this device. Nothing is sent to X.
      </p>
      <ul className="mt-8 flex flex-col gap-3">
        {accounts.map((account) => (
          <li key={account.id}>
            <button
              type="button"
              onClick={() => connect(account.id)}
              className="flex min-h-16 w-full items-center gap-3 rounded-card border border-line bg-surface px-3 py-3 text-left"
            >
              <Avatar account={account} />
              <span className="min-w-0 flex-1">
                <span className="block font-medium">{account.name}</span>
                <span className="block text-sm text-muted">@{account.handle}</span>
              </span>
              <span className="rounded-full bg-accent px-3 py-1 text-sm text-accent-fg">Connect</span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}
