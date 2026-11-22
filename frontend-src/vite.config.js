import {defineConfig} from "vitest/config";
import react from "@vitejs/plugin-react";

export default defineConfig({
    plugins: [react()],
    test: {
        environment: "jsdom"
    },
    build: {
        outDir: "../src/main/resources/static",
        emptyOutDir: true
    },
    server: {
        port: 5173,
        proxy: {
            "/api": "http://localhost:8080",
            "/oauth2": "http://localhost:8080",
            "/login": "http://localhost:8080"
        }
    }
});
