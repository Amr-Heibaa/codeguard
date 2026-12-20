// Drives the real CodeGuard UI (localhost:5173 + API 127.0.0.1:8080) and records it.
// Usage: node record.cjs <recDir> <repoDir> [dry]
// Env: PW_PATH = path to the playwright package, CHROME_EXE = Chromium executable.
// recDir needs title.html, durations.json (from tts.ps1) and slide09.png / slide12.png
// (deck slides exported at 1920x1080). Start the API JAR and `npm run dev` first.
// Then: python mux.py <ffmpeg.exe> in recDir.
const path = require('path')
const fs = require('fs')
const { chromium } = require(process.env.PW_PATH)

const [recDir, repo, dry] = process.argv.slice(2)
const DRY = dry === 'dry'
const durs = DRY ? {} : JSON.parse(fs.readFileSync(path.join(recDir, 'durations.json'), 'utf8'))
const exportsDir = path.join(recDir, 'exports')
fs.mkdirSync(exportsDir, { recursive: true })
const fileUrl = (p) => 'file:///' + p.replace(/\\/g, '/')
const sleep = (ms) => new Promise((r) => setTimeout(r, DRY ? Math.min(ms, 300) : ms))

;(async () => {
  const browser = await chromium.launch({ executablePath: process.env.CHROME_EXE })
  const context = await browser.newContext({
    viewport: { width: 1280, height: 720 },
    deviceScaleFactor: 1.5,
    acceptDownloads: true,
    ...(DRY ? {} : { recordVideo: { dir: path.join(recDir, 'video'), size: { width: 1280, height: 720 } } }),
  })
  const page = await context.newPage()
  const t0 = Date.now()
  const timeline = []
  const log = {}
  const external = []
  await context.route(/kaspersky-labs\.com/, (r) => r.abort())
  page.on('request', (r) => { if (!/^(http:\/\/(localhost|127\.0\.0\.1)|file:|data:|blob:)/.test(r.url())) external.push(r.url()) })

  async function seg(id, fn) {
    const start = Date.now()
    timeline.push({ id, start: (start - t0) / 1000 })
    await fn()
    const target = (durs[id] ?? 0) * 1000 + 700
    const left = target - (Date.now() - start)
    if (left > 0) await sleep(left)
    console.log(id, 'done at', ((Date.now() - t0) / 1000).toFixed(1), 's')
  }
  const app = 'http://localhost:5173'
  const nav = (name) => page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name }).click()
  const scroll = async (dy, steps = 6) => { for (let i = 0; i < steps; i++) { await page.mouse.wheel(0, dy / steps); await sleep(150) } }
  const editorEnd = async () => { await page.locator('.monaco-editor .view-lines').click(); await page.keyboard.press('Control+End') }
  const upload = async (rel) => {
    const [chooser] = await Promise.all([page.waitForEvent('filechooser'), page.getByRole('button', { name: 'Upload .java' }).click()])
    await chooser.setFiles(path.join(repo, rel))
  }
  const analyze = async () => {
    await page.getByRole('button', { name: 'Analyze', exact: true }).click()
    await page.getByRole('region', { name: 'Analysis result' }).waitFor({ timeout: 30000 })
  }

  await seg('00', async () => { await page.goto(fileUrl(path.join(recDir, 'title.html'))) })

  await seg('01', async () => {
    await page.goto(app + '/')
    await page.getByRole('heading', { name: 'Editor' }).waitFor()
  })

  await seg('02', async () => {
    await sleep(1500)
    await upload('samples/valid/CorrectedVariables.java')
    await sleep(3000)
    await page.getByTestId('source-size').hover()
    await sleep(2500)
    await editorEnd(); await page.keyboard.type('\n// edit', { delay: 120 }); await sleep(1500)
    for (let i = 0; i < 8; i++) { await page.keyboard.press('Backspace'); await sleep(80) }
    await sleep(1500)
    const name = page.getByLabel('File name')
    await name.fill('bad.txt'); await sleep(5000)
    log.invalidName = await page.locator('#file-name-error').innerText()
    log.analyzeDisabledForBadName = await page.getByRole('button', { name: 'Analyze', exact: true }).isDisabled()
    await name.fill('CorrectedVariables.java')
  })

  await seg('03', async () => {
    await page.getByRole('button', { name: 'Load sample' }).click(); await sleep(2500)
    await analyze(); await sleep(1500)
    const r = page.getByRole('region', { name: 'Analysis result' })
    log.sampleResultHeader = (await r.innerText()).split('\n').slice(0, 4).join(' | ')
    await r.scrollIntoViewIfNeeded(); await sleep(2500)
    await scroll(500, 8); await sleep(4000); await scroll(500, 8)
  })

  await seg('04', async () => {
    await nav('Dashboard'); await sleep(2500)
    log.dashboardTotal = await page.getByTestId('total').innerText()
    log.byCategory = await page.getByLabel('By category').innerText()
    const chip = (label) => page.getByRole('region', { name: 'Filters' }).getByRole('button', { name: new RegExp('^' + label + ' \\d') })
    await chip('HIGH').click(); await sleep(2500); log.highShown = await page.getByTestId('shown').innerText()
    await chip('HIGH').click(); await sleep(1200)
    await chip('Logic').click(); await sleep(2500); log.logicShown = await page.getByTestId('shown').innerText()
    await chip('Logic').click(); await chip('Quality').click(); await sleep(2500); log.qualityShown = await page.getByTestId('shown').innerText()
    await page.getByRole('button', { name: 'Reset filters' }).click(); await sleep(1000)
    const findings = page.getByRole('region', { name: 'Findings' }).getByRole('button')
    const log07 = findings.filter({ hasText: 'LOG-07' })
    const target = (await log07.count()) ? log07.first() : findings.first()
    await target.scrollIntoViewIfNeeded(); await target.click(); await sleep(1000)
    const details = page.getByRole('region', { name: 'Finding details' })
    await details.scrollIntoViewIfNeeded()
    log.selectedFinding = (await details.innerText()).split('\n').slice(0, 2).join(' | ')
    await sleep(6000)
    await details.getByRole('button', { name: /editor/i }).click(); await sleep(4000)
  })

  await seg('05', async () => {
    await nav('Rules'); await sleep(2500)
    log.rulesPage = (await page.locator('main').innerText()).slice(0, 300)
    await scroll(900, 10); await sleep(3000); await scroll(900, 10); await sleep(3000); await scroll(1200, 10)
  })

  await seg('06', async () => {
    await nav('Editor'); await sleep(1500)
    await upload('samples/syntax/MissingSemicolon.java'); await sleep(3000)
    await analyze(); await sleep(1000)
    const r = page.getByRole('region', { name: 'Analysis result' })
    log.partialResult = (await r.innerText()).slice(0, 600)
    await r.scrollIntoViewIfNeeded(); await sleep(4000); await scroll(400, 6)
  })

  await seg('07', async () => {
    await sleep(2000)
    await editorEnd(); await page.keyboard.type(' ', { delay: 100 }); await sleep(2000)
    log.resultAfterEdit = await page.getByRole('region', { name: 'Analysis result' }).count()
    await nav('Reports'); await sleep(2000)
    log.htmlDisabledWhenStale = await page.getByRole('button', { name: 'Download HTML' }).isDisabled()
    log.jsonDisabledWhenStale = await page.getByRole('button', { name: 'Download JSON' }).isDisabled()
  })

  await seg('08', async () => {
    await nav('Editor'); await page.getByRole('button', { name: 'Load sample' }).click(); await sleep(1500)
    await analyze(); await sleep(1500)
    await nav('Reports'); await sleep(2500)
    await scroll(1200, 10); await sleep(2000); await scroll(-1200, 6)
    for (const kind of ['HTML', 'JSON']) {
      const [dl] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'Download ' + kind }).click()])
      const out = path.join(exportsDir, dl.suggestedFilename())
      await dl.saveAs(out); log['export' + kind] = out; await sleep(1500)
    }
    const viewer = page
    await viewer.goto(fileUrl(log.exportHTML)); await sleep(3500); await scroll(1500, 10); await sleep(3000)
    await viewer.goto(fileUrl(log.exportJSON)); await sleep(5000)
  })

  await seg('09', async () => { await page.goto(fileUrl(path.join(recDir, 'slide09.png'))) })
  await seg('10', async () => { await page.goto(fileUrl(path.join(recDir, 'slide12.png'))) })
  await sleep(1500)

  log.externalRequests = external
  const video = page.video()
  await context.close(); await browser.close()
  if (video) log.videoFile = await video.path()
  fs.writeFileSync(path.join(recDir, DRY ? 'dry-log.json' : 'log.json'), JSON.stringify(log, null, 2))
  fs.writeFileSync(path.join(recDir, 'timeline.json'), JSON.stringify(timeline, null, 2))
  console.log(JSON.stringify(log, null, 2))
})().catch((e) => { console.error(e); process.exit(1) })
