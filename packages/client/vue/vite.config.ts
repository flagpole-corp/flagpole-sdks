import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
import dts from "vite-plugin-dts";
import { resolve } from "path";

// Vite / vite-plugin-dts expect a package-local output dir; the package is
// published straight from packages/client/vue/dist (see project.json).
export default defineConfig({
  plugins: [
    vue(),
    dts({
      include: ["src/lib/**/*"],
      outDir: "dist",
      staticImport: true,
      insertTypesEntry: true,
    }),
  ],
  build: {
    outDir: "dist",
    emptyOutDir: true,
    sourcemap: true,
    minify: "esbuild",
    lib: {
      entry: resolve(__dirname, "src/lib/index.ts"),
      name: "FlagpoleVue",
      fileName: (format) => `index.${format === "es" ? "mjs" : "js"}`,
      formats: ["es", "cjs"],
    },
    rollupOptions: {
      external: ["vue", "socket.io-client"],
      output: {
        globals: {
          vue: "Vue",
          "socket.io-client": "io",
        },
      },
    },
  },
  resolve: {
    alias: {
      "@": resolve(__dirname, "src"),
    },
  },
});
