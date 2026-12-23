/// <reference types="vitest/config" />
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

declare const process: { env: { VITE_DEV_API_TARGET?: string } };

export default defineConfig({
	plugins: [react(), tailwindcss()],
	server: {
		// Same-origin development: the browser never needs cross-origin access.
		proxy: {
			"/api": { target: process.env.VITE_DEV_API_TARGET ?? "http://localhost:8080", changeOrigin: true },
			"/actuator": { target: process.env.VITE_DEV_API_TARGET ?? "http://localhost:8080", changeOrigin: true }
		}
	},
	test: {
		environment: "jsdom",
		setupFiles: "./src/test/setup.ts",
		css: true,
		coverage: {
			provider: "v8",
			include: ["src/**/*.{ts,tsx}"],
			exclude: ["src/main.tsx", "src/test/**", "src/**/*.d.ts"],
			thresholds: { lines: 75 }
		}
	}
});
