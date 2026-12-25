import { createFileRoute } from "@tanstack/react-router";
import { useEffect, useSyncExternalStore } from "react";
import { Shell, Splash } from "@/components/nexly/shell";
import { useNexly } from "@/lib/nexly/store";
import { applyTheme } from "@/lib/nexly/theme";

export const Route = createFileRoute("/")({ component: Home });

function subscribeHydration(onStoreChange: () => void) {
  return useNexly.persist.onFinishHydration(onStoreChange);
}

function Home() {
  const hydrated = useSyncExternalStore(subscribeHydration, () => useNexly.persist.hasHydrated(), () => false);
  useEffect(() => {
    if (!hydrated) return;
    applyTheme(useNexly.getState().theme);
  }, [hydrated]);
  if (!hydrated) return <Splash />;
  return <Shell />;
}
