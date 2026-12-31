import { useEffect, useState } from 'react'
import { useStore, Order } from '../store'
import { ChevronUp, X } from 'lucide-react'

export default function CartPanel() {
  const { cart, orders, editingOrderIndex, clearCart, setOrders, removeFromCart, setCart, customerName, setCustomerName, orderNote, setOrderNote } = useStore()
  const [isMobileExpanded, setIsMobileExpanded] = useState(false)

  const isEditing = editingOrderIndex !== null

  useEffect(() => {
    if (isEditing && orders[editingOrderIndex]) {
      setCustomerName(orders[editingOrderIndex].customer_name)
      setOrderNote(orders[editingOrderIndex].order_note || '')
      setCart(orders[editingOrderIndex].items)
    }
  }, [editingOrderIndex])

  const cartTotal = cart.reduce((sum, item) => {
    const qty = Math.max(1, Number((item as any).quantity ?? (item as any).qty) || 1)
    return sum + (Number(item.price) || 0) * qty
  }, 0)

  const handleSave = async () => {
    if (!customerName.trim() && cart.length === 0) return
    
    let finalCustomerName = customerName.trim()
    if (!finalCustomerName) {
      const todayKey = `sarac_last_masa_${new Date().toLocaleDateString('en-CA', { timeZone: 'Europe/Istanbul' })}`
      const savedNo = Number(localStorage.getItem(todayKey)) || 0
      const maxActiveNo = orders.reduce((max, o) => {
        const m = /^Masa (\d+)$/.exec(String(o?.customer_name || '').trim())
        return m ? Math.max(max, Number(m[1])) : max
      }, 0)
      let no = Math.max(savedNo, maxActiveNo) + 1
      while (orders.some(o => o.customer_name === `Masa ${no}`)) no++
      localStorage.setItem(todayKey, String(no))
      finalCustomerName = `Masa ${no}`
    }

    const newOrder: Order = {
      customer_name: finalCustomerName,
      order_note: orderNote,
      time: new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
      items: cart,
      total_amount: cartTotal,
      status: 'waiting',
      createdBy: 'Kasa'
    }
    const newOrders = [newOrder, ...orders]
    window.api.saveOrders(newOrders)
    setOrders(newOrders)
    clearCart()
    setCustomerName('')
    setOrderNote('')
  }

  const handleUpdate = () => {
    if (!isEditing) return
    const newOrders = [...orders]
    newOrders[editingOrderIndex] = {
      ...newOrders[editingOrderIndex],
      customer_name: customerName,
      order_note: orderNote,
      items: cart,
      total_amount: cartTotal
    }
    window.api.saveOrders(newOrders)
    setOrders(newOrders)
    clearCart()
    setCustomerName('')
    setOrderNote('')
  }

  const handleCloseBill = () => {
    if (!isEditing) return
    const targetOrder = orders[editingOrderIndex]
    const orderToClose: Order = {
      ...targetOrder,
      customer_name: customerName || targetOrder.customer_name,
      order_note: orderNote || targetOrder.order_note,
      items: cart.length > 0 ? cart : targetOrder.items,
      total_amount: cart.length > 0 ? cartTotal : targetOrder.total_amount,
      status: 'Tamamlandı',
      completedAt: new Date().toISOString(),
      createdBy: targetOrder.createdBy || 'Kasa',
      color: targetOrder.color
    }
    const newOrders = orders.filter((_, i) => i !== editingOrderIndex)
    window.api.saveOrders(newOrders)
    setOrders(newOrders)
    
    // Günlük kazanca ekle
    const currentTotal = parseFloat(localStorage.getItem('dailyTotal') || '0')
    localStorage.setItem('dailyTotal', (currentTotal + orderToClose.total_amount).toString())
    window.dispatchEvent(new Event('daily-total-updated'))

    if (window.api && window.api.savePastOrder) {
      window.api.savePastOrder(orderToClose)
    }

    clearCart()
    setCustomerName('')
  }

  const handlePrint = () => {
    window.api.printReceipt({
      customerName: customerName || 'Yeni Sipariş',
      order_note: orderNote,
      time: new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }),
      items: cart,
      totalAmount: cartTotal,
      groupMembers: isEditing ? orders[editingOrderIndex]?.groupMembers : undefined
    })
  }

  const cartCustomerSubtotals = (() => {
    const byCust = new Map<string, number>()
    let hasTags = false
    for (const item of cart) {
      let n = String(item.notes || '').replace(/\[YENİ\]/g, '').trim()
      const m = /^\[([^\]]+)\]/.exec(n)
      if (m) hasTags = true
      const key = m ? m[1].trim() : 'Genel'
      const qty = Math.max(1, Number((item as any).quantity ?? (item as any).qty) || 1)
      byCust.set(key, (byCust.get(key) || 0) + (Number(item.price) || 0) * qty)
    }
    if (!hasTags) return [] as Array<{ name: string; subtotal: number }>
    const members = isEditing && Array.isArray(orders[editingOrderIndex]?.groupMembers)
      ? orders[editingOrderIndex]!.groupMembers!
      : []
    const out: Array<{ name: string; subtotal: number }> = []
    byCust.forEach((rawSum, name) => {
      const norm = name.trim().toLocaleLowerCase('tr-TR')
      const matched = members.find((m) => m && String(m.name || '').trim().toLocaleLowerCase('tr-TR') === norm)
      const disc = Number(matched?.discountTl) || 0
      out.push({ name, subtotal: Math.max(0, rawSum - disc) })
    })
    return out
  })()

  const getCartItemStyle = (name: string) => {
    const n = name.toLocaleLowerCase('tr-TR')
    
    // İçecekler kendi renklerinde
    if (n.includes('kutu kola') || n.includes('sise kola') || n.includes('şişe kola')) return { bg: '#B71C1C', text: 'white' }
    if (n.includes('ayran') && !n.includes('açık') && !n.includes('acik')) return { bg: '#827717', text: 'white' }
    if (n.includes('açık ayran') || n.includes('acik ayran')) return { bg: '#9E9D24', text: 'white' }
    if (n.includes('zero')) return { bg: '#424242', text: 'white' }
    if (n.includes('şalgam') || n.includes('salgam')) return { bg: '#6A1B9A', text: 'white' }
    if (n === 'su') return { bg: '#0288D1', text: 'white' }
    if (n.includes('sprite')) return { bg: '#2E7D32', text: 'white' }
    if (n.includes('fanta')) return { bg: '#E65100', text: 'white' }
    if (n.includes('soda')) return { bg: '#388E3C', text: 'white' }

    if (n.includes('tombik')) return { bg: '#388E3C', text: 'white' }
    if (n.includes('usul')) return { bg: '#D32F2F', text: 'white' }
    if (n.includes('xl dürüm') || n.includes('xl durum')) return { bg: '#F9A825', text: 'black' }
    if (n.includes('dürüm') || n.includes('durum') || n.includes('döneri')) return { bg: '#FFEB3B', text: 'black' }
    if (['porsiyon', 'beyti', 'iskender', 'pilav üstü', 'pilav ustu'].some(x => n.includes(x))) return { bg: '#B71C1C', text: 'white' }
    
    return { bg: '#2C2C2C', text: 'white' }
  }

  return (
    <>
      <div className="cart-mobile-mini-bar" onClick={() => setIsMobileExpanded(true)}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
          <ChevronUp size={20} />
          <span>Sepeti Gör ({cart.length} Ürün)</span>
        </div>
        <div>{cartTotal} ₺</div>
      </div>

      <div className={`cart-panel ${isMobileExpanded ? 'expanded' : ''}`}>
        <div className="cart-mobile-header" style={{ display: 'none', justifyContent: 'space-between', alignItems: 'center', padding: '10px', backgroundColor: 'var(--bg-panel)', borderBottom: '1px solid var(--bg-hover)' }}>
          <span style={{ fontWeight: 'bold', fontSize: '18px' }}>Sepetim</span>
          <button onClick={() => setIsMobileExpanded(false)} style={{ background: 'transparent', border: 'none', color: 'white', cursor: 'pointer', display: 'flex' }}>
            <X size={24} />
          </button>
        </div>

        <div className="cart-header" style={{ padding: '10px', backgroundColor: 'transparent', borderBottom: 'none' }}>
        <input 
          className="cart-input" 
          placeholder="🏷️ Masa No / İsim" 
          value={customerName}
          onChange={(e) => setCustomerName(e.target.value)}
          style={{ width: '100%', padding: '10px 14px', fontSize: '16px', fontWeight: 'bold', color: isEditing ? 'var(--primary)' : 'white' }}
        />
      </div>

      <div className="cart-items">
        {cart.map((item, idx) => {
          const style = getCartItemStyle(item.name)
          const qty = Math.max(1, Number((item as any).quantity ?? (item as any).qty) || 1)
          const linePrice = (Number(item.price) || 0) * qty
          return (
            <div key={idx} className="cart-item" style={{ backgroundColor: style.bg, color: style.text, borderColor: style.bg }}>
              <div className="cart-item-header">
                <div className="cart-item-name" style={{ color: style.text }}>{qty > 1 ? `${qty}x ` : ''}{item.name} {item.portion && item.portion !== 'Standart' ? `(${item.portion})` : ''}</div>
                <div className="cart-item-price" style={{ color: style.text === 'black' ? '#1B5E20' : 'var(--success)' }}>{linePrice} ₺</div>
              </div>
              {item.notes && <div className="cart-item-notes" style={{ color: style.text === 'black' ? '#444' : 'rgba(255, 255, 255, 0.7)' }}>{item.notes}</div>}
              <div style={{ textAlign: 'right' }}>
                <button 
                  className="btn btn-danger" 
                  style={{ padding: '4px 10px', fontSize: 12, backgroundColor: style.text === 'black' ? '#D32F2F' : undefined, color: 'white', border: 'none' }}
                  onClick={() => removeFromCart(idx)}
                >
                  Sil
                </button>
              </div>
            </div>
          )
        })}
      </div>

      {cartCustomerSubtotals.length > 0 && (
        <div className="cart-cust-breakdown">
          {cartCustomerSubtotals.map((c, i) => (
            <div key={i} className="cart-cust-row">
              <span>👤 {c.name}</span>
              <span>{c.subtotal} ₺</span>
            </div>
          ))}
        </div>
      )}

      <div className="cart-total-box">
        <div className="cart-total-val">{cartTotal} ₺</div>
      </div>

      <div style={{ display: 'flex', gap: 10 }}>
        <button className="btn btn-danger" style={{ flex: 1, height: 38 }} onClick={clearCart}>
          İptal
        </button>
        <button className="btn btn-info" style={{ flex: 1, height: 38 }} onClick={handlePrint}>
          Yazdır
        </button>
      </div>

      <div style={{ display: 'flex', gap: 10, marginTop: 5 }}>
        {!isEditing ? (
          <button className="btn btn-primary" style={{ flex: 1, height: 48, fontSize: 16 }} onClick={handleSave}>
            MASAYI AÇ
          </button>
        ) : (
          <>
            <button className="btn btn-info" style={{ flex: 1, height: 48, fontSize: 15 }} onClick={handleUpdate}>
              GÜNCELLE
            </button>
            <button className="btn btn-success" style={{ flex: 1, height: 48, fontSize: 15 }} onClick={handleCloseBill}>
              ÖDENDİ
            </button>
          </>
        )}
      </div>
    </div>
    </>
  )
}
