import { fileURLToPath } from "node:url"

import { defineConfig } from "vitest/config"

// Unit tests cover the layers that do not render: core, infrastructure and pure helpers.
export default defineConfig({
  resolve: { alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) } },
  test: { environment: "node", include: ["src/**/*.test.ts"] },
})
