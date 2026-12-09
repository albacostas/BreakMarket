import { useEffect, useState } from 'react'
import { TrendingUp, WalletCards, X } from 'lucide-react'
import { betService, orderService } from '../services/api.js'
import { useAuth } from '../context/AuthContext.jsx'

const orderStatusLabel = { PENDING: 'Pendiente', COMPLETED: 'Ejecutado', FAILED: 'Fallido' }
const ticketStateLabel = { PENDING: 'Activa', REDEEMED: 'Ganada', LOST: 'Perdida' }

export default function Portfolio() {
  const [tab, setTab] = useState('active')
  const [bets, setBets] = useState([])
  const [orders, setOrders] = useState([])
  const [ordersLoading, setOrdersLoading] = useState(false)
  const [ordersError, setOrdersError] = useState('')
  const [cancelling, setCancelling] = useState('')
  const { user } = useAuth()
  useEffect(() => { betService.portfolio(tab, user?.id).then(setBets).catch(() => setBets([])) }, [tab, user?.id])

  useEffect(() => {
    if (tab !== 'orders') return
    if (!user?.id) {
      setOrders([])
      return
    }
    setOrdersLoading(true)
    setOrdersError('')
    orderService.portfolio(user.id)
      .then(setOrders)
      .catch(() => {
        setOrders([])
        setOrdersError('No se pudieron cargar tus pedidos.')
      })
      .finally(() => setOrdersLoading(false))
  }, [tab, user?.id])

  // Refresh portfolio and balance when polling detects changes
  useEffect(() => {
    const refresh = () => {
      betService.portfolio(tab, user?.id).then(setBets).catch(() => setBets([]))
      if (tab === 'orders' && user?.id) {
        orderService.portfolio(user.id).then(setOrders).catch(() => setOrders([]))
      }
    }
    window.addEventListener('bm-portfolio-refresh', refresh)
    window.addEventListener('bm-balance-refresh', refresh)
    return () => {
      window.removeEventListener('bm-portfolio-refresh', refresh)
      window.removeEventListener('bm-balance-refresh', refresh)
    }
  }, [tab, user?.id])

  const cancelOrder = async (order) => {
    setCancelling(order.id)
    setOrdersError('')
    try {
      await orderService.cancel(order.betId, order.id)
      setOrders((current) => current.filter((item) => item.id !== order.id))
    } catch {
      setOrdersError('No se pudo cancelar el pedido. Puede que ya se haya ejecutado.')
    } finally {
      setCancelling('')
    }
  }

  return (
    <div className="portfolio-page">
      <h1>Mi álbum de tickets</h1>
      <section className="stats-grid" aria-label="Resumen de cartera">
        <article className="balance-card glass"><div><span>Karma Coins disponibles</span><button type="button" aria-label="Cartera"><WalletCards size={17} /></button></div><strong>{(user?.balance || 0).toLocaleString('es-ES')} <b>💔</b></strong></article>
        {user?.id ? (
          <>
            <article className="glass"><span>Total invertido</span><strong>1.130 <b>💔</b></strong><small><TrendingUp size={14} /> Esta semana</small></article>
            <article className="glass"><span>Beneficio neto</span><strong className="positive">+320 <b>💔</b></strong><small>ROI +28.3%</small></article>
          </>
        ) : (
          <>
            <article className="glass"><span>Total invertido</span><strong>0 <b>💔</b></strong><small>Inicia sesión para ver tus estadísticas</small></article>
            <article className="glass"><span>Beneficio neto</span><strong>0 <b>💔</b></strong><small>Inicia sesión para ver tus estadísticas</small></article>
          </>
        )}
      </section>
      <section className="portfolio-list glass">
        <div className="tabs" role="tablist" aria-label="Estado de apuestas">
          <button type="button" role="tab" aria-selected={tab === 'active'} className={tab === 'active' ? 'active' : ''} onClick={() => setTab('active')}>Activas</button>
          <button type="button" role="tab" aria-selected={tab === 'resolved'} className={tab === 'resolved' ? 'active' : ''} onClick={() => setTab('resolved')}>Resueltas</button>
          <button type="button" role="tab" aria-selected={tab === 'orders'} className={tab === 'orders' ? 'active' : ''} onClick={() => setTab('orders')}>Pedidos</button>
        </div>
        {tab === 'orders' ? (
          ordersLoading ? <div className="empty-state">Cargando pedidos...</div> : ordersError ? (
            <p className="form-error" role="alert">{ordersError}</p>
          ) : orders.length ? (
            <div className="ticket-grid">
              {orders.map((order) => (
                <article className="bet-row ticket-card order-card" key={order.id}>
                  <span className="ticket-serial" aria-hidden="true">AUTO</span>
                  <div className="bet-row-main">
                    <h3>{order.market}</h3>
                    <p>{order.option} · {order.type === 'BUY_HIGHER' ? 'si cuota >' : 'si cuota <'} {order.targetRate.toFixed(2)} · {order.time}</p>
                  </div>
                  <span className={`ticket-state order-status-${order.status.toLowerCase()}`}>{orderStatusLabel[order.status] || order.status}</span>
                  <div className="ticket-foot">
                    <div className="bet-amount"><span>Posiciones</span><strong>{order.quantity}</strong></div>
                    {order.status === 'PENDING' && (
                      <button type="button" className="order-cancel" onClick={() => cancelOrder(order)} disabled={cancelling === order.id}>
                        <X size={14} /> {cancelling === order.id ? 'Cancelando...' : 'Cancelar'}
                      </button>
                    )}
                  </div>
                </article>
              ))}
            </div>
          ) : <div className="empty-state">No tienes pedidos programados.</div>
        ) : bets.length ? (
          <div className="ticket-grid">
            {bets.map((bet) => {
              const won = bet.state === 'REDEEMED'
              const lost = bet.state === 'LOST'
              const unknown = bet.status === 'UNKNOWN'
              const payoutLabel = lost ? 'PERDIDA · 0 💔' : `GANADA · +${bet.potential} 💔`
              const serial = String(bet.id || '').replace(/[^a-z0-9]/gi, '').slice(-4).toUpperCase() || '0000'
              return (
                <article className={`bet-row ticket-card state-${String(bet.state).toLowerCase()}`} key={bet.id}>
                  <span className="ticket-serial" aria-hidden="true">Nº {serial}</span>
                  <div className="bet-row-main">
                    <h3>{bet.market}</h3>
                    <p>Tu posición: {bet.option} · {bet.amount} {bet.amount === 1 ? 'ficha' : 'fichas'} · cuota x{bet.odds.toFixed(2)}</p>
                    {bet.status === 'RESOLVED' && (
                      <small className="bet-resolution">
                        {won
                          ? `Liquidada${bet.resolvedDate ? ` · ${bet.resolvedDate}` : ''} · payout ${bet.potential} 💔`
                          : `Liquidada${bet.resolvedDate ? ` · ${bet.resolvedDate}` : ''} · sin premio`}
                      </small>
                    )}
                    {unknown && <small className="bet-resolution">No se pudo determinar el estado del ticket. Actualiza la página o inténtalo más tarde.</small>}
                    {bet.status !== 'RESOLVED' && bet.marketState === 'CLOSED' && (
                      <small className="bet-resolution">Mercado cerrado, pendiente de liquidación por un administrador.</small>
                    )}
                  </div>
                  <span className="ticket-state">{ticketStateLabel[bet.state] || bet.state}</span>
                  <div className="ticket-foot">
                    <div className="bet-amount"><span>Apostado</span><strong>{bet.amount} 💔</strong></div>
                    {unknown
                      ? <b className="result">Resultado no disponible</b>
                      : bet.status === 'RESOLVED'
                      ? <b className={`result ${won ? 'result-win' : 'result-loss'}`}>{payoutLabel}</b>
                      : <div className="potential"><span>Retorno potencial</span><strong>{bet.potential} 💔</strong></div>}
                  </div>
                </article>
              )
            })}
          </div>
        ) : <div className="empty-state">No tienes apuestas en esta sección.</div>}
      </section>
    </div>
  )
}
