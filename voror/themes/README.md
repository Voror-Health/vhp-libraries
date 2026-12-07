# Voror themes

The one place to change the look of the Voror Health Platform's web front ends. Edit the files here, then copy them
into the VHP working copy with `sync.sh`; never edit the copies in the apps, the next sync overwrites them.

```bash
bash /d/VHP/voror/themes/sync.sh            # or: bash sync.sh <VHP working copy>; default: the working copy it sits in
```

| Folder | What | Copied to |
|---|---|---|
| [ui/](ui/README.md) | the Voror theme of the apps: light/dark tokens, Lato, the PrimeVue 4 preset, the PrimeVue 3 themes, the light/dark/system switch | `vhp-datasteward`, `vhp-dds-ui`, `vhp-recordviewer` (`src/theme/`, and the Record Viewer's `public/themes/voror-*`) |
| [casdoor/](casdoor/README.md) | Casdoor's sign-in page in the same look: stylesheet, side panel, footer, logos, Lato, the script that writes them into Casdoor | `vhp-datasteward/frontend/casdoor theme/` (live deployments) and `vhp-demo/templates/casdoor-brand/` (test system) |

After a sync, rebuild the apps as usual (the copies are part of each app's repository) and, for Casdoor, apply it:
`sudo bash tools/casdoor-theme.sh` on the vhp-demo box, or the steps in `casdoor/README.md` on a live Casdoor.

The palette lives in three forms that must agree: CSS tokens (`ui/voror-theme.css`), PrimeVue tokens
(`ui/voror-preset.ts`, and the colour map in `ui/primevue3/build-themes.mjs`), and Casdoor's HSL colour variables
(`casdoor/form.css`). Change all of them together.

The sync needs Git Bash (or any bash) and Node.js; it touches only the files listed above.
