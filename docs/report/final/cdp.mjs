// Chromium tabanli bir tarayiciyi (Brave/Chrome/Edge) DevTools protokolu ile surer.
// Ek npm paketi yok: Node 22+ icindeki fetch ve WebSocket kullanilir.
// Tarayici yolu: BROWSER_PATH ortam degiskeni ya da asagidaki bilinen konumlar.
import { spawn } from 'node:child_process'
import { existsSync, mkdtempSync, readFileSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const CANDIDATES = [
  process.env.BROWSER_PATH,
  'C:/Program Files/BraveSoftware/Brave-Browser/Application/brave.exe',
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Microsoft/Edge/Application/msedge.exe',
  '/usr/bin/google-chrome',
  '/usr/bin/chromium',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
]

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

export async function openBrowser() {
  const executable = CANDIDATES.find((path) => path && existsSync(path))
  if (!executable) throw new Error('Chromium tabanli tarayici bulunamadi; BROWSER_PATH tanimlayin.')
  const profile = mkdtempSync(join(tmpdir(), 'gamehub-report-'))
  const child = spawn(executable, [
    '--headless=new', '--disable-gpu', '--hide-scrollbars', '--no-first-run', '--no-default-browser-check',
    '--allow-file-access-from-files', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank',
  ], { stdio: 'ignore' })

  let port
  for (let i = 0; i < 100 && !port; i += 1) {
    await sleep(200)
    try {
      port = readFileSync(join(profile, 'DevToolsActivePort'), 'utf8').split('\n')[0].trim()
    } catch { /* tarayici henuz hazir degil */ }
  }
  if (!port) {
    child.kill()
    throw new Error('Tarayici DevTools portu acilmadi.')
  }

  const targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()
  const page = targets.find((target) => target.type === 'page')
  const socket = new WebSocket(page.webSocketDebuggerUrl)
  await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject })

  let nextId = 0
  const pending = new Map()
  const waiters = []
  socket.onmessage = (event) => {
    const message = JSON.parse(event.data)
    if (message.id && pending.has(message.id)) {
      const { resolve, reject } = pending.get(message.id)
      pending.delete(message.id)
      if (message.error) reject(new Error(`${message.error.message} (${message.error.code})`))
      else resolve(message.result)
      return
    }
    for (const waiter of waiters.filter((w) => w.method === message.method)) {
      waiters.splice(waiters.indexOf(waiter), 1)
      waiter.resolve(message.params)
    }
  }
  const send = (method, params = {}) => new Promise((resolve, reject) => {
    nextId += 1
    pending.set(nextId, { resolve, reject })
    socket.send(JSON.stringify({ id: nextId, method, params }))
  })
  const once = (method) => new Promise((resolve) => waiters.push({ method, resolve }))

  await send('Page.enable')

  return {
    send,
    async goto(url) {
      const loaded = once('Page.loadEventFired')
      await send('Page.navigate', { url })
      await loaded
      await sleep(400)
    },
    async evaluate(expression) {
      const result = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })
      if (result.exceptionDetails) throw new Error(result.exceptionDetails.exception?.description || 'JS hatasi')
      return result.result.value
    },
    async viewport(width, height, scale = 1) {
      await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: scale, mobile: false })
    },
    async colorScheme(value) {
      await send('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-color-scheme', value }] })
    },
    async screenshot(clip) {
      const params = { format: 'png', captureBeyondViewport: true }
      if (clip) params.clip = { scale: 1, ...clip }
      return Buffer.from((await send('Page.captureScreenshot', params)).data, 'base64')
    },
    async pdf(options) {
      return Buffer.from((await send('Page.printToPDF', options)).data, 'base64')
    },
    sleep,
    async close() {
      try { await send('Browser.close') } catch { child.kill() }
      socket.close()
      await sleep(800)
      try { rmSync(profile, { recursive: true, force: true }) } catch { /* profil kilitli kalabilir */ }
    },
  }
}
