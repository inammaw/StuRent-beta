import { sveltekit } from "@sveltejs/kit/vite";
import tailwind from "@tailwindcss/vite";
import { defineConfig } from "vite";
import adapter from "@sveltejs/adapter-node";
export default defineConfig({ plugins: [tailwind(), sveltekit({adapter:adapter()})] });
