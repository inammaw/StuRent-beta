import { sveltekit } from "@sveltejs/kit/vite";
import tailwind from "@tailwindcss/vite";
import { defineConfig } from "vite";
import nodeAdapter from "@sveltejs/adapter-node";
import vercelAdapter from "@sveltejs/adapter-vercel";

// Vercel gets its native serverless output. Local builds keep the Node adapter
// so `npm start` remains available for the preview and self-hosted deployments.
const adapter = process.env.VERCEL ? vercelAdapter() : nodeAdapter();
export default defineConfig({ plugins: [tailwind(), sveltekit({ adapter })] });
