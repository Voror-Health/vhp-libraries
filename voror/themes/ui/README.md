# Voror UI theme

One look for the three VHP front ends: **vhp-datasteward**, **vhp-dds-ui** and **vhp-recordviewer** (2026-12-07).
It is based on [www.voror.co.uk](https://www.voror.co.uk): Voror navy `#04466b` on white, Lato with light-weight
headings, Font Awesome icons on a pale blue tile (the site's duotone icons), and the tree-of-nodes network from the logo
and the site's banners.

This folder (`D:\VHP\voror\themes\ui`) is the **canonical copy**. Each app is its own repository, so each one carries a
copy in its `src/theme/`. Change the files here and run `D:\VHP\voror\themes\sync.sh`; don't edit the copies in the apps.

```bash
bash /d/VHP/voror/themes/sync.sh     # copies the files into the three apps, rebuilds the Record Viewer's PrimeVue 3 themes, and syncs the Casdoor theme
```

## Design

| | Light: blue and white | Dark: blue and black |
|---|---|---|
| Page | `#eef3f7`, cards `#ffffff` | navy-black `#081018`, cards `#0e1923` |
| Text / muted | `#1b3142` / `#5a7083` | `#dce6ee` / `#8ea3b5` |
| Headings | Voror navy `#04466b`, Lato Light | `#e6f0f7`, Lato Light |
| Primary (buttons, selection) | navy `#04466b` | sky `#5ab4e5` (the navy's hue, lighter so it keeps its contrast on black) |
| Sidebar | navy gradient with the network motif | near-black with a navy glow and the network motif |
| Status | green / amber / red / blue, always with an icon or a word | the same, lighter |

- **Clinical**: calm, high-contrast text (body text is at least 4.5:1 in both themes), colour never the only signal,
  tabular figures in tables, the emergency clinician view keeps its red.
- **Many sources into one model**: the network motif (nodes joining into one tree) at the foot of the sidebar and in
  `vr-hero` banners.
- **Open source**: Lato (SIL Open Font License) and Font Awesome Free, both bundled, no CDN or kit; the sidebar footer
  says "Voror Health Platform · open source".
- **Young, at scale**: clean, light and modern (rounded cards, soft shadows, a translucent top bar), but dense enough for
  big tables.

The theme follows the operating system until the user picks one: Light / Dark / System in the profile menu, or the
sun / moon button in the top bar. The choice is stored in `localStorage` as `vr-theme`, so apps on the same host share
it. DataSteward's earlier `dsm-user-theme` choice is carried over.

## Files

| File | What it is |
|---|---|
| `voror-theme.css` | the Lato faces, the `--vr-*` tokens for light and dark (dark = `html.vr-dark`), base element rules (in the `vr-base` cascade layer) and the shared classes below |
| `voror-theme-mode.ts` | Light / Dark / System: `initThemeMode()` (call before mounting), `setThemeMode()`, `toggleDark()`, `onThemeChange()`, `THEME_OPTIONS` |
| `voror-preset.ts` | PrimeVue 4 tokens: `definePreset(Aura, vororPreset)` with `darkModeSelector: '.vr-dark'` (DataSteward, DDS UI) |
| `primevue3/build-themes.mjs` | builds the Record Viewer's PrimeVue 3 stylesheets `public/themes/voror-light` / `voror-dark` from PrimeVue's own Aura bundles in `primevue3/aura/` by swapping in the Voror colours (PrimeVue 3 hard-codes most colours, so CSS variables alone are not enough) |
| `fonts/` | Lato 300 / 400 / 700 and 400 / 700 italic, Latin subset, woff2 (from `@fontsource/lato` 5.3.1), with `OFL.txt` |
| `../sync.sh` | copies everything into the apps (and the Casdoor theme into its two places) |

### Classes

| Class | Use |
|---|---|
| `vr-sidebar`, `vr-sidebar-brand` (+ `vr-brand-text` / `vr-brand-name` / `vr-brand-org`), `vr-nav`, `vr-nav-item` (`.active`, `.unavailable`), `vr-sidebar-footer` | the navy menu |
| `vr-topbar`, `vr-topbar-title`, `vr-spacer`, `vr-icon-btn`, `vr-user`, `vr-avatar`, `vr-popover` (+ `vr-popover-label`, `vr-popover-section`), `vr-theme-switch` | the top bar and its menus |
| `vr-page-header` (+ `vr-titles`), `vr-icon-tile` (`.sm`) | a page title with its icon on the duotone tile |
| `vr-card`, `vr-hero`, `vr-pill` (`.success` / `.warning` / `.danger` / `.info`), `vr-num` | content |

In page styles use the tokens (`var(--vr-surface)`, `var(--vr-border)`, `var(--vr-text-muted)`, `var(--vr-danger-bg)`...)
instead of fixed colours, so the page works in both themes.

## How each app uses it

| App | PrimeVue | Wiring |
|---|---|---|
| vhp-datasteward | 4 | `main.ts` (preset, `initThemeMode`), `style.css` imports `theme/voror-theme.css`; `Sidebar.vue`, `NavBar.vue`, `PageHeader.vue`, `App.vue` |
| vhp-dds-ui | 4 | `main.js`, `style.css` (the old `--dds-*` names now point at the tokens), `App.vue` |
| vhp-recordviewer | 3 | `index.html` (`@layer vr-base, primevue;` and the `voror-light` link), `main.ts` (`initThemeMode` swaps the stylesheet), `style.css`; `Sidebar.vue`, `NavBar.vue`, `PageHeader.vue`, `App.vue` |

Each app has a dev-only `theme-preview.html` (`npm run dev`, then open it; for the Record Viewer
`/record-viewer/theme-preview.html`) that shows the real sidebar, top bar and PrimeVue components with sample data and
no Casdoor login, for checking a change in both themes. It is not part of the build.

## Notes

- **Font Awesome**: the website uses Font Awesome 6 **Pro** duotone icons through a kit tied to its own domain. The apps
  use the free set (solid / regular), which has no duotone; `vr-icon-tile` gives the same two-tone look. With a Pro
  licence the apps could switch to `fa-duotone` icons (self-hosted Pro package, not the kit).
- **Casdoor sign-in**: `D:\VHP\voror\themes\casdoor` (copied to `vhp-datasteward/frontend/casdoor theme/` and vhp-demo) uses this look too: the same
  palette, set through Casdoor's own colour variables in `form.css`, Lato served from its `brand/` folder, and the
  network motif. Change the colours there too when they change here (form.css carries them as HSL triplets).
