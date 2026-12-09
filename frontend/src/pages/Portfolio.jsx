import { useEffect, useState } from 'react'
import { TrendingUp, WalletCards, X, Ghost, Trophy, Skull, Package } from 'lucide-react'
import { betService, orderService } from '../services/api.js'
import { useAuth } from '../context/AuthContext.jsx'

const orderStatusLabel = { PENDING: 'Pendiente', COMPLETED: 'Ejecutado', FAILED: 'Fallido' }
const ticketStateLabel = { PENDING: 'Activa', REDEEMED: 'Ganada', LOST: 'Perdida' }

const tierFor = (amount) => {
  const n = Number(amount) || 0
  if (n >= 100) return 'MEGA'
  if (n >= 50) return 'JUMBO'
  return 'ESTÁNDAR'
}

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

  const [stats, setStats] = useState({ invested: 0, profit: 0, roi: null })

  const loadStats = async () => {
    if (!user?.id) {
      setStats({ invested: 0, profit: 0, roi: null })
      return
    }
    try {
      const [active, resolved] = await Promise.all([
        betService.portfolio('active', user.id).catch(() => []),
        betService.portfolio('resolved', user.id).catch(() => []),
      ])
      const invested = active.reduce((sum, t) => sum + (Number(t.amount) || 0), 0)
      const resolvedCost = resolved.reduce((sum, t) => sum + (Number(t.amount) || 0), 0)
      const profit = resolved.reduce((sum, t) => {
        if (t.state === 'REDEEMED') return sum + ((Number(t.potential) || 0) - (Number(t.amount) || 0))
        if (t.state === 'LOST') return sum - (Number(t.amount) || 0)
        return sum
      }, 0)
      setStats({ invested, profit, roi: resolvedCost > 0 ? (profit / resolvedCost) * 100 : null })
    } catch {
      // keep previous stats on error
    }
  }

  useEffect(() => { loadStats() }, [user?.id])
  useEffect(() => {
    window.addEventListener('bm-portfolio-refresh', loadStats)
    window.addEventListener('bm-balance-refresh', loadStats)
    return () => {
      window.removeEventListener('bm-portfolio-refresh', loadStats)
      window.removeEventListener('bm-balance-refresh', loadStats)
    }
  }, [user?.id])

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
            <article className="glass"><span>Total invertido</span><strong>{stats.invested.toLocaleString('es-ES')} <b>💔</b></strong><small><TrendingUp size={14} /> En juego ahora</small></article>
            <article className="glass"><span>Beneficio neto</span><strong className={stats.profit < 0 ? 'negative' : 'positive'}>{stats.profit >= 0 ? '+' : ''}{stats.profit.toLocaleString('es-ES')} <b>💔</b></strong><small>{stats.roi === null ? 'Sin apuestas resueltas' : `ROI ${stats.roi >= 0 ? '+' : ''}${stats.roi.toFixed(1)}%`}</small></article>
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
                <article className="pack booster pack-order" key={order.id}>
                  <span className="booster-crimp" aria-hidden="true" />
                  <div className="booster-body">
                    <span className="booster-tier">{tierFor(order.quantity)}</span>
                    <div className="booster-art" aria-hidden="true">
                      <Package size={72} strokeWidth={1.4} />
                      <i className="booster-shine" />
                    </div>
                    <div className="booster-band"><span>Pedido</span><strong>Pack</strong></div>
                    <div className="booster-info">
                      <h3>{order.market}</h3>
                      <p className="pack-option">{order.option} · si cuota {order.type === 'BUY_HIGHER' ? '>' : '<'} {order.targetRate.toFixed(2)}</p>
                      <dl className="pack-grid">
                        <div><dt>Condición</dt><dd>{order.type === 'BUY_HIGHER' ? 'Alta' : 'Baja'}</dd></div>
                        <div><dt>Franja</dt><dd>{order.time}</dd></div>
                        <div><dt>Posiciones</dt><dd>{order.quantity}</dd></div>
                      </dl>
                      <footer className="pack-foot">
                        <span className="pack-serial">Nº {String(order.id || '').replace(/[^a-z0-9]/gi, '').slice(-4).toUpperCase() || '0000'}</span>
                        <div className="pack-foot-actions">
                          <span className={`order-status order-status-${order.status.toLowerCase()}`}>{orderStatusLabel[order.status] || order.status}</span>
                          {order.status === 'PENDING' && (
                            <button type="button" className="pack-open" onClick={() => cancelOrder(order)} disabled={cancelling === order.id}>
                              <X size={13} /> {cancelling === order.id ? 'Cancelando...' : 'Cancelar sobre'}
                            </button>
                          )}
                        </div>
                      </footer>
                    </div>
                  </div>
                  <span className="booster-crimp" aria-hidden="true" />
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
              const serial = String(bet.id || '').replace(/[^a-z0-9]/gi, '').slice(-4).toUpperCase() || '0000'
              const packKind = won ? 'pack-redeemed' : lost ? 'pack-lost' : 'pack-pending'
              const ArtIcon = won ? Trophy : lost ? Skull : Ghost
              const bandWord = won ? 'Ganada' : lost ? 'Perdida' : 'Activa'
              return (
                <article className={`pack booster ${packKind}`} key={bet.id}>
                  <span className="booster-crimp" aria-hidden="true" />
                  <div className="booster-body">
                    <span className="booster-tier">{tierFor(bet.amount)}</span>
                    <div className="booster-art" aria-hidden="true">
                      <ArtIcon size={76} strokeWidth={1.3} />
                      <i className="booster-shine" />
                    </div>
                    <div className="booster-band"><span>{bandWord}</span><strong>Pack</strong></div>
                    <div className="booster-info">
                      <h3>{bet.market}</h3>
                      <p className="pack-option">{bet.option}</p>
                      <dl className="pack-grid">
                        <div><dt>Cuota</dt><dd>x{bet.odds.toFixed(2)}</dd></div>
                        <div><dt>Apostado</dt><dd>{bet.amount} 💔</dd></div>
                        <div>
                          <dt>{bet.status === 'RESOLVED' ? 'Payout' : 'Retorno'}</dt>
                          <dd>{bet.status === 'RESOLVED' ? `${lost ? 0 : bet.potential} 💔` : `${bet.potential} 💔`}</dd>
                        </div>
                      </dl>
                      {bet.status === 'RESOLVED' && (
                        <small className="pack-note">
                          {won
                            ? `Liquidada${bet.resolvedDate ? ` · ${bet.resolvedDate}` : ''} · payout ${bet.potential} 💔`
                            : `Liquidada${bet.resolvedDate ? ` · ${bet.resolvedDate}` : ''} · sin premio`}
                        </small>
                      )}
                      {unknown && <small className="pack-note">No se pudo determinar el estado del ticket. Actualiza la página o inténtalo más tarde.</small>}
                      {bet.status !== 'RESOLVED' && bet.marketState === 'CLOSED' && (
                        <small className="pack-note">Mercado cerrado, pendiente de liquidación por un administrador.</small>
                      )}
                      <footer className="pack-foot">
                        <span className="pack-serial">Nº {serial}</span>
                        {unknown
                          ? <span className="pack-stamp pack-stamp-lost">Pendiente</span>
                          : bet.status === 'RESOLVED'
                          ? <span className={`pack-stamp ${won ? 'pack-stamp-win' : 'pack-stamp-lost'}`}>{won ? 'Cobrado' : 'Sin premio'}</span>
                          : <span className="pack-stamp pack-stamp-live">En juego</span>}
                      </footer>
                    </div>
                  </div>
                  <span className="booster-crimp" aria-hidden="true" />
                </article>
              )
            })}
          </div>
        ) : <div className="empty-state">No tienes apuestas en esta sección.</div>}
      </section>
    </div>
  )
}
