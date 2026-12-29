# Kaleido — Visual Edition · landing

Static single-page site for the Kaleido Visual Edition Android build. Vanilla HTML/CSS/JS, no build step, no CDN or external runtime dependencies (one optional, guarded JSON request to the GitHub release API refreshes the build manifest numbers; the static values stay when it is unavailable).

| File | What it holds |
| --- | --- |
| `index.html` | Markup, inline language bootstrap in `<head>`, `<dialog>` lightbox |
| `styles.css` | Design tokens (`--p-a/b/c` palette triplets), layout, RU typography fixes |
| `app.js` | `I18N` dictionary (EN/RU), language switching, WebGL2 backdrop renderer, Backdrop Lab, lightbox, copy buttons |
| `assets/` | Read-only fonts, palette + shader data, screenshots, and the Kaleido `favicon.svg` |

## Preview

Open `index.html` directly, or serve the parent folder so the page is exercised under a subpath:

```sh
cd opencode-mobile
python -m http.server 8000
# http://localhost:8000/landing/index.html
```

## Deployment

Live at <https://tema2637.github.io/opencode-mobile/>: GitHub Pages, `gh-pages` branch, root, HTTPS enforced. The branch is a flat export of this folder — `index.html`, `styles.css`, `app.js`, `assets/` and an empty `.nojekyll`. `README.md` and the rest of the repo are not published.

GitHub Actions on this fork are paused, so the export is pushed by hand after landing changes land on `visual/premium` (Git Bash):

```sh
tmp=$(mktemp -d) && idx=$(mktemp -u)
cp -r landing/index.html landing/styles.css landing/app.js landing/assets "$tmp"/ && : > "$tmp/.nojekyll"
GIT_INDEX_FILE=$idx git -c core.sparseCheckout=false --work-tree="$tmp" add -A -f
tree=$(GIT_INDEX_FILE=$idx git write-tree)
git fetch origin gh-pages:gh-pages && git merge-base --is-ancestor gh-pages origin/gh-pages
commit=$(git commit-tree "$tree" -p gh-pages -m "Publish Kaleido landing to GitHub Pages")
git update-ref refs/heads/gh-pages "$commit" && git push origin gh-pages
rm -rf "$tmp" "$idx"
```

Pages sends `Cache-Control: max-age=600`, so allow a few minutes for the CDN to show a new publish.

## Localization

- Language order: `?lang=ru|en` → `localStorage["oc-landing-lang"]` → `navigator.language` (`ru*` → Russian, anything else → English).
- The inline `<head>` script sets `<html lang>` and, for Russian, hides the body behind `html.i18n-boot` until `app.js` applies the dictionary (2.6 s safety timeout), so English never flashes.
- Clicking EN/RU persists the choice, rewrites `?lang=` through `history.replaceState` (other query params and the hash are preserved) and updates static and JS-generated copy in place — no reload.
- Copy lives in the `I18N` object at the top of `app.js`; `data-i18n`, `data-i18n-html`, `data-i18n-attr` and `data-i18n-shot` hooks in `index.html` map markup to keys.
- Russian serif accents fall back to Georgia because the bundled Instrument Serif files carry no Cyrillic glyphs; Inter and OpenMono include full Cyrillic.
