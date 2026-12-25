import { StrictMode, useEffect, useSyncExternalStore } from "react";
import { createRoot } from "react-dom/client";
import { Shell, Splash } from "@/components/nexly/shell";
import { useNexly } from "@/lib/nexly/store";
import { applyFluidity, applyTheme } from "@/lib/nexly/theme";
import "@/styles.css";

function subscribeHydration(onStoreChange: () => void) {
  return useNexly.persist.onFinishHydration(onStoreChange);
}

function App() {
  const hydrated = useSyncExternalStore(subscribeHydration, () => useNexly.persist.hasHydrated(), () => false);
  useEffect(() => {
    if (!hydrated) return;
    applyTheme(useNexly.getState().theme);
    applyFluidity(useNexly.getState().fluidity);
  }, [hydrated]);
  if (!hydrated) return <Splash />;
  return <Shell />;
}

const root = document.getElementById("root");
if (root) {
  createRoot(root).render(
    <StrictMode>
      <App />
    </StrictMode>,
  );
}
