import { systemSettings } from './models';
import { loadJson, saveJson, storePaths } from './store';
import axios from 'axios';

let trendyolInterval: NodeJS.Timeout | null = null;
let isPolling = false;
const processedOrderIds = new Set<string>();

// Silinen TGO sipariş ID'leri — uygulama yeniden başlasa bile tekrar eklenmesin
const deletedTrendyolIds = new Set<string>();

interface TgoStorageData {
  processed?: string[];
  deleted?: string[];
  totalOrdersReceived?: number;
  todayOrdersCount?: number;
  lastOrderId?: string | null;
  lastOrderTime?: string | null;
  lastResetDateStr?: string;
}

let isStorageLoaded = false;
async function ensureStorageLoaded() {
  if (isStorageLoaded) return;
  try {
    const data = await loadJson<TgoStorageData>(storePaths.tgo_processed, { processed: [], deleted: [] });
    if (Array.isArray(data.processed)) {
      data.processed.forEach(id => processedOrderIds.add(String(id)));
    }
    if (Array.isArray(data.deleted)) {
      data.deleted.forEach(id => deletedTrendyolIds.add(String(id)));
    }
    if (typeof data.totalOrdersReceived === 'number') {
      statusState.totalOrdersReceived = data.totalOrdersReceived;
    }
    if (typeof data.todayOrdersCount === 'number') {
      statusState.todayOrdersCount = data.todayOrdersCount;
    }
    if (data.lastOrderId) {
      statusState.lastOrderId = data.lastOrderId;
    }
    if (data.lastOrderTime) {
      statusState.lastOrderTime = data.lastOrderTime;
    }
    if (data.lastResetDateStr) {
      lastResetDateStr = data.lastResetDateStr;
    }

    // Eğer sayaç 0 ise veya ilk yükleme ise kayıtlı geçmiş siparişlerden ve aktif siparişlerden sayıları hesapla
    if (statusState.totalOrdersReceived === 0) {
      try {
        const pastOrders = await loadJson<any[]>(storePaths.past_orders, []);
        const activeOrders = await loadJson<any[]>(storePaths.orders, []);
        const allOrders = [...(Array.isArray(activeOrders) ? activeOrders : []), ...(Array.isArray(pastOrders) ? pastOrders : [])];
        const tgoOrders = allOrders.filter(o => o.platform === 'trendyol' || (o.customer_name && o.customer_name.includes('(TGO)')));
        
        if (tgoOrders.length > 0) {
          statusState.totalOrdersReceived = tgoOrders.length;
          const todayStr = new Date().toLocaleDateString('tr-TR');
          const todayOrders = tgoOrders.filter(o => {
            const d = o.packageCreationDate || o.orderDate || o.date;
            if (d) {
              return new Date(typeof d === 'number' ? d : d).toLocaleDateString('tr-TR') === todayStr;
            }
            return false;
          });
          statusState.todayOrdersCount = todayOrders.length;
          const latest = tgoOrders[0];
          if (latest) {
            statusState.lastOrderId = latest.orderNumber || latest.order_id || latest.id || null;
            statusState.lastOrderTime = latest.time || null;
          }
        } else if (processedOrderIds.size > 0) {
          statusState.totalOrdersReceived = processedOrderIds.size;
        }
      } catch (err) {}
    }

    checkDayReset();
    isStorageLoaded = true;
  } catch (e) {
    isStorageLoaded = true;
  }
}

function persistTgoStorage() {
  saveJson(storePaths.tgo_processed, {
    processed: Array.from(processedOrderIds).slice(-1000), // Son 1000 id tut
    deleted: Array.from(deletedTrendyolIds).slice(-1000),
    totalOrdersReceived: statusState.totalOrdersReceived,
    todayOrdersCount: statusState.todayOrdersCount,
    lastOrderId: statusState.lastOrderId,
    lastOrderTime: statusState.lastOrderTime,
    lastResetDateStr: lastResetDateStr
  });
}

export function blockTrendyolOrder(orderId: string, packageId?: string) {
  ensureStorageLoaded().then(() => {
    if (orderId) deletedTrendyolIds.add(String(orderId));
    if (packageId) deletedTrendyolIds.add(String(packageId));
    if (orderId) processedOrderIds.add(String(orderId));
    if (packageId) processedOrderIds.add(String(packageId));
    persistTgoStorage();
  });
}

export function isBlockedTrendyolOrder(orderId: string, packageId?: string): boolean {
  if (orderId && deletedTrendyolIds.has(String(orderId))) return true;
  if (packageId && deletedTrendyolIds.has(String(packageId))) return true;
  return false;
}

export interface TrendyolStatusState {
  isEnabled: boolean;
  status: 'connected' | 'error' | 'disabled' | 'unconfigured' | 'checking';
  lastCheckTime: string | null;
  lastSuccessTime: string | null;
  lastError: string | null;
  lastStatusCode: number | null;
  totalOrdersReceived: number;
  todayOrdersCount: number;
  lastOrderId: string | null;
  lastOrderTime: string | null;
  supplierId: string | null;
  storeId: string | number | null;
  storeName: string | null;
  storeStatus: 'OPEN' | 'CLOSED' | 'UNKNOWN';
}

let statusState: TrendyolStatusState = {
  isEnabled: false,
  status: 'unconfigured',
  lastCheckTime: null,
  lastSuccessTime: null,
  lastError: null,
  lastStatusCode: null,
  totalOrdersReceived: 0,
  todayOrdersCount: 0,
  lastOrderId: null,
  lastOrderTime: null,
  supplierId: null,
  storeId: null,
  storeName: null,
  storeStatus: 'UNKNOWN'
};

let lastResetDateStr: string = new Date().toLocaleDateString('tr-TR');

function checkDayReset() {
  const currentDateStr = new Date().toLocaleDateString('tr-TR');
  if (currentDateStr !== lastResetDateStr) {
    statusState.todayOrdersCount = 0;
    lastResetDateStr = currentDateStr;
  }
}

// Callbacks set by the main process to avoid circular imports
let _addOrderFn: ((order: any) => Promise<boolean>) | null = null;
let _logFn: ((type: 'error' | 'success' | 'info' | 'warning', msg: string) => void) | null = null;

export function setTrendyolCallbacks(
  addOrderFn: (order: any) => Promise<boolean>,
  logFn: (type: 'error' | 'success' | 'info' | 'warning', msg: string) => void
) {
  _addOrderFn = addOrderFn;
  _logFn = logFn;
}

function log(type: 'error' | 'success' | 'info' | 'warning', msg: string) {
  if (_logFn) _logFn(type, msg);
}

export function getEffectiveTrendyolToken(): string | null {
  const token = systemSettings["TRENDYOL_TOKEN"];
  if (token && typeof token === 'string' && token.trim()) {
    return token.trim().replace(/\s+/g, '');
  }
  const apiKey = systemSettings["TRENDYOL_API_KEY"];
  const apiSecret = systemSettings["TRENDYOL_API_SECRET"];
  if (apiKey && apiSecret && typeof apiKey === 'string' && typeof apiSecret === 'string') {
    const cleanKey = apiKey.trim().replace(/\s+/g, '');
    const cleanSecret = apiSecret.trim().replace(/\s+/g, '');
    if (cleanKey && cleanSecret) {
      return Buffer.from(`${cleanKey}:${cleanSecret}`).toString('base64');
    }
  }
  return null;
}

export function getTrendyolApiUrl(supplierId: string): string {
  const customUrl = systemSettings["TRENDYOL_API_URL"];
  if (customUrl && typeof customUrl === 'string' && customUrl.trim()) {
    let url = customUrl.trim();
    // If user mistakenly entered the E-Commerce (OMS) URL instead of Trendyol Yemek (TGO) API:
    if (url.includes('api.trendyol.com/integration')) {
      return `https://api.tgoapis.com/integrator/order/meal/suppliers/${supplierId}/packages?packageStatuses=Created,Approved,Preparing,Picking,Invoiced,Shipped,Delivered,Cancelled&size=50`;
    }
    if (url.includes('{supplierId}')) {
      url = url.replace('{supplierId}', supplierId);
    }
    return url;
  }
  return `https://api.tgoapis.com/integrator/order/meal/suppliers/${supplierId}/packages?packageStatuses=Created,Approved,Preparing,Picking,Invoiced,Shipped,Delivered,Cancelled&size=50`;
}

function formatTrendyolAddress(a: any): string {
  if (!a || typeof a !== 'object') return '';

  const normalize = (val: unknown): string =>
    String(val ?? '')
      .replace(/\s+/g, ' ')
      .trim()
      .replace(/[,;:\s]+$/, '')
      .trim();
  const toTrLower = (val: string): string => val.toLocaleLowerCase('tr-TR');
  const escapeRegex = (val: string): string => val.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

  const isPlaceholder = (val: string): boolean => {
    if (!val) return true;
    const lower = toTrLower(val);
    return (
      lower === 'tgo yemek' ||
      lower === 'tgo' ||
      lower === 'trendyol yemek' ||
      lower === 'trendyol go' ||
      lower === '-' ||
      lower === '.' ||
      lower === 'null' ||
      lower === 'undefined'
    );
  };

  let neighborhood = normalize(a.neighborhood);
  if (isPlaceholder(neighborhood)) neighborhood = '';

  let address1 = normalize(a.address1);
  if (isPlaceholder(address1)) address1 = '';

  let address2 = normalize(a.address2);
  if (isPlaceholder(address2)) address2 = '';

  // Mahalle bilgisinin address1 içinde veya başında tekrar etmesini engelle
  if (neighborhood && address1) {
    const nbLower = toTrLower(neighborhood);
    const nbBaseLower = nbLower
      .replace(/\b(mahallesi|mah\.?|mh\.?)\s*$/i, '')
      .replace(/[.,;:\-]+$/g, '')
      .trim();
    const addr1Lower = toTrLower(address1);

    const hasNeighborhoodWithSuffix =
      nbBaseLower.length > 0 &&
      new RegExp(`(^|[\\s,;/])${escapeRegex(nbBaseLower)}\\s+(mahallesi|mah\\.?|mh\\.?)($|[\\s.,;/])`).test(addr1Lower);

    if (hasNeighborhoodWithSuffix) {
      neighborhood = '';
    } else if (addr1Lower === nbLower || (nbBaseLower && addr1Lower === nbBaseLower)) {
      address1 = '';
    } else if (nbBaseLower && addr1Lower.startsWith(nbBaseLower)) {
      const streetTypeAfter =
        /^(cad\.?|caddesi|cd\.?|sok\.?|sokak|sokağı|sokagi|sk\.?|blv\.?|bulv\.?|bulvarı|bulvari|bulvar|yolu|yol|meydanı|meydani|meydan|pasajı|pasaji|pasaj|sitesi|site|apt\.?|apartmanı|apartmani)\b/i;
      const restOriginal = address1.slice(nbBaseLower.length);
      const restTrimmed = restOriginal.trimStart();
      const startsWithDelim = /^[,;:\-\/]/.test(restTrimmed);
      const startsWithSpace = restOriginal.length > 0 && /^\s/.test(restOriginal);

      if (startsWithDelim) {
        address1 = restTrimmed.replace(/^[,;:\-\/\s]+/, '').trim();
      } else if (startsWithSpace && restTrimmed && !streetTypeAfter.test(toTrLower(restTrimmed))) {
        address1 = restTrimmed;
      }
    }
  }

  const addrParts: string[] = [];
  if (neighborhood) addrParts.push(neighborhood);
  if (address1) addrParts.push(address1);

  const combinedSoFarLower = toTrLower(addrParts.join(', '));
  if (address2 && !combinedSoFarLower.includes(toTrLower(address2))) {
    addrParts.push(address2);
  }

  const baseLower = toTrLower(addrParts.join(', '));
  const hasDetailInBase = (labelPattern: string, value: string): boolean => {
    const valLower = toTrLower(value);
    const re = new RegExp(`(^|[\\s,;/])(?:${labelPattern})\\.?\\s*:?\\s*${escapeRegex(valLower)}($|[\\s,;/])`);
    return re.test(baseLower);
  };

  const apartmentNumber = normalize(a.apartmentNumber);
  if (!isPlaceholder(apartmentNumber) && !hasDetailInBase('apt|apartman|bina|no', apartmentNumber)) {
    addrParts.push(`Apt: ${apartmentNumber}`);
  }

  const doorNumber = normalize(a.doorNumber);
  if (!isPlaceholder(doorNumber) && !hasDetailInBase('daire|kap[ıi]|d', doorNumber)) {
    addrParts.push(`No: ${doorNumber}`);
  }

  const floor = normalize(a.floor);
  if (!isPlaceholder(floor) && !hasDetailInBase('kat|k', floor)) {
    addrParts.push(`Kat: ${floor}`);
  }

  const addressDescription = normalize(a.addressDescription);
  if (!isPlaceholder(addressDescription) && !baseLower.includes(toTrLower(addressDescription))) {
    addrParts.push(`Tarif: ${addressDescription}`);
  }

  const phone = normalize(a.phone);
  if (!isPlaceholder(phone)) {
    addrParts.push(`Tel: ${phone}`);
  }

  return addrParts.filter(Boolean).join(', ');
}

function transformTrendyolOrder(rawData: any): any {
  // Transform lines → items (same logic as processTgoRawData in MainPanel.tsx)
  const items: any[] = [];
  if (rawData && rawData.lines) {
    rawData.lines.forEach((l: any) => {
      const qty = l.items ? l.items.length : (l.quantity || 1);
      
      // Build notes from modifiers, extra/removed ingredients
      let notes = '';
      if (l.modifierProducts && l.modifierProducts.length > 0) {
        notes = l.modifierProducts.map((m: any) => m.name).join(', ');
      }
      if (l.extraIngredients && l.extraIngredients.length > 0) {
        const extras = l.extraIngredients.map((e: any) => `+${e.name}`).join(', ');
        notes = notes ? `${notes}, ${extras}` : extras;
      }
      if (l.removedIngredients && l.removedIngredients.length > 0) {
        const removed = l.removedIngredients.map((r: any) => `❌${r.name}`).join(', ');
        notes = notes ? `${notes} | ${removed}` : removed;
      }
      // Item-level note
      if (l.note || l.notes) {
        const itemNote = l.note || l.notes;
        notes = notes ? `${notes} | ${itemNote}` : itemNote;
      }

      for (let j = 0; j < qty; j++) {
        items.push({
          name: l.name || l.productName || 'Ürün',
          portion: '',
          price: l.unitSellingPrice || l.price || 0,
          notes: notes
        });
      }
    });
  }

  // Build order note with customer note + address
  let finalNote = rawData.customerNote || '';
  if (rawData.address) {
    const addressStr = formatTrendyolAddress(rawData.address);
    if (addressStr) {
      finalNote = finalNote ? `${finalNote}\n[Adres: ${addressStr}]` : `[Adres: ${addressStr}]`;
    }
  }

  const customerName = rawData.customer
    ? `${rawData.customer.firstName || ''} ${rawData.customer.lastName || ''} (TGO)`.trim()
    : 'Trendyol Siparişi (TGO)';

  const orderNumber = rawData.orderNumber ? String(rawData.orderNumber) : (rawData.id ? String(rawData.id) : Date.now().toString());
  const packageId = String(rawData.id || rawData.packageId || rawData.orderNumber || '');
  const rawPkgStatus = rawData.packageStatus || 'Created';

  // Gerçek sipariş zamanını al
  const orderTimestamp = rawData.packageCreationDate || rawData.orderDate || rawData.creationDate;
  let orderTimeStr = new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
  if (orderTimestamp) {
    const d = new Date(typeof orderTimestamp === 'number' ? orderTimestamp : orderTimestamp);
    if (!isNaN(d.getTime())) {
      orderTimeStr = d.toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
    }
  }

  return {
    id: orderNumber,
    packageId: packageId,
    orderNumber: orderNumber,
    order_id: orderNumber,
    customer_name: customerName,
    time: orderTimeStr,
    packageCreationDate: orderTimestamp,
    items: items,
    total_amount: rawData.totalPrice || 0,
    status: rawPkgStatus,
    packageStatus: rawPkgStatus,
    tgo_status: rawPkgStatus,
    trendyol_status: rawPkgStatus,
    order_note: finalNote,
    color: '#FF9800',
    platform: 'trendyol'
  };
}

async function pollTrendyol() {
  if (isPolling) return;
  isPolling = true;

  try {
    checkDayReset();
    await ensureStorageLoaded();
    const isEnabled = systemSettings["ENABLE_TRENDYOL"];
    statusState.isEnabled = !!isEnabled;
    statusState.supplierId = systemSettings["TRENDYOL_SUPPLIER_ID"] || null;

    if (!isEnabled) {
      statusState.status = 'disabled';
      statusState.lastError = 'Trendyol servisi pasif (Ayarlardan kapalı)';
      isPolling = false;
      return;
    }

    const supplierId = systemSettings["TRENDYOL_SUPPLIER_ID"];
    const token = getEffectiveTrendyolToken();
    const apiUrl = getTrendyolApiUrl(supplierId);

    if (!supplierId || !token) {
      statusState.status = 'unconfigured';
      statusState.lastError = 'Satıcı ID veya API Token / Key - Secret bilgisi eksik!';
      isPolling = false;
      return;
    }

    const nowStr = new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
    statusState.lastCheckTime = nowStr;

    // Fetch orders
    const response = await axios.get(apiUrl, {
      headers: {
        'Authorization': `Basic ${token}`,
        'User-Agent': `${supplierId} - SelfIntegration`,
        'x-agentname': `${supplierId} - SelfIntegration`,
        'Content-Type': 'application/json'
      },
      timeout: 10000
    });

    statusState.status = 'connected';
    statusState.lastSuccessTime = nowStr;
    statusState.lastError = null;
    statusState.lastStatusCode = response.status;

    // Also update store status in background if available
    getTrendyolStoreStatus().catch(() => {});

    const data = response.data;
    
    // Extract orders array from response flexibly
    let orders: any[] = [];
    if (data && Array.isArray(data.content) && data.content.length > 0) {
      orders = data.content;
    } else if (data && data.data && Array.isArray(data.data.content) && data.data.content.length > 0) {
      orders = data.data.content;
    } else if (data && Array.isArray(data.data) && data.data.length > 0) {
      orders = data.data;
    } else if (Array.isArray(data) && data.length > 0) {
      orders = data;
    }

    if (orders.length === 0) {
      isPolling = false;
      return;
    }

    let addedCount = 0;
    for (const rawOrder of orders) {
      const orderId = String(rawOrder.orderNumber || rawOrder.id || '');
      const packageId = String(rawOrder.packageId || rawOrder.id || '');

      // Daha önce silinmiş sipariş — atla
      if (isBlockedTrendyolOrder(orderId, packageId)) {
        continue;
      }

      if (!_addOrderFn) {
        log('error', '[Trendyol] addOrder fonksiyonu ayarlanmamış!');
        break;
      }

      const rawPkgStatus = rawOrder.packageStatus || 'Created';
      const isCreated = String(rawPkgStatus).toLowerCase() === 'created';
      const isNew = !orderId || (!processedOrderIds.has(orderId) && !processedOrderIds.has(packageId));

      // Kullanıcı kuralı: Yeni eklenecek sipariş Created durumunda değilse eklenmesin
      if (isNew && !isCreated) {
        if (orderId) processedOrderIds.add(orderId);
        if (packageId) processedOrderIds.add(packageId);
        continue;
      }

      // Tarih/Saat kontrolü: Sipariş tarihi 2 saatten eskiyse veya önceki günlere aitse yeni sipariş olarak ekleme
      const orderTimestamp = rawOrder.packageCreationDate || rawOrder.orderDate || rawOrder.creationDate;
      if (isNew && orderTimestamp) {
        const orderDate = new Date(typeof orderTimestamp === 'number' ? orderTimestamp : orderTimestamp);
        if (!isNaN(orderDate.getTime())) {
          const diffMinutes = (Date.now() - orderDate.getTime()) / (1000 * 60);
          if (diffMinutes > 120) {
            if (orderId) processedOrderIds.add(orderId);
            if (packageId) processedOrderIds.add(packageId);
            continue;
          }
        }
      }

      // Transform to app1 format and add or update in-place
      const app1Order = transformTrendyolOrder(rawOrder);
      const success = await _addOrderFn(app1Order);
      
      if (success && isNew) {
        if (orderId) processedOrderIds.add(orderId);
        if (packageId) processedOrderIds.add(packageId);
        if (rawOrder.id) processedOrderIds.add(String(rawOrder.id));
        if (rawOrder.orderNumber) processedOrderIds.add(String(rawOrder.orderNumber));
        persistTgoStorage();
        addedCount++;
        statusState.totalOrdersReceived++;
        statusState.todayOrdersCount++;
        statusState.lastOrderId = orderId;
        statusState.lastOrderTime = app1Order.time;
        log('success', `[Trendyol] Yeni sipariş eklendi: #${orderId}`);
      }
    }

    if (addedCount > 0) {
      log('info', `[Trendyol] ${addedCount} yeni sipariş alındı.`);
    }

  } catch (err: any) {
    const nowStr = new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
    statusState.lastCheckTime = nowStr;
    statusState.status = 'error';
    statusState.lastStatusCode = err.response?.status || null;
    
    const errMsg = err.response?.data?.message || err.response?.data?.error || err.message || 'Bilinmeyen hata';
    statusState.lastError = `HTTP ${err.response?.status || 'Hata'}: ${errMsg}`;
    log('error', `[Trendyol] API bağlantı hatası: ${errMsg}`);
  } finally {
    isPolling = false;
  }
}

export async function getTrendyolStatus(): Promise<TrendyolStatusState> {
  await ensureStorageLoaded();
  checkDayReset();
  return {
    ...statusState,
    isEnabled: !!systemSettings["ENABLE_TRENDYOL"],
    supplierId: systemSettings["TRENDYOL_SUPPLIER_ID"] || null
  };
}

export async function testTrendyolConnection(): Promise<{ success: boolean; message: string; statusCode?: number; ordersCount?: number }> {
  await ensureStorageLoaded();
  const supplierId = systemSettings["TRENDYOL_SUPPLIER_ID"];
  const token = getEffectiveTrendyolToken();
  const nowStr = new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });

  if (!systemSettings["ENABLE_TRENDYOL"]) {
    return { success: false, message: 'Trendyol Sipariş Servisi ayarlardan KAPALI duruma getirilmiş.' };
  }

  if (!supplierId || !token) {
    statusState.status = 'unconfigured';
    statusState.lastError = 'Satıcı ID veya API Anahtarı eksik!';
    return { success: false, message: 'Satıcı ID veya API Token / Key - Secret eksik! Lütfen bilgileri kontrol edin.' };
  }

  const apiUrl = getTrendyolApiUrl(supplierId);

  try {
    statusState.status = 'checking';
    const response = await axios.get(apiUrl, {
      headers: {
        'Authorization': `Basic ${token}`,
        'User-Agent': `${supplierId} - SelfIntegration`,
        'x-agentname': `${supplierId} - SelfIntegration`,
        'Content-Type': 'application/json'
      },
      timeout: 10000
    });

    statusState.status = 'connected';
    statusState.lastCheckTime = nowStr;
    statusState.lastSuccessTime = nowStr;
    statusState.lastError = null;
    statusState.lastStatusCode = response.status;

    // Fetch store status during connection test
    getTrendyolStoreStatus().catch(() => {});

    let count = 0;
    if (response.data && Array.isArray(response.data.content)) {
      count = response.data.content.length;
    } else if (Array.isArray(response.data)) {
      count = response.data.length;
    }

    log('success', `[Trendyol Test] Bağlantı başarılı! (HTTP ${response.status}) - ${count} bekleyen paket var.`);
    return {
      success: true,
      message: `Bağlantı Başarılı! (HTTP ${response.status}) Trendyol API sorunsuz yanıt veriyor.`,
      statusCode: response.status,
      ordersCount: count
    };
  } catch (err: any) {
    statusState.status = 'error';
    statusState.lastCheckTime = nowStr;
    const statusCode = err.response?.status;
    statusState.lastStatusCode = statusCode || null;
    const errMsg = err.response?.data?.message || err.response?.data?.error || err.message || 'Sunucuya ulaşılamadı';
    statusState.lastError = `HTTP ${statusCode || 'Hata'}: ${errMsg}`;

    log('error', `[Trendyol Test] Bağlantı başarısız! HTTP ${statusCode || '?'}: ${errMsg}`);
    return {
      success: false,
      message: `Bağlantı Başarısız! (HTTP ${statusCode || 'Hata'}): ${errMsg}`,
      statusCode: statusCode
    };
  }
}

export async function triggerTrendyolPoll(): Promise<TrendyolStatusState> {
  await pollTrendyol();
  return getTrendyolStatus();
}

export async function getTrendyolStoreStatus(): Promise<{ success: boolean; status?: 'OPEN' | 'CLOSED' | string; storeId?: string | number; storeName?: string; message?: string }> {
  const supplierId = systemSettings["TRENDYOL_SUPPLIER_ID"];
  const token = getEffectiveTrendyolToken();

  if (!systemSettings["ENABLE_TRENDYOL"] || !supplierId || !token) {
    return { success: false, message: 'Trendyol servisi kapalı veya yapılandırma eksik.' };
  }

  const url = `https://api.tgoapis.com/integrator/store/meal/suppliers/${supplierId}/stores`;

  try {
    const response = await axios.get(url, {
      headers: {
        'Authorization': `Basic ${token}`,
        'User-Agent': `${supplierId} - SelfIntegration`,
        'x-agentname': `${supplierId} - SelfIntegration`,
        'Content-Type': 'application/json'
      },
      timeout: 10000
    });

    const restaurants = response.data?.restaurants;
    if (Array.isArray(restaurants) && restaurants.length > 0) {
      const mainStore = restaurants[0];
      const foundStatus = mainStore.workingStatus === 'OPEN' ? 'OPEN' : 'CLOSED';
      statusState.storeStatus = foundStatus;
      statusState.storeId = mainStore.id;
      statusState.storeName = mainStore.name;
      systemSettings["TRENDYOL_STORE_ID"] = String(mainStore.id);

      return {
        success: true,
        status: foundStatus,
        storeId: mainStore.id,
        storeName: mainStore.name
      };
    }

    return { success: false, message: 'Restoran bulunamadı' };
  } catch (err: any) {
    const errMsg = err.response?.data?.message || err.response?.data?.errorDescription || err.message || 'Durum alınamadı';
    return { success: false, message: errMsg };
  }
}

export async function updateTrendyolStoreStatus(newStatus: 'OPEN' | 'CLOSED'): Promise<{ success: boolean; message: string; status?: 'OPEN' | 'CLOSED' }> {
  const supplierId = systemSettings["TRENDYOL_SUPPLIER_ID"];
  let storeId = (systemSettings["TRENDYOL_STORE_ID"] && String(systemSettings["TRENDYOL_STORE_ID"]).trim()) || statusState.storeId;
  const token = getEffectiveTrendyolToken();

  if (!systemSettings["ENABLE_TRENDYOL"]) {
    return { success: false, message: 'Trendyol servisi pasif!' };
  }
  if (!supplierId || !token) {
    return { success: false, message: 'Satıcı ID veya API Token / Key - Secret eksik!' };
  }

  // If storeId is missing, resolve storeId dynamically via GET stores
  if (!storeId) {
    const storeInfo = await getTrendyolStoreStatus();
    if (storeInfo.success && storeInfo.storeId) {
      storeId = storeInfo.storeId;
    } else {
      storeId = supplierId; // Fallback
    }
  }

  const url = `https://api.tgoapis.com/integrator/store/meal/suppliers/${supplierId}/stores/${storeId}/status`;

  try {
    const response = await axios.put(url, { status: newStatus }, {
      headers: {
        'Authorization': `Basic ${token}`,
        'User-Agent': `${supplierId} - SelfIntegration`,
        'x-agentname': `${supplierId} - SelfIntegration`,
        'Content-Type': 'application/json'
      },
      timeout: 10000
    });

    statusState.storeStatus = newStatus;
    const storeNameStr = statusState.storeName ? ` (${statusState.storeName})` : '';
    log('success', `[Trendyol] Restoran çalışma durumu güncellendi: ${newStatus === 'OPEN' ? 'AÇIK (OPEN)' : 'KAPALI (CLOSED)'}`);
    return {
      success: true,
      message: `Restoran durumu Trendyol'da${storeNameStr} ${newStatus === 'OPEN' ? 'AÇIK (OPEN)' : 'KAPALI (CLOSED)'} olarak güncellendi.`,
      status: newStatus
    };
  } catch (err: any) {
    const statusCode = err.response?.status;
    const errDesc = err.response?.data?.errors?.errorDescription || err.response?.data?.message || err.response?.data?.errorDescription || err.message || 'Güncellenemedi';
    log('error', `[Trendyol] Restoran durumu güncellenemedi! HTTP ${statusCode || '?'}: ${errDesc}`);
    return {
      success: false,
      message: `Güncelleme Başarısız! (HTTP ${statusCode || 'Hata'}): ${errDesc}`
    };
  }
}

export async function updateTrendyolOrderStatus(
  packageId: string,
  statusType: string,
  preparationTime = 30
): Promise<{ success: boolean; localOnly?: boolean; data?: any; error?: string }> {
  const pId = String(packageId || '').trim();
  if (!pId) {
    return { success: false, error: 'packageId zorunludur' };
  }

  const supplierId = systemSettings["TRENDYOL_SUPPLIER_ID"];
  const token = getEffectiveTrendyolToken();

  if (!systemSettings["ENABLE_TRENDYOL"]) {
    return { success: true, localOnly: true, error: 'Trendyol servisi pasif' };
  }
  if (!supplierId || !token) {
    return { success: true, localOnly: true, error: 'Satıcı ID veya API Token / Key - Secret eksik' };
  }

  const baseUrl = 'https://api.tgoapis.com/integrator';
  let url = '';
  let payload: any = {};

  if (statusType === 'picked') {
    url = `${baseUrl}/order/meal/suppliers/${supplierId}/packages/picked`;
    payload = { packageId: pId, preparationTime: Number(preparationTime) || 30 };
  } else if (statusType === 'invoiced') {
    url = `${baseUrl}/order/meal/suppliers/${supplierId}/packages/invoiced`;
    payload = { packageId: pId, actualDate: Date.now() };
  } else if (statusType === 'shipped' || statusType === 'manual-shipped') {
    url = `${baseUrl}/order/meal/suppliers/${supplierId}/packages/${pId}/manual-shipped`;
    payload = { actualDate: Date.now() };
  } else if (statusType === 'delivered' || statusType === 'manual-delivered') {
    url = `${baseUrl}/order/meal/suppliers/${supplierId}/packages/${pId}/manual-delivered`;
    payload = { actualDate: Date.now() };
  } else {
    return { success: true, localOnly: true };
  }

  try {
    const response = await axios.put(url, payload, {
      headers: {
        'Authorization': `Basic ${token}`,
        'User-Agent': `${supplierId} - SelfIntegration`,
        'x-agentname': `${supplierId} - SelfIntegration`,
        'Content-Type': 'application/json'
      },
      timeout: 10000
    });
    log('success', `[Trendyol] Sipariş durumu doğrudan güncellendi (${pId} -> ${statusType})`);
    return { success: true, data: response.data };
  } catch (err: any) {
    const statusCode = err.response?.status;
    const errDesc = err.response?.data?.errors?.errorDescription || err.response?.data?.message || err.response?.data?.errorDescription || err.message || 'Güncellenemedi';
    log('error', `[Trendyol] Sipariş durumu güncellenemedi! (${pId} -> ${statusType}) HTTP ${statusCode || '?'}: ${errDesc}`);
    return { success: true, localOnly: true, error: `HTTP ${statusCode || 'Hata'}: ${errDesc}` };
  }
}

export function startTrendyolService() {
  if (trendyolInterval) {
    clearInterval(trendyolInterval);
  }
  // Poll every 30 seconds
  trendyolInterval = setInterval(pollTrendyol, 30000);
  // Also poll immediately on start
  pollTrendyol();
  log('info', '[Trendyol] Sipariş dinleme servisi başlatıldı (30 saniyede bir).');
}

export function stopTrendyolService() {
  if (trendyolInterval) {
    clearInterval(trendyolInterval);
    trendyolInterval = null;
    log('warning', '[Trendyol] Sipariş dinleme servisi durduruldu.');
  }
}
