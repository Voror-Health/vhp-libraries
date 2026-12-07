// Builds the Voror PrimeVue 3 themes (voror-light, voror-dark) for vhp-recordviewer from PrimeVue's own
// prebuilt Aura bundles (aura-light-blue, aura-dark-blue), by swapping their colours for the Voror palette
// in one pass. PrimeVue 3 bundles hard-code most colours, so overriding the CSS variables alone is not enough.
//
//   node build-themes.mjs <output themes dir>
//
// The sources are PrimeVue 3's own aura-light-blue / aura-dark-blue theme.css (MIT), kept in aura/ next to this
// script. It writes voror-light/theme.css and voror-dark/theme.css into <output themes dir> (the Record Viewer's
// public/themes). The colours match voror-preset.ts and voror-theme.css.
import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs'
import { join, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const sourceDir = join(dirname(fileURLToPath(import.meta.url)), 'aura')
const dir = process.argv[2]
if (!dir) {
  console.error('usage: node build-themes.mjs <output themes dir>')
  process.exit(1)
}

const FONT = `Lato, "Segoe UI", system-ui, Helvetica, Arial, sans-serif`

// Aura light: Tailwind slate surfaces and blue primary.
const light = {
  // slate -> blue-tinted slate
  '#f8fafc': '#f4f7fa',
  '#f1f5f9': '#e9eff4',
  '#e2e8f0': '#d8e2ea',
  '#cbd5e1': '#bccbd7',
  '#94a3b8': '#93a7b8',
  '#64748b': '#5a7083',
  '#475569': '#4d6579',
  '#334155': '#1b3142',
  '#1e293b': '#263a4b',
  '#0f172a': '#172a39',
  '#020617': '#0c1a26',
  // blue -> Voror navy
  '#3b82f6': '#04466b',
  '#2563eb': '#03395a',
  '#1d4ed8': '#032c46',
  '#eff6ff': '#eef6fb',
  '#f5f9ff': '#f2f8fc',
  '#dbeafe': '#d6eaf6',
  '#bfdbfe': '#b0d6ee',
  '#bedaff': '#b0d6ee',
  'rgba(59, 130, 246,': 'rgba(4, 70, 107,',
}

// Aura dark: Tailwind zinc surfaces and blue-400 primary.
const dark = {
  // zinc -> navy-black
  '#09090b': '#081018',
  '#18181b': '#0e1923',
  '#27272a': '#1a2b3b',
  '#3f3f46': '#24384a',
  '#52525b': '#33495d',
  '#71717a': '#5a7084',
  '#a1a1aa': '#8ea3b5',
  '#d4d4d8': '#c5d3de',
  '#e4e4e7': '#dbe5ec',
  '#f4f4f5': '#edf2f6',
  '#fafafa': '#f6f9fb',
  '#1f1f22': '#122030', // striped rows
  '#3c3c43': '#2d4357',
  '#020617': '#04121c',
  // blue -> sky on the Voror hue
  '#60a5fa': '#5ab4e5',
  '#93c5fd': '#8dcbee',
  '#3b82f6': '#3a9bd5',
  'rgba(96, 165, 250,': 'rgba(90, 180, 229,',
  'rgba(59, 130, 246,': 'rgba(58, 155, 213,',
  'rgba(62, 146, 249,': 'rgba(58, 155, 213,',
}

function escape(s) {
  return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

function recolour(css, map) {
  const keys = Object.keys(map).sort((a, b) => b.length - a.length)
  const re = new RegExp(keys.map(escape).join('|'), 'gi')
  const lower = Object.fromEntries(Object.entries(map).map(([k, v]) => [k.toLowerCase(), v]))
  let n = 0
  const out = css.replace(re, (m) => {
    n++
    return lower[m.toLowerCase()]
  })
  return { out, n }
}

function build(from, to, map) {
  const src = join(sourceDir, from)
  if (!existsSync(join(src, 'theme.css'))) throw new Error(`missing ${join(src, 'theme.css')}`)
  let css = readFileSync(join(src, 'theme.css'), 'utf8')
  const { out, n } = recolour(css, map)
  css = out
    .replace(/font-family: "Inter var", sans-serif;/g, `font-family: ${FONT};`)
    .replace(/--font-family: "Inter var", sans-serif;/g, `--font-family: ${FONT};`)
    .replace(/font-feature-settings: "cv02", "cv03", "cv04", "cv11";/g, 'font-feature-settings: normal;')
    // the Inter faces are no longer used; the apps load Lato from voror-theme.css
    .replace(/@font-face\s*\{[^}]*Inter var[^}]*\}\s*/g, '')
  const header = `/* Voror theme for PrimeVue 3, generated from PrimeVue's ${from} by D:\\VHP\\voror\\themes\\ui\\primevue3\\build-themes.mjs (run D:\\VHP\\voror\\themes\\sync.sh). Don't edit: change the script and sync again. */\n`
  const dest = join(dir, to)
  mkdirSync(dest, { recursive: true })
  writeFileSync(join(dest, 'theme.css'), header + css)
  console.log(`${to}/theme.css: ${n} colours replaced`)
}

build('aura-light-blue', 'voror-light', light)
build('aura-dark-blue', 'voror-dark', dark)
