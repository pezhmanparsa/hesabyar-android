# DATINO GROUP Site — datino-group.ir
Legal-ready, SEO-ready static site. No build needed.

## Deploy
1. Connect domain `datino-group.ir` in repo Settings → Pages → Custom domain (CNAME)
2. DNS: 4x A records to GitHub Pages (185.199.108.153 etc.) OR CNAME to <user>.github.io
3. Workflow `.github/workflows/site-pages.yml` auto-deploys `site/` on push to main/arena/**
4. Search Console: verify with meta tag, submit sitemap `https://datino-group.ir/sitemap.xml`

## Edit content
- `site/index.html` — main landing (hero/apps/gallery/video/buy/faq)
- `site/privacy.html` / `terms.html` / `contact.html` — legal pages (required for Enamad & stores)
- `site/assets/app_icon.png` — app icon
- `site/assets/intro.mp4` — optional video (auto-detected)
- `site/assets/screenshots/shot-*.png` — 4 screenshots

## ZarinPal
Edit `#buy` links: replace `DATINO-HESABYAR` with real merchant link. No other change needed.
