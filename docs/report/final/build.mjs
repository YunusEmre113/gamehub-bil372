// rapor.md -> rapor.html -> GameHub_Son_Rapor.pdf
// Kullanim (repo kokunden):  node docs/report/final/build.mjs
// Node 22+ ve Chromium tabanli bir tarayici gerekir (bkz. cdp.mjs); ek npm paketi yoktur.
//
// Desteklenen Markdown alt kumesi: basliklar, paragraf, "-" ve "1." listeleri, tablolar, ``` kod bloklari,
// tek basina satirda ![alt yazi](resim), satir ici **kalin** *italik* `kod` [bag](url), ham <div> bloklari.
// Yonergeler (tek satir):
//   <<toc>>  <<pagebreak>>
//   <<include:yol|dil>>                      dosyanin tamami
//   <<include:yol|dil|ilk satir icerir|bu satirdan once dur>>
//   <<result:yol|satir sayisi|sutun,sutun>>  mysql tablo ciktisindan secili sutunlar
//   <<plan:blok adi|satir sayisi>>           task017_plans.txt icinden EXPLAIN ANALYZE satirlari
import { readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'
import { openBrowser } from './cdp.mjs'

const HERE = dirname(fileURLToPath(import.meta.url))
const REPO = resolve(HERE, '../../..')
const SOURCE = join(HERE, 'rapor.md')
const HTML = join(HERE, 'rapor.html')
const PDF = join(HERE, 'GameHub_Son_Rapor.pdf')

const read = (path) => readFileSync(join(REPO, path), 'utf8').replace(/^﻿/, '').replace(/\r\n/g, '\n')
const escapeHtml = (value) => value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')

function inline(text) {
  const codes = []
  let out = text.replace(/`([^`]+)`/g, (_, code) => { codes.push(code); return `\u0000${codes.length - 1}\u0000` })
  out = escapeHtml(out)
    .replace(/&lt;br&gt;/g, '<br>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|[\s(])\*([^*\s][^*]*)\*/g, '$1<em>$2</em>')
    .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2">$1</a>')
  return out.replace(/\u0000(\d+)\u0000/g, (_, i) => `<code>${escapeHtml(codes[Number(i)])}</code>`)
}

function includeBlock(argument) {
  const [path, language, from, until] = argument.split('|')
  let lines = read(path).trimEnd().split('\n')
  if (from) {
    const start = lines.findIndex((line) => line.includes(from))
    if (start < 0) throw new Error(`include: "${from}" bulunamadi (${path})`)
    const rest = lines.slice(start + 1).findIndex((line) => until && line.includes(until))
    if (until && rest < 0) throw new Error(`include: "${until}" bulunamadi (${path})`)
    lines = lines.slice(start, until ? start + 1 + rest : undefined)
    while (lines.length && !lines.at(-1).trim()) lines.pop()
  }
  return `<div class="source">${escapeHtml(path)}</div><pre class="${language || ''}"><code>${escapeHtml(lines.join('\n'))}</code></pre>`
}

function resultTable(argument) {
  const [path, count, columns] = argument.split('|')
  const rows = read(path).split('\n').filter((line) => line.startsWith('|'))
    .map((line) => line.slice(1, -1).split('|').map((cell) => cell.trim()))
  const header = rows[0]
  const picked = columns.split(',').map((name) => {
    const index = header.indexOf(name.trim())
    if (index < 0) throw new Error(`result: sutun yok: ${name} (${path})`)
    return index
  })
  const data = rows.slice(1).filter((row) => row.join('|') !== header.join('|')).slice(0, Number(count))
  const numeric = (value) => /^-?\d+(\.\d+)?$/.test(value)
  return `<table class="result"><thead><tr>${picked.map((i) => `<th>${header[i]}</th>`).join('')}</tr></thead><tbody>${
    data.map((row) => `<tr>${picked.map((i) => `<td class="${numeric(row[i]) ? 'num' : ''}">${escapeHtml(row[i])}</td>`).join('')}</tr>`).join('')
  }</tbody></table>`
}

function planBlock(argument) {
  const [name, count] = argument.split('|')
  const block = read('database/benchmarks/task017_plans.txt').split('===== ')
    .find((part) => part.startsWith(`${name} =====`))
  if (!block) throw new Error(`plan: blok yok: ${name}`)
  const lines = block.split('\n').filter((line) => line.trim().startsWith('->'))
    .slice(0, Number(count)).map((line) => (line.length > 150 ? `${line.slice(0, 147)}...` : line))
  return `<div class="source">EXPLAIN ANALYZE — ${escapeHtml(name)}</div><pre class="plan"><code>${escapeHtml(lines.join('\n'))}</code></pre>`
}

function slug(text, index) {
  return `s${index}-${text.toLowerCase().replace(/[^a-z0-9ğüşıöç]+/g, '-')}`
}

export function convert(markdown) {
  const lines = markdown.replace(/\r\n/g, '\n').split('\n')
  const out = []
  const headings = []
  let i = 0
  const cells = (line) => line.trim().replace(/^\||\|$/g, '').split(/(?<!\\)\|/).map((c) => c.trim().replace(/\\\|/g, '|'))
  while (i < lines.length) {
    const line = lines[i]
    let match
    if (!line.trim()) { i += 1; continue }
    if ((match = line.match(/^<<(\w+)(?::(.*))?>>$/))) {
      const [, command, argument] = match
      if (command === 'toc') out.push('<<TOC>>')
      else if (command === 'pagebreak') out.push('<div class="pagebreak"></div>')
      else if (command === 'include') out.push(includeBlock(argument))
      else if (command === 'result') out.push(resultTable(argument))
      else if (command === 'plan') out.push(planBlock(argument))
      else throw new Error(`Bilinmeyen yonerge: ${command}`)
      i += 1
    } else if (line.startsWith('<div')) {
      const block = []
      let depth = 0
      do {
        const current = lines[i]
        depth += (current.match(/<div\b/g) || []).length - (current.match(/<\/div>/g) || []).length
        block.push(current)
        i += 1
      } while (depth > 0 && i < lines.length)
      if (depth !== 0) throw new Error('Kapanmayan <div> blogu')
      out.push(block.join('\n'))
    } else if (line.startsWith('```')) {
      const block = []
      i += 1
      while (i < lines.length && !lines[i].startsWith('```')) { block.push(lines[i]); i += 1 }
      i += 1
      out.push(`<pre><code>${escapeHtml(block.join('\n'))}</code></pre>`)
    } else if ((match = line.match(/^(#{1,4})\s+(.*)$/))) {
      const level = match[1].length
      const id = slug(match[2], headings.length)
      if ((level === 2 || level === 3) && match[2] !== 'İçindekiler') headings.push({ level, id, text: match[2] })
      out.push(`<h${level} id="${id}">${inline(match[2])}</h${level}>`)
      i += 1
    } else if ((match = line.match(/^!\[([^\]]*)\]\(([^)|]+)(?:\|(\w+))?\)$/))) {
      out.push(`<figure class="${match[3] || ''}"><img src="${match[2]}" alt="${escapeHtml(match[1])}"><figcaption>${inline(match[1])}</figcaption></figure>`)
      i += 1
    } else if (line.startsWith('|')) {
      const rows = []
      while (i < lines.length && lines[i].startsWith('|')) { rows.push(lines[i]); i += 1 }
      const head = cells(rows[0])
      const body = rows.slice(2).map(cells)
      out.push(`<table><thead><tr>${head.map((c) => `<th>${inline(c)}</th>`).join('')}</tr></thead><tbody>${
        body.map((row) => `<tr>${row.map((c) => `<td>${inline(c)}</td>`).join('')}</tr>`).join('')}</tbody></table>`)
    } else if (/^(-|\d+\.)\s+/.test(line)) {
      const ordered = /^\d+\./.test(line)
      const start = ordered ? Number(line.match(/^(\d+)/)[1]) : 1
      const items = []
      while (i < lines.length && (/^(-|\d+\.)\s+/.test(lines[i]) || /^ {2,}\S/.test(lines[i]))) {
        if (/^ {2,}\S/.test(lines[i])) items[items.length - 1] += ` ${lines[i].trim()}`
        else items.push(lines[i].replace(/^(-|\d+\.)\s+/, ''))
        i += 1
      }
      const tag = ordered ? 'ol' : 'ul'
      out.push(`<${tag}${ordered && start > 1 ? ` start="${start}"` : ''}>${items.map((t) => `<li>${inline(t)}</li>`).join('')}</${tag}>`)
    } else {
      const paragraph = []
      while (i < lines.length && lines[i].trim() && !/^(#|\||```|<|!\[|-\s|\d+\.\s)/.test(lines[i])) {
        paragraph.push(lines[i].trim())
        i += 1
      }
      if (!paragraph.length) { paragraph.push(line.trim()); i += 1 }
      out.push(`<p>${inline(paragraph.join(' '))}</p>`)
    }
  }
  const toc = `<nav class="toc">${headings.map((h) => `<a class="l${h.level}" href="#${h.id}">${inline(h.text)}</a>`).join('')}</nav>`
  return out.join('\n').replace('<<TOC>>', toc)
}

const CSS = `
@page { size: A4; margin: 18mm 17mm 18mm 17mm; }
* { box-sizing: border-box; }
body { font-family: 'Segoe UI', Calibri, Arial, sans-serif; font-size: 10.3pt; line-height: 1.45; color: #111; margin: 0; }
h1 { font-size: 22pt; margin: 0 0 8pt; }
h2 { font-size: 15pt; margin: 16pt 0 7pt; padding-bottom: 3pt; border-bottom: 1.5pt solid #1f3a8a; color: #1f3a8a; break-after: avoid; }
h3 { font-size: 12pt; margin: 12pt 0 5pt; color: #1f3a8a; break-after: avoid; }
h4 { font-size: 10.8pt; margin: 9pt 0 4pt; break-after: avoid; }
p { margin: 0 0 6pt; text-align: justify; }
ul, ol { margin: 0 0 7pt; padding-left: 18pt; }
li { margin-bottom: 2pt; }
table { width: 100%; border-collapse: collapse; margin: 3pt 0 9pt; font-size: 8.8pt; }
th, td { border: 0.6pt solid #9ca3af; padding: 2.5pt 4.5pt; text-align: left; vertical-align: top; }
th { background: #e8eefc; }
tr { break-inside: avoid; }
td.num { text-align: right; white-space: nowrap; }
table.result { font-size: 8.2pt; }
code { font-family: Consolas, 'Courier New', monospace; font-size: 0.92em; background: #f3f4f6; padding: 0 2px; }
pre { background: #f6f8fa; border: 0.6pt solid #d1d5db; padding: 6pt 8pt; font-size: 7.6pt; line-height: 1.32; margin: 0 0 9pt; white-space: pre-wrap; word-break: break-word; }
pre code { background: none; padding: 0; font-size: inherit; }
pre.plan { font-size: 6.6pt; }
.source { font-size: 7.5pt; color: #6b7280; margin-bottom: 1pt; break-after: avoid; }
figure { margin: 6pt 0 10pt; text-align: center; break-inside: avoid; }
figure img { max-width: 100%; max-height: 105mm; border: 0.6pt solid #d1d5db; }
@page wide { size: A4 landscape; margin: 11mm 12mm 14mm 12mm; }
figure.diagram { page: wide; break-before: page; break-after: page; margin: 0; }
figure.diagram img { max-height: 162mm; max-width: 100%; border: none; }
figure.small img { max-width: 78%; max-height: 80mm; }
figcaption { font-size: 8.6pt; color: #374151; margin-top: 3pt; }
a { color: #1f3a8a; text-decoration: none; }
.pagebreak { break-before: page; }
.cover { height: 250mm; display: flex; flex-direction: column; justify-content: center; text-align: center; }
.cover .uni { font-size: 13pt; font-weight: 600; margin-bottom: 4pt; }
.cover .course { font-size: 11pt; color: #374151; margin-bottom: 55pt; }
.cover .name { font-size: 36pt; font-weight: 700; color: #1f3a8a; letter-spacing: 2pt; }
.cover .sub { font-size: 14pt; margin: 4pt 0 2pt; }
.cover .kind { font-size: 13pt; font-weight: 600; margin-bottom: 70pt; }
.cover .meta { font-size: 11pt; line-height: 1.9; }
.toc a { display: block; padding: 1pt 0; border-bottom: 0.4pt dotted #cbd5e1; color: #111; }
.toc a.l2 { font-weight: 600; margin-top: 3pt; }
.toc a.l3 { padding-left: 16pt; font-size: 9.2pt; }
`

async function main() {
  const body = convert(readFileSync(SOURCE, 'utf8'))
  writeFileSync(HTML, `<!doctype html><html lang="tr"><head><meta charset="utf-8"><title>GameHub - BİL372 Proje Son Raporu</title><style>${CSS}</style></head><body>${body}</body></html>\n`, 'utf8')
  const browser = await openBrowser()
  try {
    await browser.goto(pathToFileURL(HTML).href)
    const broken = await browser.evaluate(`Promise.all([...document.images].map((img) => img.decode().then(() => null, () => img.getAttribute('src')))).then((list) => list.filter(Boolean))`)
    if (broken.length) throw new Error(`Yuklenemeyen gorsel: ${broken.join(', ')}`)
    const pdf = await browser.pdf({
      printBackground: true,
      preferCSSPageSize: true,
      displayHeaderFooter: true,
      headerTemplate: '<span></span>',
      footerTemplate: '<div style="width:100%;font-size:8px;color:#6b7280;padding:0 17mm;display:flex;justify-content:space-between;font-family:Segoe UI,Arial"><span>BİL372 · GameHub · Son Rapor</span><span class="pageNumber"></span></div>',
    })
    writeFileSync(PDF, pdf)
    console.log(`PDF yazildi: ${PDF} (${(pdf.length / 1024).toFixed(0)} KB)`)
  } finally {
    await browser.close()
  }
}

await main()
