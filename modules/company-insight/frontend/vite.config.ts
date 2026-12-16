import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

export default defineConfig({
  base: "/company/",
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      "/company": {
        target: "http://localhost:8083",
        changeOrigin: true,
      },
    },
  },
});
