# Hearth & Harvest Website

Bilingual static player guide for **Hearth & Harvest** (`0.3.0+26.3`, Minecraft 26.3 Fabric), built with **Fumadocs Core + MDX**, **Next.js 16 static export**, and a custom Farmer's Delight-inspired warm parchment & terracotta kitchen theme.

## Structure

- `app/` — Next.js App Router layouts and static routes:
  - `/` and `/docs/...` — Simplified Chinese (default)
  - `/en/` and `/en/docs/...` — English
  - `/search-index.json`, `/en/search-index.json` — Local offline full-text search indexes
  - `/llms.txt`, `/llms-full.txt`, `/llms.mdx/docs/...` — Machine-readable Markdown exports
  - `/sitemap.xml`, `/robots.txt` — Static SEO metadata
- `components/` — Custom header/footer/search/TOC shell, sidebar, documentation layout, home page, and MDX helpers (`Callout`, `GuideCard`, `Screenshot`).
- `content/docs/` & `content/en/docs/` — 18 paired bilingual gameplay tutorials (36 MDX articles total).
- `lib/` — Fumadocs loaders, navigation map, GitHub-style alert remark plugin (`remark-alerts.mjs`), and SHA-256 asset cache-busting helper (`image-assets.mjs`).
- `branding/` — Master 1024×1024 generated mod icon and generation prompt.
- `public/assets/` — Optimized WebP in-game screenshots, pixel-art topic icons, and brand favicons.
- `scripts/` — Windows static export segment normalizer (`normalize-export-segments.mjs`) and full HTML/link/image/heading integrity checker (`check-static.mjs`).

## Local Development

```powershell
cd website
npm ci
npm run dev -- --hostname 127.0.0.1 --port 4318
```

- Chinese Home: <http://127.0.0.1:4318/>
- Chinese Play Guide: <http://127.0.0.1:4318/docs/>
- English Home: <http://127.0.0.1:4318/en/>
- English Play Guide: <http://127.0.0.1:4318/en/docs/>

## Build & Verification

```powershell
npm run types:check
npm run format:check
npm run build
npm run check:static
npm start -- --listen tcp://127.0.0.1:4318 --no-clipboard
```

Static build output is generated in `out/` and can be hosted on any static file server (GitHub Pages, Cloudflare Pages, Nginx, etc.).
