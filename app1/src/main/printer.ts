import { systemSettings } from './models'
import { app, BrowserWindow, shell } from 'electron'
import * as fs from 'fs'
import * as path from 'path'
import QRCode from 'qrcode'

// Clean Turkish characters for hardware compatibility
export function normalizeTurkishChars(text: string): string {
  if (!text) return ''
  return text
    .replace(/ğ/g, 'g').replace(/Ğ/g, 'G')
    .replace(/ı/g, 'i').replace(/İ/g, 'I')
    .replace(/ö/g, 'o').replace(/Ö/g, 'O')
    .replace(/ş/g, 's').replace(/Ş/g, 'S')
    .replace(/ü/g, 'u').replace(/Ü/g, 'U')
    .replace(/ç/g, 'c').replace(/Ç/g, 'C')
}

export function escapeHtml(str: any): string {
  if (str === null || str === undefined) return ''
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;')
}

let lastPrintSignature = ''
let lastPrintTime = 0
let isPrintingInProgress = false
const printQueue: Array<() => Promise<void>> = []
const PRINT_TIMEOUT_MS = 12000

export interface PrintResult {
  ok: boolean
  printerName?: string
  error?: string
  fallbackPdf?: string
  skippedDuplicate?: boolean
}

// Daily Order / Receipt Counter
let dailyReceiptDate = new Date().toLocaleDateString('tr-TR')
let dailyReceiptCounter = 0

function getNextOrderNumber(): string {
  const today = new Date().toLocaleDateString('tr-TR')
  if (today !== dailyReceiptDate) {
    dailyReceiptDate = today
    dailyReceiptCounter = 0
  }
  dailyReceiptCounter++
  return '#' + String(dailyReceiptCounter).padStart(3, '0')
}

function parseReceiptCustTag(rawNotes?: string): { customer: string | null; cleanNote: string } {
  let n = String(rawNotes || '')
  n = n.replace(/\[YENİ\]/g, '').trim()
  const m = /^\[([^\]]+)\]\s*(.*)$/.exec(n)
  if (m) {
    return { customer: m[1].trim(), cleanNote: m[2].trim() }
  }
  return { customer: null, cleanNote: n }
}

export async function printReceipt(
  customerName: string,
  time: string,
  items: any[],
  totalAmount: number,
  orderNote: string = "",
  waiterName: string = "",
  groupMembers?: any[]
): Promise<PrintResult> {
  const printerName = String(systemSettings["YAZICI_ADI"] || '').trim()
  if (!printerName) {
    const msg = 'App1 yazıcı seçili değil (Ayarlar -> Yazıcı).'
    console.warn('[PRINTER]', msg)
    return { ok: false, error: msg }
  }

  // Deduplication: prevent double prints of same receipt within 2 seconds (only after success)
  const itemsSignature = (items || []).map((it: any) => `${it.name}_${it.portion || ''}_${it.price}_${it.quantity ?? it.qty ?? 1}`).join('|')
  const signature = `${customerName}_${totalAmount}_${orderNote}_${itemsSignature}`
  const now = Date.now()

  if (signature === lastPrintSignature && (now - lastPrintTime) < 2000) {
    console.warn(`[PRINTER] Duplicate print request ignored for: ${customerName} (within ${now - lastPrintTime}ms)`)
    return { ok: false, printerName, skippedDuplicate: true, error: 'Aynı fiş 2 saniye içinde tekrar gönderildi.' }
  }

  const orderNo = getNextOrderNumber()

  // Process via FIFO queue to avoid overlapping BrowserWindow prints
  return await new Promise<PrintResult>((resolve) => {
    printQueue.push(async () => {
      try {
        const res = await printViaElectron(printerName, customerName, time, items, totalAmount, orderNote, waiterName, orderNo, groupMembers)
        if (res.ok) {
          lastPrintSignature = signature
          lastPrintTime = Date.now()
        }
        resolve(res)
      } catch (err: any) {
        resolve({ ok: false, printerName, error: err?.message || String(err) })
      }
    })
    processPrintQueue()
  })
}

async function processPrintQueue() {
  if (isPrintingInProgress || printQueue.length === 0) return
  isPrintingInProgress = true
  try {
    const job = printQueue.shift()
    if (job) {
      await job()
    }
  } catch (e) {
    console.error('[PRINTER] Job error:', e)
  } finally {
    isPrintingInProgress = false
    if (printQueue.length > 0) {
      setTimeout(processPrintQueue, 100)
    }
  }
}

interface OrderChannelInfo {
  channelLabel: string
  cleanCustomerName: string
  isDeliveryChannel: boolean
}

interface NoteRow {
  label: string
  value: string
  highlight?: boolean
}

const CHANNEL_WAITER_NAMES = new Set(['web beta', 'whatsapp', 'trendyol', 'yemeksepeti'])

function detectOrderChannel(customerName: string, waiterName: string): OrderChannelInfo {
  let cleanCustomerName = (customerName || '').trim()
  const waiterLower = (waiterName || '').trim().toLowerCase()

  const tagMatch = /\s*\((WEB|WA|TGO|YS)\)\s*$/i.exec(cleanCustomerName)
  const tag = tagMatch ? tagMatch[1].toUpperCase() : ''

  let channelLabel = ''
  if (tag === 'WEB' || waiterLower === 'web beta') {
    channelLabel = 'WEB SİPARİŞ'
  } else if (tag === 'WA' || waiterLower === 'whatsapp') {
    channelLabel = 'WHATSAPP'
  } else if (tag === 'TGO' || waiterLower === 'trendyol') {
    channelLabel = 'TRENDYOL GO'
  } else if (tag === 'YS' || waiterLower === 'yemeksepeti') {
    channelLabel = 'YEMEKSEPETİ'
  }

  if (channelLabel && tagMatch) {
    cleanCustomerName = cleanCustomerName.slice(0, tagMatch.index).trim()
  }

  return {
    channelLabel,
    cleanCustomerName: cleanCustomerName || (customerName || '').trim(),
    isDeliveryChannel: Boolean(channelLabel)
  }
}

function parseOrderNote(orderNote: string): NoteRow[] {
  const raw = (orderNote || '').trim()
  if (!raw) return []

  if (!raw.includes('|')) {
    const cleaned = raw.replace(/^not\s*:\s*/i, '').trim()
    return cleaned ? [{ label: 'Not', value: cleaned, highlight: true }] : []
  }

  const rows: NoteRow[] = []
  const parts = raw.split('|').map(p => p.trim()).filter(Boolean)

  for (const part of parts) {
    if (/^(gel al|paket servis|masa|restoranda)$/i.test(part)) {
      rows.push({ label: 'Teslimat', value: part })
    } else if (/^adres\s*:/i.test(part)) {
      const val = part.replace(/^adres\s*:\s*/i, '').trim()
      if (val) rows.push({ label: 'Adres', value: val })
    } else if (/^(tel|telefon)\s*:/i.test(part)) {
      const val = part.replace(/^(tel|telefon)\s*:\s*/i, '').trim()
      if (val) rows.push({ label: 'Tel', value: val })
    } else if (/^ödeme\s*:/i.test(part) || /nakit|kart|kapıda|online|havale|eft|sodexo|multinet|ticket|setcard/i.test(part)) {
      const val = part.replace(/^ödeme\s*:\s*/i, '').trim()
      if (val) rows.push({ label: 'Ödeme', value: val })
    } else if (/^not\s*:/i.test(part)) {
      const val = part.replace(/^not\s*:\s*/i, '').trim()
      if (val) rows.push({ label: 'Not', value: val, highlight: true })
    } else {
      rows.push({ label: 'Bilgi', value: part })
    }
  }

  return rows
}

function formatTl(value: number): string {
  return Number(value || 0).toFixed(2).replace('.', ',') + ' TL'
}

function resolvePrinterName(
  requestedName: string,
  printers: Electron.PrinterInfo[]
): string | null {
  if (!printers || printers.length === 0) return null
  const exact = printers.find((p) => p.name === requestedName)
  if (exact) return exact.name

  const reqLower = requestedName.trim().toLowerCase()
  const caseMatch = printers.find((p) => p.name.trim().toLowerCase() === reqLower)
  if (caseMatch) return caseMatch.name

  const isVirtual = (name: string) => /pdf|xps|onenote|fax/i.test(name)
  const reqIsVirtual = isVirtual(reqLower)
  const prefixMatch = printers.find((p) => {
    const pLower = p.name.trim().toLowerCase()
    if (!reqIsVirtual && isVirtual(pLower)) return false
    return pLower.startsWith(reqLower) || reqLower.startsWith(pLower)
  })
  return prefixMatch ? prefixMatch.name : null
}

async function printViaElectron(
  printerName: string,
  customerName: string,
  time: string,
  items: any[],
  totalAmount: number,
  orderNote: string = "",
  waiterName: string = "",
  orderNo: string = "",
  groupMembers?: any[]
): Promise<PrintResult> {
  const is80mm = systemSettings["RECEIPT_PAPER_WIDTH"] === '80mm'
  const receiptWidth = is80mm ? '70mm' : '48mm'

  return new Promise<PrintResult>(async (resolve) => {
    let settled = false
    let timeoutHandle: NodeJS.Timeout | null = null
    const win = new BrowserWindow({
      show: false,
      webPreferences: {
        nodeIntegration: false,
        contextIsolation: true,
        sandbox: true
      }
    })

    const finish = (result: PrintResult) => {
      if (settled) return
      settled = true
      if (timeoutHandle) {
        clearTimeout(timeoutHandle)
        timeoutHandle = null
      }
      try {
        if (!win.isDestroyed()) win.destroy()
      } catch (e) {}
      resolve(result)
    }

    timeoutHandle = setTimeout(() => {
      console.error(`[PRINTER] Print timeout after ${PRINT_TIMEOUT_MS}ms for: ${customerName} (${printerName})`)
      finish({
        ok: false,
        printerName,
        error: `Yazdırma zaman aşımına uğradı (${PRINT_TIMEOUT_MS / 1000}s). Yazıcı çevrimdışı veya spooler takılmış olabilir.`
      })
    }, PRINT_TIMEOUT_MS)

    let availablePrinters: Electron.PrinterInfo[] = []
    try {
      availablePrinters = await win.webContents.getPrintersAsync()
    } catch (e) {
      console.warn('[PRINTER] getPrintersAsync failed:', e)
    }
    const resolvedPrinterName = resolvePrinterName(printerName, availablePrinters)
    if (!resolvedPrinterName) {
      const availableNames = availablePrinters.map((p) => p.name)
      const errMsg = `Seçili yazıcı Windows'ta bulunamadı: ${printerName} (Mevcut: ${availableNames.join(', ') || 'yok'})`
      console.error('[PRINTER]', errMsg)
      finish({ ok: false, printerName, error: errMsg })
      return
    }
    const receiptTitle = systemSettings["RECEIPT_HEADER_TITLE"] || 'VANTAGE'
    const subheader = systemSettings["RECEIPT_SUBHEADER"] || ''
    const rawFooterText = systemSettings["RECEIPT_FOOTER_TEXT"] !== undefined ? systemSettings["RECEIPT_FOOTER_TEXT"] : 'AFIYET OLSUN'
    const footerText = rawFooterText === 'AFIYET OLSUN' ? 'AFİYET OLSUN' : rawFooterText
    const wifiInfo = systemSettings["RECEIPT_WIFI_INFO"] || ''
    const instagram = systemSettings["RECEIPT_INSTAGRAM"] || ''
    const showWaiter = systemSettings["RECEIPT_SHOW_WAITER"] !== false
    const showOrderNo = systemSettings["RECEIPT_SHOW_ORDER_NO"] !== false
    const fontSizeMode = systemSettings["RECEIPT_FONT_SIZE"] || 'normal'
    const copies = Number(systemSettings["RECEIPT_COPIES"]) || 1
    const qrUrl = systemSettings["RECEIPT_QR_CODE_URL"] || ''

    let baseFontSize = is80mm ? 14 : 12
    let titleFontSize = is80mm ? 24 : 20
    let totalFontSize = is80mm ? 20 : 17
    if (fontSizeMode === 'small') {
      baseFontSize = is80mm ? 12 : 11
      titleFontSize = is80mm ? 20 : 18
      totalFontSize = is80mm ? 17 : 15
    } else if (fontSizeMode === 'large') {
      baseFontSize = is80mm ? 16 : 14
      titleFontSize = is80mm ? 28 : 22
      totalFontSize = is80mm ? 23 : 19
    }

    let qrImageHtml = ''
    if (qrUrl && qrUrl.trim()) {
      try {
        const qrDataUrl = await QRCode.toDataURL(qrUrl.trim(), { margin: 1, width: 110 })
        qrImageHtml = `
          <div style="text-align: center; margin-top: 8px;">
            <img src="${qrDataUrl}" style="width: 100px; height: 100px; display: inline-block;" />
          </div>
        `
      } catch (e) {
        console.error('[PRINTER] QR generation error:', e)
      }
    }

    const nowDate = new Date()
    const monthsTr = ['Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran', 'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık']
    const datePrefix = `${nowDate.getDate()} ${monthsTr[nowDate.getMonth()]}`
    const rawTime = (time || '').trim() || `${String(nowDate.getHours()).padStart(2, '0')}:${String(nowDate.getMinutes()).padStart(2, '0')}`
    const displayTime = rawTime.includes(',') || /[a-zA-ZçğıöşüÇĞİÖŞÜ]/.test(rawTime) ? rawTime : `${datePrefix}, ${rawTime}`

    const channelInfo = detectOrderChannel(customerName, waiterName)
    const parsedNoteRows = parseOrderNote(orderNote)
    const hasDeliveryFields = parsedNoteRows.some(r => r.label === 'Teslimat' || r.label === 'Adres' || r.label === 'Tel')
    const trimmedCustomer = (customerName || '').trim()
    const customerLabel = (channelInfo.isDeliveryChannel || hasDeliveryFields)
      ? `Müşteri: ${channelInfo.cleanCustomerName}`
      : (/^masa\b/i.test(trimmedCustomer) ? trimmedCustomer : `Masa: ${trimmedCustomer}`)

    const trimmedWaiter = (waiterName || '').trim()
    const shouldRenderWaiter = showWaiter && Boolean(trimmedWaiter) && !CHANNEL_WAITER_NAMES.has(trimmedWaiter.toLowerCase())

    const noteRowsHtml = parsedNoteRows.map((row) => {
      if (row.highlight) {
        return `<div class="note-row note-highlight"><b>${escapeHtml(row.label)}:</b> ${escapeHtml(row.value)}</div>`
      }
      return `<div class="note-row"><b>${escapeHtml(row.label)}:</b> ${escapeHtml(row.value)}</div>`
    }).join('')

    // HTML optimized for Thermal OS Drivers (58mm or 80mm)
    let html = `
      <!DOCTYPE html>
      <html>
      <head>
        <meta charset="utf-8">
        <title>Fis ${escapeHtml(orderNo || '')} ${escapeHtml(channelInfo.cleanCustomerName || '')}</title>
        <style>
          @page { margin: 0; }
          html, body {
            margin: 0;
            padding: 0;
            width: ${receiptWidth};
            background: #fff;
            color: #000;
          }
          .receipt {
            width: ${receiptWidth};
            margin: 0;
            padding: 2mm 2.5mm 3mm;
            box-sizing: border-box;
            font-family: 'Consolas', 'Courier New', monospace;
            font-size: ${baseFontSize}px;
            font-weight: 600;
            line-height: 1.3;
          }
          .header-title {
            text-align: center;
            font-size: ${titleFontSize}px;
            margin: 0 0 2px 0;
            font-weight: 900;
            letter-spacing: 0.6px;
          }
          .sub {
            text-align: center;
            font-size: ${Math.max(10, baseFontSize - 2)}px;
            font-weight: 600;
            margin-bottom: 4px;
          }
          .channel-badge {
            display: block;
            width: fit-content;
            max-width: 100%;
            border: 1.5px solid #000;
            padding: 2px 6px;
            margin: 4px auto 2px;
            font-size: ${Math.max(10, baseFontSize - 1)}px;
            font-weight: 800;
            letter-spacing: 0.4px;
            text-align: center;
          }
          .divider {
            border: none;
            border-top: 1.5px dashed #000;
            margin: 6px 0;
          }
          .meta-row {
            display: flex;
            justify-content: space-between;
            align-items: baseline;
            gap: 8px;
            font-weight: 700;
          }
          .order-no {
            white-space: nowrap;
            font-weight: 900;
          }
          .customer-line {
            font-size: ${baseFontSize + 1}px;
            font-weight: 800;
            margin-top: 3px;
            word-break: break-word;
          }
          .note-row {
            margin-top: 3px;
            font-size: ${Math.max(10, baseFontSize - 1)}px;
            word-break: break-word;
            white-space: pre-wrap;
          }
          .note-highlight {
            border-left: 2px solid #000;
            padding-left: 5px;
            font-weight: 700;
          }
          .item-row {
            display: flex;
            justify-content: space-between;
            align-items: baseline;
            gap: 8px;
            margin-top: 5px;
          }
          .item-name {
            flex: 1;
            min-width: 0;
            word-break: break-word;
            font-weight: 700;
          }
          .item-portion {
            font-size: ${Math.max(10, baseFontSize - 2)}px;
            font-weight: 600;
          }
          .item-price {
            white-space: nowrap;
            font-weight: 800;
            text-align: right;
          }
          .item-note {
            padding-left: 8px;
            margin-top: 1px;
            font-size: ${Math.max(10, baseFontSize - 1)}px;
            font-weight: 700;
            word-break: break-word;
            white-space: pre-wrap;
          }
          .total-row {
            display: flex;
            justify-content: space-between;
            align-items: baseline;
            gap: 8px;
            margin: 4px 0;
            font-size: ${totalFontSize}px;
            font-weight: 900;
            white-space: nowrap;
          }
          .cust-section-head {
            border-top: 1px solid #000;
            border-bottom: 1px solid #000;
            padding: 2px 4px;
            margin-top: 7px;
            font-size: ${baseFontSize}px;
            font-weight: 900;
            letter-spacing: 0.2px;
          }
          .cust-subtotal-row {
            display: flex;
            justify-content: space-between;
            align-items: baseline;
            gap: 8px;
            margin-top: 4px;
            margin-bottom: 4px;
            padding-top: 2px;
            border-top: 1px dotted #000;
            font-size: ${baseFontSize}px;
            font-weight: 800;
            white-space: nowrap;
          }
          .footer-text {
            text-align: center;
            font-size: ${baseFontSize}px;
            font-weight: 800;
            margin-top: 4px;
            letter-spacing: 0.4px;
          }
          .footer-meta {
            text-align: center;
            font-size: ${Math.max(10, baseFontSize - 2)}px;
            margin-top: 2px;
            word-break: break-word;
          }
        </style>
      </head>
      <body>
        <div class="receipt">
          <h1 class="header-title">${escapeHtml(receiptTitle)}</h1>
          ${subheader ? `<div class="sub">${escapeHtml(subheader)}</div>` : ''}
          ${channelInfo.channelLabel ? `<div class="channel-badge">${escapeHtml(channelInfo.channelLabel)}</div>` : ''}
          <hr class="divider"/>
          <div class="meta-row">
            <span>${escapeHtml(displayTime)}</span>
            ${showOrderNo && orderNo ? `<span class="order-no">${escapeHtml(orderNo)}</span>` : ''}
          </div>
          <div class="customer-line">${escapeHtml(customerLabel)}</div>
          ${shouldRenderWaiter ? `<div class="note-row"><b>Garson:</b> ${escapeHtml(trimmedWaiter)}</div>` : ''}
          ${noteRowsHtml}
          <hr class="divider"/>
    `

    const parsedReceiptItems = (items || []).map((k: any) => ({
      raw: k,
      parsed: parseReceiptCustTag(k?.notes)
    }))
    const hasCustGroups = parsedReceiptItems.some((x) => Boolean(x.parsed.customer))

    const renderCollapsedReceiptRows = (entries: Array<{ raw: any; parsed: { customer: string | null; cleanNote: string } }>) => {
      const groupedItems = entries.reduce((acc, entry) => {
        const k = entry.raw
        const cleanNote = entry.parsed.cleanNote
        const key = `${k.name}|${k.portion || 'Standart'}|${cleanNote}`
        if (!acc[key]) {
          acc[key] = { ...k, cleanNote, count: 0, totalForGroup: 0 }
        }
        const qty = Math.max(1, Number(k.quantity ?? k.qty) || 1)
        acc[key].count += qty
        acc[key].totalForGroup += (Number(k.price) || 0) * qty
        return acc
      }, {} as Record<string, any>)

      let groupSum = 0
      let rowsHtml = ''
      Object.values(groupedItems).forEach((k: any) => {
        groupSum += Number(k.totalForGroup) || 0
        const portionStr = k.portion && k.portion !== 'Standart'
          ? ` <span class="item-portion">(${escapeHtml(k.portion)})</span>`
          : ''
        const countStr = k.count > 1 ? `${k.count}x ` : ''
        rowsHtml += `<div class="item-row">
          <span class="item-name">${countStr}${escapeHtml(k.name)}${portionStr}</span>
          <span class="item-price">${escapeHtml(formatTl(k.totalForGroup))}</span>
        </div>`
        if (k.cleanNote) {
          const cleanItemNote = String(k.cleanNote).replace(/^not\s*:\s*/i, '').trim()
          if (cleanItemNote) {
            rowsHtml += `<div class="item-note">Not: ${escapeHtml(cleanItemNote)}</div>`
          }
        }
      })
      return { rowsHtml, groupSum }
    }

    if (hasCustGroups) {
      const byCust = new Map<string, Array<{ raw: any; parsed: { customer: string | null; cleanNote: string } }>>()
      for (const entry of parsedReceiptItems) {
        const gKey = entry.parsed.customer || 'Genel'
        if (!byCust.has(gKey)) byCust.set(gKey, [])
        byCust.get(gKey)!.push(entry)
      }
      const membersArr = Array.isArray(groupMembers) ? groupMembers : []
      byCust.forEach((entries, custNameKey) => {
        html += `<div class="cust-section-head">${escapeHtml(custNameKey)}</div>`
        const { rowsHtml, groupSum } = renderCollapsedReceiptRows(entries)
        html += rowsHtml
        const ckNorm = custNameKey.trim().toLocaleLowerCase('tr-TR')
        const matchedMember = membersArr.find((m: any) => m && String(m.name || '').trim().toLocaleLowerCase('tr-TR') === ckNorm)
        const disc = Number(matchedMember?.discountTl) || 0
        const custSubtotal = Math.max(0, groupSum - disc)
        html += `<div class="cust-subtotal-row">
          <span>${escapeHtml(custNameKey)} Hesap</span>
          <span>${escapeHtml(formatTl(custSubtotal))}</span>
        </div>`
      })
    } else {
      html += renderCollapsedReceiptRows(parsedReceiptItems).rowsHtml
    }

    const formattedTotal = Number(totalAmount || 0).toFixed(2).replace('.', ',')

    html += `
          <hr class="divider"/>
          <div class="total-row">
            <span>TOPLAM</span>
            <span>${formattedTotal} TL</span>
          </div>
          <hr class="divider"/>
          ${footerText ? `<div class="footer-text">${escapeHtml(footerText)}</div>` : ''}
          ${wifiInfo ? `<div class="footer-meta">Wi-Fi: ${escapeHtml(wifiInfo)}</div>` : ''}
          ${instagram ? `<div class="footer-meta">IG: ${escapeHtml(instagram)}</div>` : ''}
          ${qrImageHtml}
        </div>
      </body>
      </html>
    `

    win.loadURL(`data:text/html;charset=utf-8,${encodeURIComponent(html)}`).then(async () => {
      if (settled) return
      try {
        await win.webContents.executeJavaScript('document.fonts ? document.fonts.ready.then(() => true) : true')
      } catch (e) {}
      await new Promise((r) => setTimeout(r, 60))
      if (settled) return

      win.webContents.print({
        silent: true,
        deviceName: resolvedPrinterName,
        copies: copies,
        margins: { marginType: 'none' }
      }, async (success, failureReason) => {
        if (settled) return
        if (!success) {
          console.error("[PRINTER] Printing failed:", failureReason)
          let fallbackPdf: string | undefined
          try {
            const contentHeightPx = await win.webContents.executeJavaScript('Math.ceil(document.body.scrollHeight)')
            const pdfWidthIn = is80mm ? 3.15 : 2.28
            const pdfHeightIn = Math.max(2.2, (Number(contentHeightPx) || 350) / 96 + 0.25)
            const pdfData = await win.webContents.printToPDF({
              printBackground: true,
              margins: { top: 0, bottom: 0, left: 0, right: 0 },
              pageSize: { width: pdfWidthIn, height: pdfHeightIn }
            })
            const safeName = normalizeTurkishChars(channelInfo.cleanCustomerName || customerName || 'fis').replace(/[^a-zA-Z0-9_-]+/g, '_').slice(0, 32)
            const outPath = path.join(app.getPath('desktop'), `fis_${safeName}_${Date.now()}.pdf`)
            fs.writeFileSync(outPath, pdfData)
            fallbackPdf = outPath
            console.log("[PRINTER] PDF fallback saved:", outPath)
            shell.openPath(outPath).catch(() => {})
          } catch (pdfErr) {
            console.error("[PRINTER] PDF fallback error:", pdfErr)
          }
          finish({
            ok: false,
            printerName: resolvedPrinterName,
            error: failureReason || 'Yazdırma başarısız',
            fallbackPdf
          })
        } else {
          console.log("[PRINTER] Printing successful:", customerName, `[${resolvedPrinterName}]`)
          finish({ ok: true, printerName: resolvedPrinterName })
        }
      })
    }).catch(err => {
      console.error("[PRINTER] LoadURL error:", err)
      finish({ ok: false, printerName: resolvedPrinterName, error: err?.message || String(err) })
    })
  })
}
