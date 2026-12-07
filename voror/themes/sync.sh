#!/usr/bin/env bash
# Copies the Voror themes from here (the one place to edit them) into the VHP working copy:
#
#   ui/       -> vhp-datasteward, vhp-dds-ui, vhp-recordviewer  (src/theme/, + the Record Viewer's PrimeVue 3 themes)
#   casdoor/  -> vhp-datasteward/frontend/casdoor theme/  (for live Casdoor deployments)
#                vhp-demo/templates/casdoor-brand/       (the test system applies it on install / tools/casdoor-theme.sh)
#
#   bash sync.sh [VHP working copy]        default: the working copy this folder is in (voror/themes -> ../..)
#
# Never edit the copies in the apps: the next sync overwrites them. Each app is its own repository, so it carries a copy.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
vhp="${1:-$(cd "$here/../.." && pwd)}"
[ -d "$vhp/vhp-datasteward" ] || { echo "no VHP working copy at $vhp" >&2; exit 1; }

ui="$here/ui"
app() { # <app src dir> <with PrimeVue 4 preset: yes|no>
  local dest="$1/theme"
  mkdir -p "$dest/fonts"
  cp "$ui/voror-theme.css" "$ui/voror-theme-mode.ts" "$dest/"
  cp "$ui"/fonts/*.woff2 "$ui/fonts/OFL.txt" "$dest/fonts/"
  if [ "$2" = yes ]; then cp "$ui/voror-preset.ts" "$dest/"; fi
  echo "ui      -> $dest"
}
app "$vhp/vhp-datasteward/frontend/src" yes
app "$vhp/vhp-dds-ui/frontend/src" yes
app "$vhp/vhp-recordviewer/VUE/record-viewer/src" no
node "$ui/primevue3/build-themes.mjs" "$vhp/vhp-recordviewer/VUE/record-viewer/public/themes"

cd_="$here/casdoor"
# the sign-in page's font is the UI theme's Lato
cp "$ui"/fonts/lato-latin-{300,400,700}-normal.woff2 "$cd_/brand/"
cp "$ui/fonts/OFL.txt" "$cd_/brand/Lato-OFL.txt"

live="$vhp/vhp-datasteward/frontend/casdoor theme"
mkdir -p "$live/brand"
cp "$cd_"/form.css "$cd_"/side.html "$cd_"/footer.html "$cd_"/casdoor-theme.py "$cd_"/nginx-vhp-brand.conf "$cd_"/README.md "$live/"
rm -f "$live"/brand/*
cp "$cd_"/brand/* "$live/brand/"
echo "casdoor -> $live"

demo="$vhp/vhp-demo/templates/casdoor-brand"
rm -f "$demo"/*.png "$demo"/*.woff2
cp "$cd_"/form.css "$cd_"/side.html "$cd_"/footer.html "$cd_"/brand/*.png "$cd_"/brand/*.woff2 "$demo/"
echo "casdoor -> $demo"
