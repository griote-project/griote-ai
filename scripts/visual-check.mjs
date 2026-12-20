// Opens the app in the installed Chrome, walks the main flows at three widths and in both
// themes, saves screenshots to docs/screenshots and fails on console errors, horizontal
// overflow and touch targets smaller than 44px on mobile.
// Usage: `pnpm build && pnpm start` (or `pnpm dev`) in another terminal, then
// `pnpm visual-check [baseUrl]`.
import { mkdir, rm } from "node:fs/promises"
import { chromium } from "@playwright/test"

const BASE = process.argv[2] ?? process.env.BASE_URL ?? "http://localhost:3000"
const OUT = new URL("../docs/screenshots/", import.meta.url).pathname
const QUESTION = "Comment évaluer un modèle de détection de maladies du manioc sur smartphone ?"
const DEVICES = {
  desktop: { viewport: { width: 1440, height: 900 } },
  tablet: { viewport: { width: 834, height: 1112 }, hasTouch: true },
  mobile: { viewport: { width: 390, height: 844 }, hasTouch: true, isMobile: true },
}
const MIN_TOUCH = 44

await rm(OUT, { recursive: true, force: true })
await mkdir(OUT, { recursive: true })
const browser = await chromium.launch({ channel: "chrome" })
const problems = []

async function open(label, device, theme) {
  const context = await browser.newContext({ ...DEVICES[device], colorScheme: theme, deviceScaleFactor: 2, locale: "fr-FR" })
  await context.grantPermissions(["clipboard-read", "clipboard-write"], { origin: BASE })
  const page = await context.newPage()
  page.on("console", (message) => {
    if (message.type() === "error") problems.push(`[${label}] console: ${message.text()} ${message.location().url ?? ""}`.trim())
  })
  page.on("response", (response) => {
    if (response.status() >= 400) problems.push(`[${label}] HTTP ${response.status()} ${response.url()}`)
  })
  page.on("pageerror", (error) => problems.push(`[${label}] page error: ${error.message}`))
  return { context, page }
}

async function shot(page, file, { fullPage = false } = {}) {
  await page.locator("main").first().waitFor()
  await page.evaluate(() => document.fonts.ready)
  await page.waitForTimeout(400)
  await page.screenshot({ path: `${OUT}${file}.png`, caret: "initial", fullPage })
  console.log("saved", file)
}

async function checkOverflow(page, label) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
  if (overflow > 0) problems.push(`[${label}] horizontal overflow of ${overflow}px`)
}

// Controls a thumb has to hit. Links inside the answer text are read, not tapped as controls.
async function checkTouchTargets(page, label) {
  const small = await page.evaluate((min) => {
    const visible = (element) => {
      const box = element.getBoundingClientRect()
      const style = getComputedStyle(element)
      return box.width > 0 && box.height > 0 && style.visibility !== "hidden" && !element.closest("[inert], [aria-hidden=true], .answer, .sr-only")
    }
    return [...document.querySelectorAll("button, a[href], [role=button], textarea")]
      .filter(visible)
      .map((element) => ({ element, box: element.getBoundingClientRect() }))
      .filter(({ box }) => box.height < min && box.width < min * 4)
      .map(({ element, box }) => `${element.tagName.toLowerCase()} "${(element.getAttribute("aria-label") ?? element.textContent ?? "").trim().slice(0, 40)}" ${Math.round(box.width)}×${Math.round(box.height)}`)
  }, MIN_TOUCH)
  for (const item of small) problems.push(`[${label}] touch target under ${MIN_TOUCH}px: ${item}`)
}

const scroller = (page) => page.locator("main [class*='overflow-y-auto']").first()

async function ask(page, question) {
  await page.getByRole("textbox", { name: "Votre question" }).fill(question)
  await page.getByRole("button", { name: "Envoyer" }).click()
  await page.waitForURL(/\/c\//)
}

for (const device of Object.keys(DEVICES)) {
  for (const theme of device === "desktop" ? ["light", "dark"] : ["light"]) {
    const label = `${device}-${theme}`
    const { context, page } = await open(label, device, theme)

    // Home
    await page.goto(`${BASE}/`, { waitUntil: "domcontentloaded" })
    await shot(page, `01-accueil-${label}`)
    await checkOverflow(page, `${label} home`)
    if (device === "mobile") await checkTouchTargets(page, `${label} home`)

    // Ask: the answer streams, then the links arrive
    await ask(page, QUESTION)
    // aria-busy holds for the whole reply; the "rédige sa réponse…" label only until the first words
    await page.locator("article[aria-busy=true] .answer").waitFor()
    await page.screenshot({ path: `${OUT}02-reponse-en-cours-${label}.png`, caret: "initial" })
    console.log("saved", `02-reponse-en-cours-${label}`)
    await page.getByRole("region", { name: "Liens utiles" }).waitFor({ timeout: 30_000 })
    await checkOverflow(page, `${label} conversation`)
    await scroller(page).evaluate((element) => element.scrollTo({ top: 0 }))
    await shot(page, `03-reponse-debut-${label}`)
    await scroller(page).evaluate((element) => element.scrollTo({ top: element.scrollHeight }))
    await shot(page, `04-reponse-fin-${label}`)
    if (device === "mobile") await checkTouchTargets(page, `${label} conversation`)

    // History survives a reload
    await page.reload({ waitUntil: "domcontentloaded" })
    await page.getByRole("region", { name: "Liens utiles" }).waitFor()
    if (device === "mobile") await page.getByRole("button", { name: "Ouvrir le menu" }).click()
    const history = page.getByRole("navigation", { name: "Historique des conversations" })
    await history.getByRole("link").first().waitFor()
    if ((await history.getByRole("link").count()) !== 1) problems.push(`[${label}] expected one conversation in the history`)

    if (device === "mobile") {
      await shot(page, `05-menu-${label}`)
      if (device === "mobile") await checkTouchTargets(page, `${label} drawer`)
      await page.getByRole("button", { name: "Fermer le menu" }).click()
    }

    if (device === "desktop" && theme === "light") {
      // Copy, then delete through the confirmation dialog
      await page.getByRole("button", { name: "Copier la réponse" }).click()
      await page.getByRole("button", { name: "Réponse copiée" }).waitFor()
      const copied = await page.evaluate(() => navigator.clipboard.readText())
      if (!copied.includes("Griote Project") || copied.includes("##")) problems.push(`[${label}] copied text is not plain text`)

      await page.getByRole("button", { name: "Plus d'actions" }).click()
      await page.getByRole("menuitem", { name: "Supprimer la conversation" }).click()
      await shot(page, `06-supprimer-${label}`)
      await page.getByRole("dialog").getByRole("button", { name: "Supprimer" }).click()
      await page.waitForURL(`${BASE}/`)
      await page.getByText("Vos conversations apparaîtront ici").waitFor()

      // Unknown conversation
      await page.goto(`${BASE}/c/inconnue`, { waitUntil: "domcontentloaded" })
      await page.getByRole("heading").first().waitFor()
      await shot(page, `07-introuvable-${label}`)

      // Collapsed sidebar
      await page.goto(`${BASE}/`, { waitUntil: "domcontentloaded" })
      await page.getByRole("button", { name: "Masquer la barre latérale" }).click()
      await shot(page, `08-barre-masquee-${label}`)
    }

    await context.close()
  }
}

await browser.close()

if (problems.length) {
  console.error(`\n${problems.length} problem(s):\n${problems.join("\n")}`)
  process.exit(1)
}
console.log("\nNo console errors, no horizontal overflow, mobile touch targets of 44px or more.")
