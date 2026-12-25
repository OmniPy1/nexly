import { resolve } from "node:path";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  base: "./",
  resolve: {
    alias: { "@": resolve(import.meta.dirname, "src") },
  },
  build: {
    outDir: "android/app/src/main/assets/www",
    emptyOutDir: true,
    rollupOptions: {
      input: resolve(import.meta.dirname, "apk.html"),
    },
  },
});
