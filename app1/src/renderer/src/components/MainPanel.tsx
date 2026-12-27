import { customAlert, customConfirm } from "../utils/alert"
import React, { useRef } from 'react'
import { useStore } from '../store'
import addresses from '../utils/addresses.json'

export default function MainPanel() {
  const { activeTab, isSettingsMode, menu } = useStore()
  const [editingPriceItem, setEditingPriceItem] = React.useState<any>(null)

  const getTitle = () => {
    if (isSettingsMode) return '⚙ FİYAT DÜZENLEME'
    if (activeTab === 0) return 'MASALAR'
    if (menu?.categories && menu.categories[activeTab - 1]) {
      return menu.categories[activeTab - 1].name.toUpperCase()
    }
    return ''
  }

  const title = getTitle()

  return (
    <div className="main-panel">
      <div className="main-header">
        <div className="category-title" style={{ color: isSettingsMode ? 'var(--danger)' : 'white' }}>
          {title}
        </div>
      </div>
      <div className="scroll-area">
        {activeTab === 0 ? <TablesGrid /> : <MenuGrid onEditPrice={setEditingPriceItem} />}
      </div>

      {editingPriceItem && (
        <PriceEditModal 
          item={editingPriceItem} 
          onClose={() => setEditingPriceItem(null)} 
        />
      )}
    </div>
  )
}

function PriceEditModal({ item, onClose }: { item: any, onClose: () => void }) {
  const { setMenu } = useStore()
  // local state for each portion's price
  const [prices, setPrices] = React.useState<Record<string, string>>(() => {
    const init: Record<string, string> = {}
    item.options.forEach((opt: any) => {
      init[opt.portion] = opt.price.toString()
    })
    return init
  })

  const handleSave = async () => {
    let updated = false
    for (const opt of item.options) {
      let priceStr = prices[opt.portion]
      if (priceStr) {
        priceStr = priceStr.replace(',', '.')
        if (!isNaN(Number(priceStr)) && priceStr.trim() !== '') {
          await window.api.updatePrice(item.name, opt.portion, Number(priceStr))
          updated = true
        }
      }
    }
    if (updated) {
      window.api.getMenu().then(setMenu)
      customAlert("Fiyat güncellendi!")
    }
    onClose()
  }

  return (
    <div style={{ position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, backgroundColor: 'rgba(0,0,0,0.8)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 9999 }}>
      <div style={{ backgroundColor: 'var(--bg-panel)', padding: 30, borderRadius: 12, minWidth: 400, border: '1px solid var(--border-color)' }}>
        <h2 style={{ marginTop: 0, marginBottom: 20 }}>{item.name} Fiyatı Düzenle</h2>
        
        {item.options.map((opt: any, idx: number) => (
          <div key={idx} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 15 }}>
            <span style={{ fontSize: 18 }}>{opt.portion}:</span>
            <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
              <input 
                type="text" 
                value={prices[opt.portion]} 
                onChange={(e) => setPrices({...prices, [opt.portion]: e.target.value})}
                style={{ width: 100, padding: 10, fontSize: 18, borderRadius: 6, border: '1px solid var(--border-color)', backgroundColor: 'var(--bg-main)', color: 'white' }}
              />
              <span style={{ fontSize: 18 }}>₺</span>
            </div>
          </div>
        ))}

        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 15, marginTop: 30 }}>
          <button className="btn" style={{ backgroundColor: '#424242', padding: '10px 20px' }} onClick={onClose}>İptal</button>
          <button className="btn btn-success" style={{ padding: '10px 20px' }} onClick={handleSave}>Kaydet</button>
        </div>
      </div>
    </div>
  )
}

const processTgoRawData = (rawData: any, currentOrders: any[], saveFn: any, setFn: any) => {
  try {
    const tgoItems: any[] = [];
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
                tgoItems.push({
                    name: l.name || l.productName || 'Ürün',
                    portion: '',
                    price: l.unitSellingPrice || l.price || 0,
                    notes: notes
                });
            }
        });
    }
    let finalNote = rawData ? (rawData.customerNote || '') : '';
    if (rawData && rawData.address) {
      const a = rawData.address;
      const addrParts: string[] = [];
      if (a.neighborhood) addrParts.push(a.neighborhood);
      if (a.address1) addrParts.push(a.address1.trim());
      if (a.address2) addrParts.push(a.address2.trim());
      if (a.apartmentNumber) addrParts.push(`Apt: ${a.apartmentNumber}`);
      if (a.doorNumber) addrParts.push(`No: ${a.doorNumber.trim()}`);
      if (a.floor) addrParts.push(`Kat: ${a.floor}`);
      if (a.addressDescription) addrParts.push(`Tarif: ${a.addressDescription}`);
      if (a.phone) addrParts.push(`Tel: ${a.phone}`);
      
      const addressStr = addrParts.filter(Boolean).join(', ');
      finalNote = finalNote ? `${finalNote}\n[Adres: ${addressStr}]` : `[Adres: ${addressStr}]`;
    }

    const tgoCustomerName = (rawData && rawData.customer)
      ? `${rawData.customer.firstName || ''} ${rawData.customer.lastName || ''} (TGO)`.trim()
      : 'Trendyol Siparişi (TGO)';

    const orderNumberStr = rawData && rawData.orderNumber ? String(rawData.orderNumber) : '';
    const packageIdStr = rawData && (rawData.id || rawData.packageId) ? String(rawData.id || rawData.packageId) : '';
    const finalId = orderNumberStr || packageIdStr || Date.now().toString();
    const rawPkgStatus = rawData ? (rawData.packageStatus || 'Created') : 'Created';

    const orderTimestamp = rawData ? (rawData.packageCreationDate || rawData.orderDate || rawData.creationDate) : null;
    let orderTimeStr = new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
    if (orderTimestamp) {
      const d = new Date(typeof orderTimestamp === 'number' ? orderTimestamp : orderTimestamp);
      if (!isNaN(d.getTime())) {
        orderTimeStr = d.toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
      }
    }

    const newApp1Order: any = {
        id: finalId,
        packageId: packageIdStr,
        orderNumber: orderNumberStr,
        order_id: finalId,
        customer_name: tgoCustomerName,
        time: orderTimeStr,
        packageCreationDate: orderTimestamp,
        items: tgoItems,
        total_amount: rawData ? (rawData.totalPrice || 0) : 0,
        status: rawPkgStatus,
        packageStatus: rawPkgStatus,
        tgo_status: rawPkgStatus,
        trendyol_status: rawPkgStatus,
        order_note: finalNote,
        color: '#FF9800',
        platform: 'trendyol'
    };
    
    const existingIndex = currentOrders.findIndex(o => {
      const oId = String(o.id || '');
      const oPkgId = String(o.packageId || '');
      const oOrderNum = String(o.orderNumber || o.order_id || '');
      const oCust = String(o.customer_name || '');

      if (orderNumberStr && (oId === orderNumberStr || oOrderNum === orderNumberStr || oPkgId === orderNumberStr || oCust.includes(orderNumberStr))) return true;
      if (packageIdStr && (oId === packageIdStr || oPkgId === packageIdStr || oOrderNum === packageIdStr || oCust.includes(packageIdStr))) return true;
      if (finalId && (oId === finalId || oOrderNum === finalId || oPkgId === finalId)) return true;
      return false;
    });

    if (existingIndex >= 0) {
      const existing = currentOrders[existingIndex];
      const hasBetterDetails = finalNote && (!existing.order_note || existing.order_note.length < finalNote.length);
      if (hasBetterDetails || (existing.customer_name && existing.customer_name.includes('#'))) {
        const updatedOrders = [...currentOrders];
        updatedOrders[existingIndex] = {
          ...existing,
          ...newApp1Order,
          masa_no: existing.masa_no || newApp1Order.masa_no,
          time: existing.time || newApp1Order.time
        };
        saveFn(updatedOrders);
        setFn(updatedOrders);
      }
      return;
    }

    // Yeni masa/sipariş eklenirken: Sadece Created durumunda ve son 2 saat içindeyse ekle
    if (String(rawPkgStatus).toLowerCase() !== 'created') {
      return;
    }
    if (orderTimestamp) {
      const d = new Date(typeof orderTimestamp === 'number' ? orderTimestamp : orderTimestamp);
      if (!isNaN(d.getTime()) && (Date.now() - d.getTime()) > 2 * 60 * 60 * 1000) {
        return;
      }
    }

    const newOrders = [newApp1Order, ...currentOrders];
    saveFn(newOrders);
    setFn(newOrders);
  } catch (err) {
    console.error(err);
    alert('JSON parse hatası: ' + err);
  }
};

export function formatOrderNote(note: string): string {
  if (!note || typeof note !== 'string') return '';
  const trimmed = note.trim();
  if (!trimmed) return '';

  if (trimmed.includes('\n')) {
    return trimmed
      .split('\n')
      .map(l => l.trim().replace(/^[,.\s-]+|[,.\s-]+$/g, ''))
      .filter(Boolean)
      .join('\n');
  }

  let raw = trimmed;

  let phone = '';
  const phoneRegex = /(?:TEL:?\s*)?(?:0?\s*[5][0-9]{2}[\s\.-]?[0-9]{3}[\s\.-]?[0-9]{2}[\s\.-]?[0-9]{2}|0?[5][0-9]{9})/gi;
  const phoneMatch = raw.match(phoneRegex);
  if (phoneMatch && phoneMatch.length > 0) {
    phone = phoneMatch[0].trim();
    raw = raw.replace(phoneMatch[0], '').trim();
  }

  let line1 = '';
  let line2 = '';

  const mahCadMatch = raw.match(/^(.*?\b(?:MAH\.|MAHALLESİ|MAH|CAD\.|CADDESİ|CAD)\b)/i);
  const fullMahCadMatch = raw.match(/^(.*?\b(?:MAH\.|MAHALLESİ|MAH)\b.*?\b(?:CAD\.|CADDESİ|CAD)\b)/i);

  if (fullMahCadMatch) {
    line1 = fullMahCadMatch[1].trim();
    line2 = raw.substring(fullMahCadMatch[1].length).trim();
  } else if (mahCadMatch) {
    line1 = mahCadMatch[1].trim();
    line2 = raw.substring(mahCadMatch[1].length).trim();
  } else {
    const sokakMatch = raw.match(/^(.*?)(?=\b\d+\.?\s*(?:SKK|SK|SOKAK)\b|\b(?:SKK|SK|SOKAK)\b|\b(?:NO|N|D|DAİRE|KAT|BLOK)\s*\d+)/i);
    if (sokakMatch && sokakMatch[1].trim()) {
      line1 = sokakMatch[1].trim();
      line2 = raw.substring(sokakMatch[1].length).trim();
    } else {
      line1 = raw;
    }
  }

  const clean = (s: string) => s.replace(/^[,.\s-]+|[,.\s-]+$/g, '').trim();
  line1 = clean(line1);
  line2 = clean(line2);
  phone = clean(phone);

  const result = [line1, line2, phone].filter(Boolean);
  return result.join('\n');
}

function TablesGrid() {
  const { orders, setEditingOrder, editingOrderIndex, setOrders, clearCart } = useStore()
  const longPressTimer = useRef<any>(null)
  const isDragging = useRef(false)
  const hasLongPressed = useRef(false)
  const startY = useRef(0)
  const [tgoOrderAction, setTgoOrderAction] = React.useState<any>(null)

  React.useEffect(() => {
    if (!window.api || !window.api.onServerEvent) return;
    const unsub = window.api.onServerEvent((action: string, data: any) => {
      if (action === 'tgo_add_order' && data) {
        processTgoRawData(data, useStore.getState().orders, window.api.saveOrders, setOrders);
      }
    });
    return () => {
      if (window.api && window.api.offServerEvent) window.api.offServerEvent(unsub);
    };
  }, [setOrders]);

  if (orders.length === 0) {
    return (
      <div style={{ textAlign: 'center', marginTop: 100, fontSize: 20, color: 'var(--text-muted)' }}>
        Şu an aktif sipariş / masa bulunmuyor.
      </div>
    )
  }

  const handleDeleteAll = async () => {
    if (await customConfirm("Tüm açık masaları silmek istediğinize emin misiniz?")) {
      if (window.api && window.api.savePastOrder) {
        orders.forEach(o => {
          o.status = "İptal"
          o.completedAt = new Date().toISOString()
          window.api.savePastOrder(o)
        })
      }
      window.api.saveOrders([])
      setOrders([])
    }
  }

  const handlePointerDown = (e: React.PointerEvent, idx: number) => {
    isDragging.current = false
    hasLongPressed.current = false
    startY.current = e.clientY
    longPressTimer.current = setTimeout(() => {
      if (!isDragging.current) {
        hasLongPressed.current = true
        // Toggle prepared status
        const newOrders = [...orders]
        newOrders[idx].status = newOrders[idx].status === 'prepared' ? 'waiting' : 'prepared'
        window.api.saveOrders(newOrders)
        setOrders(newOrders)
      }
    }, 400)
  }

  const handlePointerMove = (e: React.PointerEvent) => {
    if (Math.abs(e.clientY - startY.current) > 10) {
      isDragging.current = true
      if (longPressTimer.current) clearTimeout(longPressTimer.current)
    }
  }

  const handlePointerUp = (_e: React.PointerEvent, idx: number) => {
    if (longPressTimer.current) clearTimeout(longPressTimer.current)
    if (!isDragging.current && !hasLongPressed.current) {
      if (editingOrderIndex === idx) {
        clearCart()
      } else {
        setEditingOrder(idx)
      }
    }
    hasLongPressed.current = false
  }

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 10, gap: '10px' }}>
        <button className="btn btn-danger" style={{ height: 40, padding: '0 20px' }} onClick={handleDeleteAll}>
          Tümünü Sil
        </button>
      </div>
      <div className="grid-cards orders-grid">
        {orders.map((order, idx) => {
          const isEditing = editingOrderIndex === idx
          const parseCustTag = (rawNotes?: string) => {
            let n = String(rawNotes || '')
            const isNew = n.includes('[YENİ]')
            n = n.replace(/\[YENİ\]/g, '').trim()
            const m = /^\[([^\]]+)\]\s*(.*)$/.exec(n)
            if (m) {
              return { customer: m[1].trim(), cleanNote: m[2].trim(), isNew }
            }
            return { customer: null as string | null, cleanNote: n, isNew }
          }
          const isTgoOrd = order.platform === 'trendyol' || String(order.customer_name || '').includes('(TGO)') || Boolean(order.packageStatus || order.tgo_status)
          const isPaketOrd = isTgoOrd || String(order.order_note || '').toLowerCase().includes('paket')
          const rawSt = String(order.packageStatus || order.tgo_status || order.trendyol_status || order.status || 'waiting').trim().toLowerCase()
          const stInfo = (() => {
            if (rawSt.includes('cancel') || rawSt.includes('iptal') || rawSt.includes('reject')) return { key: 'cancelled', label: 'İptal', bg: 'rgba(239,68,68,0.2)', color: '#f87171', border: 'rgba(239,68,68,0.45)' }
            if (rawSt.includes('deliver') || rawSt.includes('teslim') || rawSt.includes('tamamlan')) return { key: 'delivered', label: 'Teslim Edildi', bg: 'rgba(0,150,136,0.22)', color: '#4db6ac', border: 'rgba(0,150,136,0.5)' }
            if (rawSt.includes('ship') || rawSt.includes('yola') || rawSt.includes('on_the_way') || rawSt.includes('gönder')) return { key: 'yola_cikti', label: 'Yola Çıktı', bg: 'rgba(33,150,243,0.22)', color: '#64b5f6', border: 'rgba(33,150,243,0.5)' }
            if (rawSt === 'served' || rawSt.includes('servis')) return { key: 'served', label: 'Servis Edildi', bg: 'rgba(16,185,129,0.22)', color: '#34d399', border: 'rgba(16,185,129,0.5)' }
            if (rawSt === 'prepared' || rawSt.includes('hazırlandı') || rawSt === 'hazir' || rawSt === 'ready' || rawSt.includes('invoice')) return { key: 'prepared', label: 'Hazırlandı', bg: 'rgba(76,175,80,0.22)', color: '#81c784', border: 'rgba(76,175,80,0.5)' }
            if (rawSt.includes('prepar') || rawSt.includes('approv') || rawSt.includes('pick') || rawSt.includes('hazırlan')) return { key: 'preparing', label: 'Hazırlanıyor', bg: 'rgba(245,158,11,0.22)', color: '#fbbf24', border: 'rgba(245,158,11,0.5)' }
            return { key: 'waiting', label: 'Bekliyor', bg: 'rgba(156,163,175,0.16)', color: '#d1d5db', border: 'rgba(156,163,175,0.35)' }
          })()
          const setOrderStatusAt = (nextSt: string) => {
            const newOrders = orders.map((o, oi) => oi === idx ? { ...o, status: nextSt } : o)
            window.api.saveOrders(newOrders)
            setOrders(newOrders)
          }
          const toggleItemsStatusAt = (origIndices: number[], curSt: string) => {
            const nextItemSt = curSt === 'served' ? 'pending' : (curSt === 'prepared' ? 'served' : 'prepared')
            const newOrders = orders.map((o, oi) => {
              if (oi !== idx) return o
              const nextItems = (o.items || []).map((it, ii) => origIndices.includes(ii) ? { ...it, itemStatus: nextItemSt } : it)
              const allServed = nextItems.length > 0 && nextItems.every((it) => String(it.itemStatus || '').toLowerCase() === 'served')
              let nextOrderSt = o.status
              if (allServed) {
                nextOrderSt = isPaketOrd ? 'yola_cikti' : 'served'
              } else if (String(o.status || '').toLowerCase() === 'served' || String(o.status || '').toLowerCase() === 'yola_cikti') {
                nextOrderSt = 'prepared'
              }
              return { ...o, items: nextItems, status: nextOrderSt }
            })
            window.api.saveOrders(newOrders)
            setOrders(newOrders)
          }
          const finalBtnTarget = isPaketOrd ? 'yola_cikti' : 'served'
          const finalBtnLabel = isPaketOrd ? 'Yola Çıktı' : 'Servis Edildi'
          const showTopStatusPill = !['preparing', 'prepared', 'yola_cikti', 'served'].includes(stInfo.key)
          const hasCreatorPill = Boolean(order.createdBy && order.createdBy !== 'Kasa')
          return (
            <div 
              key={idx} 
              className={`table-card order-card-v2 ${isEditing ? 'editing' : ''}`}
              style={order.color ? { borderColor: order.color } : {}}
              onPointerDown={(e) => handlePointerDown(e, idx)}
              onPointerMove={handlePointerMove}
              onPointerUp={(e) => handlePointerUp(e, idx)}
            >
              {isEditing && (
                <button 
                  style={{ position: 'absolute', top: 10, right: 10, background: 'var(--danger)', color: 'white', border: 'none', borderRadius: '50%', width: 24, height: 24, cursor: 'pointer', zIndex: 2 }}
                  onPointerDown={(e) => e.stopPropagation()}
                  onPointerUp={(e) => e.stopPropagation()}
                  onClick={async (e) => { 
                    e.stopPropagation(); 
                    if (await customConfirm(`${order.customer_name} masasını iptal edip silmek istediğinize emin misiniz?`)) {
                      const newOrders = [...orders]
                      const removed = newOrders.splice(idx, 1)[0]
                      removed.status = "İptal"
                      removed.completedAt = new Date().toISOString()
                      if (window.api && window.api.savePastOrder) {
                        window.api.savePastOrder(removed)
                      }
                      window.api.saveOrders(newOrders)
                      setOrders(newOrders)
                      clearCart()
                    }
                  }}
                >
                  ✖
                </button>
              )}
              <div className="tc-header">
                <div className="table-name">{order.customer_name}</div>
                {(showTopStatusPill || hasCreatorPill) && (
                  <div className="tc-meta-row">
                    {showTopStatusPill && (
                      <span
                        className="tc-status-pill"
                        style={{
                          color: stInfo.color,
                          backgroundColor: stInfo.bg,
                          border: `1px solid ${stInfo.border}`
                        }}
                      >
                        {stInfo.label}
                      </span>
                    )}
                    {hasCreatorPill && (
                      <span
                        className="tc-creator-pill"
                        style={{ backgroundColor: order.color || '#10b981' }}
                      >
                        👤 {order.createdBy}
                      </span>
                    )}
                  </div>
                )}
              </div>
              {order.order_note && (
                <div className="tc-note-box">
                  📝 {formatOrderNote(order.order_note)}
                </div>
              )}
              <div className="order-modal-body tc-items-list">
                {(() => {
                  type GroupedRow = { name: string; portion: string; cleanNote: string; customer: string | null; quantity: number; origIndices: number[]; itemStatus: string }
                  const groupedMap = new Map<string, GroupedRow>()
                  let hasAnyCustomerTag = false
                  ;(order.items || []).forEach((it, origIdx) => {
                    const qty = it.quantity || 1
                    const portion = (it.portion && it.portion !== 'Standart') ? it.portion : ''
                    const parsed = parseCustTag(it.notes)
                    if (parsed.customer) hasAnyCustomerTag = true
                    const iSt = String(it.itemStatus || 'pending').toLowerCase()
                    const key = `${parsed.customer || ''}|${it.name}|${portion}|${parsed.cleanNote}|${iSt}`
                    if (groupedMap.has(key)) {
                      const g = groupedMap.get(key)!
                      g.quantity += qty
                      g.origIndices.push(origIdx)
                    } else {
                      groupedMap.set(key, {
                        name: it.name,
                        portion,
                        cleanNote: parsed.cleanNote,
                        customer: parsed.customer,
                        quantity: qty,
                        origIndices: [origIdx],
                        itemStatus: iSt
                      })
                    }
                  })
                  const allRows = Array.from(groupedMap.values())
                  const renderRow = (it: GroupedRow, i: number) => {
                    const isPrep = it.itemStatus === 'prepared'
                    const isServ = it.itemStatus === 'served'
                    const toggleCls = `tc-item-toggle${isServ ? ' is-served' : (isPrep ? ' is-prepared' : '')}`
                    return (
                      <div key={i} className={`tc-item-row${isServ ? ' is-served' : ''}`}>
                        <div className="tc-item-text">
                          <span style={{ color: '#fff', fontWeight: it.quantity > 1 ? 700 : 600 }}>
                            {it.quantity > 1 && (
                              <span className="tc-item-qty">
                                {it.quantity}x
                              </span>
                            )}
                            {it.name}
                          </span>
                          {it.portion && <span className="tc-item-portion">({it.portion})</span>}
                          {it.cleanNote && <div className="tc-item-note">- {it.cleanNote}</div>}
                        </div>
                        <button
                          type="button"
                          className={toggleCls}
                          onPointerDown={(e) => e.stopPropagation()}
                          onPointerUp={(e) => e.stopPropagation()}
                          onClick={(e) => { e.stopPropagation(); toggleItemsStatusAt(it.origIndices, it.itemStatus) }}
                          title="Ürün durumunu değiştir (Bekliyor → Hazır → Servis)"
                          aria-label={isServ ? 'Servis edildi' : (isPrep ? 'Hazır' : 'Hazır olarak işaretle')}
                        >
                          {isServ ? (
                            '✓✓ Servis'
                          ) : isPrep ? (
                            '✓ Hazır'
                          ) : (
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                              <polyline points="20 6 9 17 4 12" />
                            </svg>
                          )}
                        </button>
                      </div>
                    )
                  }
                  if (!hasAnyCustomerTag) {
                    return allRows.map((it, i) => renderRow(it, i))
                  }
                  const byCust = new Map<string, GroupedRow[]>()
                  for (const row of allRows) {
                    const gKey = row.customer || 'Genel'
                    if (!byCust.has(gKey)) byCust.set(gKey, [])
                    byCust.get(gKey)!.push(row)
                  }
                  return Array.from(byCust.entries()).map(([custName, rows], gi) => (
                    <div key={gi} className="tc-cust-group">
                      <div className="tc-cust-title">👤 {custName}</div>
                      {rows.map((it, i) => renderRow(it, i))}
                    </div>
                  ))
                })()}
              </div>
              {isEditing && <div className="tc-editing-hint">(Düzenleniyor)</div>}
              <div className="tc-footer-meta">
                <div className="table-time">Saat: {order.time}</div>
                <div className="table-total">{order.total_amount} ₺</div>
              </div>
              <div
                className="tc-status-seg"
                onPointerDown={(e) => e.stopPropagation()}
                onPointerUp={(e) => e.stopPropagation()}
                onClick={(e) => e.stopPropagation()}
              >
                {[
                  { key: 'preparing', label: 'Hazırlanıyor' },
                  { key: 'prepared', label: 'Hazırlandı' },
                  { key: finalBtnTarget, label: finalBtnLabel }
                ].map((opt) => {
                  const isActive = stInfo.key === opt.key
                  return (
                    <button
                      key={opt.key}
                      type="button"
                      className={`tc-seg-btn st-${opt.key}${isActive ? ' is-active' : ''}`}
                      aria-pressed={isActive}
                      onClick={(e) => {
                        e.stopPropagation()
                        if (!isActive) setOrderStatusAt(opt.key)
                      }}
                    >
                      {opt.label}
                    </button>
                  )
                })}
              </div>
            </div>
          )
        })}
      </div>
      {tgoOrderAction && (
        <TgoStatusModal order={tgoOrderAction} onClose={() => setTgoOrderAction(null)} />
      )}
    </div>
  )
}

function MenuGrid({ onEditPrice }: { onEditPrice: (item: any) => void }) {
  const { menu, activeTab, isSettingsMode } = useStore()
  
  if (!menu) return null
  
  const getCategoryData = () => {
    if (!menu.categories) return []
    const catIndex = activeTab - 1
    if (catIndex >= 0 && catIndex < menu.categories.length) {
      return menu.categories[catIndex].items
    }
    return []
  }

  const items = getCategoryData()

  const getDrinkColor = (name: string) => {
    const n = name.toLowerCase()
    if (n.includes('kutu kola') || n.includes('sise kola') || n.includes('şişe kola')) return 'var(--danger)'
    if (n.includes('ayran') && !n.includes('açık')) return '#827717'
    if (n.includes('açık ayran') || n.includes('acik ayran')) return '#9E9D24'
    if (n.includes('zero')) return '#424242'
    if (n.includes('şalgam') || n.includes('salgam')) return '#6A1B9A'
    if (n === 'su') return 'var(--info)'
    if (n.includes('sprite')) return 'var(--success)'
    if (n.includes('fanta')) return 'var(--primary)'
    if (n.includes('soda')) return '#2E7D32'
    return 'var(--info)'
  }

  const getCardStyle = (name: string, tabIndex: number) => {
    const n = name.toLocaleLowerCase('tr-TR')
    // İçecek (3)
    if (tabIndex === 3) return { bg: getDrinkColor(name), text: 'white' }

    if (n.includes('tombik')) return { bg: '#388E3C', text: 'white' } // yeşil
    if (n.includes('usul')) return { bg: '#D32F2F', text: 'white' } // kırmızı (eski usul, hatay usulü vb)
    if (n.includes('xl dürüm') || n.includes('xl durum')) return { bg: '#F9A825', text: 'black' } // koyu sarı
    if (n.includes('dürüm') || n.includes('durum') || n.includes('döneri')) return { bg: '#FFEB3B', text: 'black' } // sarı (dürüm, biga döneri vb)
    if (['porsiyon', 'beyti', 'iskender', 'pilav üstü', 'pilav ustu'].some(x => n.includes(x))) return { bg: '#B71C1C', text: 'white' }

    return { bg: '#2C2C2C', text: 'white' }
  }

  // To trigger order modal (implemented via global event or simple zustand state for modal)
  // Let's add modal trigger state to zustand.
  const openModal = async (item: any) => {
    if (isSettingsMode) {
      onEditPrice(item)
    } else {
      window.dispatchEvent(new CustomEvent('open-order-modal', { detail: item }))
    }
  }

  const { orderNote, setOrderNote } = useStore()

  const [suggestions, setSuggestions] = React.useState<string[]>([])
  const [cycleIndex, setCycleIndex] = React.useState<number>(-1)
  const cycleData = React.useRef({ prefix: "", suffix: "", options: [] as string[] })
  const textareaRef = React.useRef<HTMLTextAreaElement>(null)

  const handleNoteChange = (e: React.ChangeEvent<HTMLTextAreaElement>) => {
    let val = e.target.value
    
    // Auto format 10-digit phone numbers (530 123 45 67)
    const formattedVal = val.replace(/(?<!\d)(\d{10})(?!\d)/g, (match) => {
      return `${match.slice(0,3)} ${match.slice(3,6)} ${match.slice(6,8)} ${match.slice(8,10)}`
    })
    
    let cursorPos = e.target.selectionStart
    if (formattedVal !== val) {
      // If a number was formatted, cursor needs to shift right to account for added spaces
      cursorPos += (formattedVal.length - val.length)
      val = formattedVal
      setTimeout(() => {
        if (textareaRef.current) {
          textareaRef.current.setSelectionRange(cursorPos, cursorPos)
        }
      }, 0)
    }
    
    // Only reset cycle if it's an actual user typing event, not our programmatic update
    // e.nativeEvent exists when the user types
    if (e.nativeEvent) {
      setCycleIndex(-1)
    }
    
    setOrderNote(val)
    
    const textBefore = val.slice(0, cursorPos)
    
    const words = textBefore.split(/\s+/).filter(Boolean)
    let bestSegment = ""
    let bestMatches: string[] = []
    
    const hasMahalle = val.includes(" MAH.")
    
    // Check combinations of the last 1 to 3 words
    for (let i = Math.max(0, words.length - 3); i < words.length; i++) {
      const testSeg = words.slice(i).join(' ')
      if (testSeg.length >= 2) {
        const q = testSeg.toLocaleLowerCase('tr-TR')
        let matches = addresses.filter((a: string) => a.toLocaleLowerCase('tr-TR').includes(q))
        
        if (matches.length > 0) {
          if (!hasMahalle) {
            const mahalleMatches = matches.filter(a => a.endsWith(" MAH."))
            if (mahalleMatches.length > 0) {
              matches = mahalleMatches
            }
          } else {
            matches = matches.filter(a => !a.endsWith(" MAH."))
          }
          
          if (matches.length > 0) {
            bestSegment = testSeg
            
            matches.sort((a: string, b: string) => {
              const aStart = a.toLocaleLowerCase('tr-TR').startsWith(q)
              const bStart = b.toLocaleLowerCase('tr-TR').startsWith(q)
              if (aStart && !bStart) return -1
              if (!aStart && bStart) return 1
              return 0
            })
            
            bestMatches = matches
            break // Found the longest matching phrase
          }
        }
      }
    }

    if (bestMatches.length > 0) {
      setSuggestions(bestMatches.slice(0, 5))
      // Store the matched segment length so applySuggestion knows how much to replace
      textareaRef.current!.dataset.matchLength = bestSegment.length.toString()
    } else {
      setSuggestions([])
      if (textareaRef.current) textareaRef.current.dataset.matchLength = "0"
    }
  }

  const applySuggestion = (sug: string) => {
    if (!textareaRef.current) return
    const cursorPos = textareaRef.current.selectionStart
    
    let prefix = ""
    let suffix = ""
    
    if (cycleIndex !== -1) {
      prefix = cycleData.current.prefix
      suffix = cycleData.current.suffix
    } else {
      const textBefore = orderNote.slice(0, cursorPos)
      const matchLen = parseInt(textareaRef.current.dataset.matchLength || "0", 10)
      prefix = textBefore.slice(0, textBefore.length - matchLen)
      suffix = orderNote.slice(cursorPos)
    }
    
    const newTextBefore = prefix + sug + " "
    const newText = newTextBefore + suffix
    setOrderNote(newText)
    setSuggestions([])
    setCycleIndex(-1)
    
    setTimeout(() => {
      textareaRef.current?.focus()
      textareaRef.current?.setSelectionRange(newTextBefore.length, newTextBefore.length)
    }, 10)
  }

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Tab' && suggestions.length > 0) {
      e.preventDefault()
      
      let nextIndex = 0
      let options = suggestions
      let prefix = ""
      let suffix = ""
      
      if (cycleIndex === -1) {
        // Start cycle
        const cursorPos = textareaRef.current!.selectionStart
        const textBefore = orderNote.slice(0, cursorPos)
        const matchLen = parseInt(textareaRef.current!.dataset.matchLength || "0", 10)
        
        prefix = textBefore.slice(0, textBefore.length - matchLen)
        suffix = orderNote.slice(cursorPos)
        options = suggestions
        
        cycleData.current = { prefix, suffix, options }
        nextIndex = 0
      } else {
        // Continue cycle
        prefix = cycleData.current.prefix
        suffix = cycleData.current.suffix
        options = cycleData.current.options
        nextIndex = (cycleIndex + 1) % options.length
      }
      
      setCycleIndex(nextIndex)
      
      const sug = options[nextIndex]
      const newTextBefore = prefix + sug + " "
      const newText = newTextBefore + suffix
      
      setOrderNote(newText)
      
      setTimeout(() => {
        textareaRef.current?.focus()
        textareaRef.current?.setSelectionRange(newTextBefore.length, newTextBefore.length)
      }, 10)
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <div className="grid-cards" style={{ flex: 1, alignContent: 'start' }}>
        {items.length === 0 && (
          <div 
            className="menu-card" 
            style={{ backgroundColor: 'transparent', border: '2px dashed var(--primary)', color: 'var(--primary)', display: 'flex', alignItems: 'center', justifyContent: 'center', cursor: 'pointer' }}
            onClick={() => {
              localStorage.setItem('settings-tab', 'menu')
              window.dispatchEvent(new CustomEvent('open-settings-modal'))
            }}
          >
            <div className="card-title" style={{ textAlign: 'center' }}>+ Ürün Oluştur</div>
          </div>
        )}
        {items.map((item: any, idx: number) => {
          return (
            <div 
              key={idx} 
              className="menu-card" 
              style={{ backgroundColor: item.color || getCardStyle(item.name, activeTab).bg, color: item.textColor || getCardStyle(item.name, activeTab).text }}
              onClick={() => openModal(item)}
            >
              <div className="card-title">{item.name}</div>
              <div className="card-price">
                {isSettingsMode ? 'Fiyat Düzenle' : `${item.options[0].price} ₺`}
              </div>
            </div>
          )
        })}
      </div>
      
      {!isSettingsMode && (
        <div style={{ padding: '15px 20px', marginTop: 'auto', backgroundColor: 'var(--bg-panel)', borderTop: '1px solid var(--border-color)', display: 'flex', flexDirection: 'column', gap: '5px' }}>
          {suggestions.length > 0 && (
            <div style={{ display: 'flex', gap: '8px', overflowX: 'auto', paddingBottom: '5px' }}>
              {suggestions.map((s, i) => {
                const isActive = i === cycleIndex
                return (
                  <button 
                    key={i} 
                    onClick={() => applySuggestion(s)}
                    style={{ 
                      whiteSpace: 'nowrap', 
                      backgroundColor: isActive ? '#fff' : '#2a2a2a', 
                      color: isActive ? '#000' : '#fff', 
                      border: '1px solid #444', 
                      borderRadius: '12px', 
                      padding: '4px 10px', 
                      fontSize: '12px', 
                      cursor: 'pointer',
                      transition: 'all 0.1s ease'
                    }}
                  >
                    {s}
                  </button>
                )
              })}
              <div style={{ alignSelf: 'center', fontSize: '11px', color: 'var(--text-muted)', marginLeft: '10px', whiteSpace: 'nowrap' }}>(Hızlı yazmak için Tab'a basın)</div>
            </div>
          )}
          <textarea 
            ref={textareaRef}
            className="cart-input" 
            style={{ width: '100%', fontSize: '14px', minHeight: '130px', resize: 'vertical', padding: '12px 16px' }}
            placeholder="✍️ Sipariş / Adres Notu..." 
            value={orderNote}
            onChange={handleNoteChange}
            onKeyDown={handleKeyDown}
          />
        </div>
      )}
    </div>
  )
}

function TgoStatusModal({ order, onClose }: { order: any, onClose: () => void }) {
  const handleAction = async (statusType: 'picked' | 'invoiced' | 'shipped' | 'delivered', label: string) => {
    if (await customConfirm(`Siparişi "${label}" olarak işaretlemek istediğinize emin misiniz?`)) {
      try {
        const pkgId = order.packageId || order.id;
        const res = await window.api.updateTgoOrderStatus(pkgId, statusType);
        if (res && res.success) {
          customAlert("TGO Sipariş Durumu güncellendi!", "success");
        } else {
          customAlert("TGO güncelleme hatası: " + (res?.error || "Bilinmeyen hata"), "error");
        }
      } catch (err: any) {
        customAlert("Hata oluştu: " + err.message, "error");
      }
      onClose();
    }
  }

  return (
    <div style={{ position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, backgroundColor: 'rgba(0,0,0,0.8)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 9999 }}>
      <div style={{ backgroundColor: 'var(--bg-panel)', padding: 30, borderRadius: 12, minWidth: 400, border: '1px solid var(--border-color)' }}>
        <h2 style={{ marginTop: 0, marginBottom: 20 }}>TGO Sipariş İşlemleri</h2>
        <div style={{ marginBottom: 20, color: '#aaa', fontSize: 14 }}>
          Müşteri: <strong style={{ color: '#fff' }}>{order.customer_name}</strong><br/>
          Sipariş No: {order.packageId || order.id}
        </div>
        
        <div style={{ display: 'flex', flexDirection: 'column', gap: 15 }}>
          <button className="btn" style={{ backgroundColor: '#1976D2', color: 'white', padding: '12px', fontSize: 16 }} onClick={() => handleAction('picked', 'Kabul Edildi / Hazırlanıyor')}>
            Siparişi Kabul Et (Hazırlanıyor)
          </button>
          <button className="btn" style={{ backgroundColor: '#F57C00', color: 'white', padding: '12px', fontSize: 16 }} onClick={() => handleAction('invoiced', 'Hazırlandı')}>
            Hazırlandı (Fatura Kesildi)
          </button>
          <button className="btn" style={{ backgroundColor: '#00796B', color: 'white', padding: '12px', fontSize: 16 }} onClick={() => handleAction('shipped', 'Yola Çıktı')}>
            Sipariş Yola Çıktı
          </button>
          <button className="btn" style={{ backgroundColor: '#388E3C', color: 'white', padding: '12px', fontSize: 16 }} onClick={() => handleAction('delivered', 'Teslim Edildi')}>
            Sipariş Teslim Edildi
          </button>
        </div>

        <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: 30 }}>
          <button className="btn" style={{ backgroundColor: '#424242', padding: '10px 20px' }} onClick={onClose}>Kapat</button>
        </div>
      </div>
    </div>
  )
}
