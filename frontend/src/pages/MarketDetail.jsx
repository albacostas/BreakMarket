import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useParams } from 'react-router-dom'
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Clock3, CircleDollarSign, Send, Target, TrendingUp, X } from 'lucide-react'
import { evidenceService, marketService, orderService, ticketService } from '../services/api.js'
import { useBetSlip } from '../context/BetSlipContext.jsx'
import { useAuth } from '../context/AuthContext.jsx'

const chartTime = (timestamp) => new Intl.DateTimeFormat('es-ES', {
  day: '2-digit',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
}).format(new Date(timestamp))

export default function MarketDetail() {
  const { id } = useParams()
  const [market, setMarket] = useState(null)
  const [evidence, setEvidence] = useState([])
  const [evidenceLoading, setEvidenceLoading] = useState(true)
  const [evidenceError, setEvidenceError] = useState('')
  const [activity, setActivity] = useState([])
  const [message, setMessage] = useState('')
  const [evidenceOption, setEvidenceOption] = useState('')
  const [evidenceFiles, setEvidenceFiles] = useState([])
  const evidenceFilesInput = useRef(null)
  const [submittingEvidence, setSubmittingEvidence] = useState(false)
  const [evidenceSubmitStatus, setEvidenceSubmitStatus] = useState('')
  const [evidenceNotice, setEvidenceNotice] = useState('')
  const [error, setError] = useState('')
  const { openSlip } = useBetSlip()
  const { user, isAuthenticated, loading: authLoading } = useAuth()
  const [activityLoading, setActivityLoading] = useState(true)
  const [activityError, setActivityError] = useState('')
  const [orders, setOrders] = useState([])
  const [ordersLoading, setOrdersLoading] = useState(false)
  const [ordersError, setOrdersError] = useState('')
  const [orderNotice, setOrderNotice] = useState('')
  const [orderOption, setOrderOption] = useState('')
  const [orderType, setOrderType] = useState('BUY_HIGHER')
  const [orderQuantity, setOrderQuantity] = useState(1)
  const [orderTarget, setOrderTarget] = useState('')
  const [submittingOrder, setSubmittingOrder] = useState(false)
  const [cancellingOrder, setCancellingOrder] = useState('')

  const rateHistory = useMemo(() => {
    if (!market) return []
    const tickets = activity
      .map((ticket) => ({
        ...ticket,
        timestamp: Date.parse(ticket.createdDate),
      }))
      .filter((ticket) => Number.isFinite(ticket.timestamp)
        && Number.isFinite(ticket.amount)
        && ticket.amount > 0
        && market.options.some((option) => option.id === ticket.option))
      .sort((a, b) => a.timestamp - b.timestamp || a.id.localeCompare(b.id))

    const pools = Object.fromEntries(market.options.map((option) => [option.id, 0]))
    return tickets.map((ticket) => {
      pools[ticket.option] += ticket.amount
      const totalVolume = Object.values(pools).reduce((total, volume) => total + volume, 0)
      return {
        timestamp: ticket.timestamp,
        ...Object.fromEntries(market.options.map((option) => [
          option.id,
          pools[option.id] > 0 ? totalVolume / pools[option.id] : 0,
        ])),
      }
    })
  }, [activity, market])

  const chartDomain = useMemo(() => {
    if (!rateHistory.length) return undefined
    const timestamps = rateHistory.map((point) => point.timestamp)
    const min = Math.min(...timestamps)
    const max = Math.max(...timestamps)
    const padding = Math.max((max - min) * 0.05, 60_000)
    return [min - padding, max + padding]
  }, [rateHistory])

  const loadActivity = useCallback(() => {
    if (authLoading) return
    if (!isAuthenticated) {
      setActivity([])
      setActivityError('')
      setActivityLoading(false)
      return
    }
    setActivityLoading(true)
    setActivityError('')
    ticketService.listForBet(id)
      .then(setActivity)
      .catch(() => {
        setActivity([])
        setActivityError('No se pudo cargar el historial de tickets.')
      })
      .finally(() => setActivityLoading(false))
  }, [id, authLoading, isAuthenticated])

  const loadOrders = useCallback(() => {
    if (!user?.id) {
      setOrders([])
      setOrdersLoading(false)
      return
    }
    setOrdersLoading(true)
    setOrdersError('')
    orderService.listForBet(id, user.id)
      .then(setOrders)
      .catch(() => {
        setOrders([])
        setOrdersError('No se pudieron cargar tus pedidos.')
      })
      .finally(() => setOrdersLoading(false))
  }, [id, user?.id])

  useEffect(() => { loadOrders() }, [loadOrders])

  useEffect(() => {
    marketService.get(id).then(setMarket).catch(() => setError('No se pudo cargar este mercado desde la API.'))
    setEvidence([])
    setEvidenceError('')
    if (authLoading) {
      setEvidenceLoading(true)
    } else if (user?.role === 'ADMIN') {
      setEvidenceLoading(true)
      evidenceService.listForBet(id)
        .then(setEvidence)
        .catch(() => setEvidenceError('No se pudieron cargar las pruebas del mercado.'))
        .finally(() => setEvidenceLoading(false))
    } else {
      setEvidence([])
      setEvidenceLoading(false)
    }
    loadActivity()
  }, [id, loadActivity, authLoading, user?.role])
  useEffect(() => {
    const refresh = () => {
      marketService.get(id).then(setMarket).catch(() => setError('No se pudo cargar este mercado desde la API.'))
      loadActivity()
    }
    window.addEventListener('bm-bet-placed', refresh)
    return () => window.removeEventListener('bm-bet-placed', refresh)
  }, [id, loadActivity])

  useEffect(() => {
    if (!orderOption && market?.options?.length) setOrderOption(market.options[0].id)
  }, [market, orderOption])

  useEffect(() => {
    if (!evidenceOption && market?.options?.length) setEvidenceOption(market.options[0].id)
  }, [market, evidenceOption])

  if (error) return <div className="loading-page api-error" role="alert">{error}</div>
  if (!market) return <div className="loading-page">Cargando el salseo...</div>
  const submitComment = async (event) => {
    event.preventDefault()
    if (!message.trim() || !evidenceOption || !user?.id || submittingEvidence) return
    setSubmittingEvidence(true)
    setEvidenceError('')
    setEvidenceNotice('')
    setEvidenceSubmitStatus('Guardando prueba...')
    try {
      const submitted = await evidenceService.submit(id, message.trim(), evidenceOption, evidenceFiles, (completed, total) => {
        setEvidenceSubmitStatus(`Subiendo imágenes (${completed}/${total})...`)
      })
      if (user.role === 'ADMIN') setEvidence((current) => [submitted, ...current])
      setMessage('')
      setEvidenceFiles([])
      if (evidenceFilesInput.current) evidenceFilesInput.current.value = ''
      if (submitted.imageErrors.length) {
        setEvidenceError(`La prueba se guardó, pero no se pudieron subir estas imágenes: ${submitted.imageErrors.join(', ')}.`)
        setEvidenceNotice('La prueba se ha enviado y queda pendiente de revisión.')
      } else {
        setEvidenceNotice('Prueba enviada correctamente. Queda pendiente de revisión.')
      }
      window.dispatchEvent(new CustomEvent('bm-notification', { detail: { type: 'evidence', title: 'Prueba enviada', message: `Has enviado una prueba en ${market?.title || 'este mercado'}. Queda pendiente de revisión.` } }))
    } catch (submitError) {
      setEvidenceError(submitError.response?.data?.detail || submitError.message || 'No se pudo enviar la prueba. Inténtalo de nuevo.')
    } finally {
      setSubmittingEvidence(false)
      setEvidenceSubmitStatus('')
    }
  }

  const evidenceStateLabel = { PENDING: 'Pendiente de revisión', VALIDATED: 'Validada', NOT_ACCEPTED: 'No aceptada' }
  const orderStatusLabel = { PENDING: 'Pendiente', COMPLETED: 'Ejecutado', FAILED: 'Fallido' }

  const submitOrder = async (event) => {
    event.preventDefault()
    if (!user?.id || submittingOrder) return
    const quantity = Number(orderQuantity)
    const targetRate = Number(orderTarget)
    if (!Number.isInteger(quantity) || quantity < 1) {
      setOrdersError('La cantidad debe ser un número entero mayor que cero.')
      return
    }
    if (!Number.isFinite(targetRate) || targetRate <= 0) {
      setOrdersError('La cuota límite debe ser un número mayor que cero.')
      return
    }
    if (!orderOption) {
      setOrdersError('Selecciona una opción para el pedido.')
      return
    }
    setSubmittingOrder(true)
    setOrdersError('')
    setOrderNotice('')
    try {
      const createdOrder = await orderService.create(id, {
        userId: user.id,
        optionId: orderOption,
        quantity,
        order: orderType,
        targetRate,
      })
      const marketTitle = market?.title || 'este mercado'
      const selectedOption = market?.options?.find((option) => option.id === orderOption)
      const optionLabel = selectedOption?.label || 'la opción seleccionada'
      if (createdOrder.status === 'COMPLETED') {
        setOrderNotice('Pedido ejecutado inmediatamente.')
        window.dispatchEvent(new CustomEvent('bm-notification', {
          detail: {
            type: 'order',
            title: 'Pedido ejecutado',
            message: `Tu pedido de ${quantity} ${quantity === 1 ? 'posición' : 'posiciones'} para «${optionLabel}» en «${marketTitle}» se ejecutó inmediatamente.`,
          },
        }))
      } else {
        setOrderNotice('Pedido programado. Se ejecutará cuando la cuota cumpla la condición.')
        window.dispatchEvent(new CustomEvent('bm-notification', {
          detail: {
            type: 'order',
            title: 'Pedido programado',
            message: `Has programado un pedido de ${quantity} ${quantity === 1 ? 'posición' : 'posiciones'} para «${optionLabel}» en «${marketTitle}».`,
          },
        }))
      }
      setOrderTarget('')
      loadOrders()
    } catch {
      setOrdersError('No se pudo crear el pedido. Revisa tu saldo y la cuota límite.')
    } finally {
      setSubmittingOrder(false)
    }
  }

  const cancelOrder = async (orderId) => {
    setCancellingOrder(orderId)
    setOrdersError('')
    setOrderNotice('')
    try {
      await orderService.cancel(id, orderId)
      setOrders((current) => current.filter((order) => order.id !== orderId))
    } catch {
      setOrdersError('No se pudo cancelar el pedido. Puede que ya se haya ejecutado.')
    } finally {
      setCancellingOrder('')
    }
  }

  return (
    <div className="detail-page">
      <section className="detail-header glass">
        <div className="detail-avatars"><img src={market.personA.avatar} alt={market.personA.name} /><div aria-hidden="true">VS</div><img src={market.personB.avatar} alt={market.personB.name} /></div>
        <div className="detail-title"><span className="bet-type-tag">{market.typeLabel}</span><h1>{market.title}</h1><div className="detail-meta"><b className="open-status">{['ACTIVE', 'OPEN'].includes(market.status) ? 'Abierto' : 'Cerrado'}</b><span><Clock3 size={14} /> {market.closing}</span><span><CircleDollarSign size={14} /> {market.volume.toLocaleString('es-ES')} 💔</span></div></div>
      </section>

      <div className="detail-grid">
        <section className="chart-card glass" aria-labelledby="chart-title">
          <div className="section-heading"><div><TrendingUp size={18} /><h2 id="chart-title">Cotización en directo</h2></div><span className="chart-caption">Monitor de cuotas · tickets</span></div>
          {activityLoading ? <p className="couple-state">Cargando historial de cotización...</p> : activityError ? (
            <p className="form-error" role="alert">{activityError}</p>
          ) : rateHistory.length ? (
            <div className="chart-wrap">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={rateHistory} margin={{ top: 12, right: 14, bottom: 4, left: 8 }}>
                  <CartesianGrid stroke="#1b2c47" strokeDasharray="2 6" strokeOpacity={0.9} />
                  <XAxis
                    type="number"
                    dataKey="timestamp"
                    domain={chartDomain}
                    tickFormatter={chartTime}
                    tick={{ fill: '#8fa6b3', fontSize: 13, fontFamily: "'VT323', monospace" }}
                    axisLine={false}
                    tickLine={false}
                  />
                  <YAxis
                    domain={['auto', 'auto']}
                    tickFormatter={(value) => `x${Number(value).toFixed(2)}`}
                    tick={{ fill: '#8fa6b3', fontSize: 13, fontFamily: "'VT323', monospace" }}
                    axisLine={false}
                    tickLine={false}
                    width={54}
                  />
                  <Tooltip
                    labelFormatter={chartTime}
                    formatter={(value, name) => [`x${Number(value).toFixed(2)}`, name]}
                    contentStyle={{ background: '#07101b', border: '3px solid #ff9800', borderRadius: 4, color: '#f4f1ea', fontFamily: "'VT323', monospace", fontSize: 15, boxShadow: '4px 4px 0 #000' }}
                    labelStyle={{ color: '#ff9800', fontFamily: "'VT323', monospace", fontSize: 15 }}
                    itemStyle={{ color: '#f4f1ea' }}
                    cursor={{ stroke: '#009dff', strokeWidth: 1, strokeDasharray: '3 3' }}
                  />
                  <Legend wrapperStyle={{ color: '#8fa6b3', fontSize: 14, fontFamily: "'VT323', monospace" }} />
                  {market.options.map((option, index) => (
                    <Line
                      key={option.id}
                      type="monotone"
                      dataKey={option.id}
                      name={option.label}
                      stroke={['#009dff', '#ff4d4d', '#ff9800', '#22c55e', '#ffcc4d'][index % 5]}
                      strokeWidth={2.5}
                      dot={{ r: 3, strokeWidth: 0 }}
                      activeDot={{ r: 6, stroke: '#fff', strokeWidth: 2 }}
                      connectNulls
                      isAnimationActive={false}
                    />
                  ))}
                </LineChart>
              </ResponsiveContainer>
            </div>
          ) : <div className="empty-state chart-empty-state">Aún no hay tickets para mostrar la evolución de las cuotas.</div>}
        </section>

        <section className="options-card glass" aria-labelledby="options-title">
          <div className="section-heading"><h2 id="options-title">Naipes del caso</h2></div>
          {market.options.map((option) => (
            <button key={option.id} className="option-row" onClick={() => openSlip(market, option)}>
              {option.avatar && <img src={option.avatar} alt="" />}
              <div className="option-info"><div><strong>{option.label}</strong><b>{option.probability}%</b></div><div className="option-progress"><i style={{ width: `${option.probability}%` }} /></div></div>
              <span>x{option.odds.toFixed(2)}</span>
            </button>
          ))}
        </section>
      </div>

      <section className="social-card glass" aria-labelledby="orders-title">
        <div className="section-heading"><div><Target size={18} /><h2 id="orders-title">Pedidos programados</h2></div><span className="chart-caption">Pedidos automáticos · compra al alcanzar tu cuota límite</span></div>
        <p className="evidence-intro">Un pedido no compra todavía: se ejecuta solo cuando la cuota de la opción supere o baje de tu límite. Mientras siga pendiente puedes cancelarlo sin coste.</p>
        {user?.id ? (
          <form className="order-form" onSubmit={submitOrder}>
            <div>
              <label htmlFor="order-option">Opción</label>
              <select id="order-option" value={orderOption} onChange={(event) => setOrderOption(event.target.value)} disabled={submittingOrder}>
                {market.options.map((option) => (
                  <option key={option.id} value={option.id}>{option.label} · x{option.odds.toFixed(2)}</option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="order-type">Condición</label>
              <select id="order-type" value={orderType} onChange={(event) => setOrderType(event.target.value)} disabled={submittingOrder}>
                <option value="BUY_HIGHER">Comprar si la cuota supera el límite</option>
                <option value="BUY_LOWER">Comprar si la cuota baja del límite</option>
              </select>
            </div>
            <div>
              <label htmlFor="order-quantity">Posiciones</label>
              <input id="order-quantity" type="number" min="1" step="1" value={orderQuantity} onChange={(event) => setOrderQuantity(event.target.value)} disabled={submittingOrder} required />
            </div>
            <div>
              <label htmlFor="order-target">Cuota límite</label>
              <input id="order-target" type="number" min="0.01" step="0.01" value={orderTarget} onChange={(event) => setOrderTarget(event.target.value)} placeholder="2.00" disabled={submittingOrder} required />
            </div>
            <button type="submit" className="next-button" disabled={submittingOrder || market.status !== 'ACTIVE'}>
              <Target size={16} /> {submittingOrder ? 'Programando...' : 'Programar pedido'}
            </button>
            {market.status !== 'ACTIVE' && <p className="couple-state">El mercado está cerrado: no admite pedidos nuevos.</p>}
          </form>
        ) : <p className="couple-state">Inicia sesión para programar pedidos.</p>}
        {orderNotice && <p className="couple-state" role="status">{orderNotice}</p>}
        {ordersError && <p className="form-error" role="alert">{ordersError}</p>}
        {ordersLoading ? <p className="couple-state">Cargando pedidos...</p> : orders.length ? (
          <div className="order-list">{orders.map((order) => {
            const option = market.options.find((item) => item.id === order.optionId)
            const condition = order.type === 'BUY_HIGHER'
              ? `se ejecuta si la cuota supera ${order.targetRate.toFixed(2)}`
              : `se ejecuta si la cuota baja de ${order.targetRate.toFixed(2)}`
            return (
              <article key={order.id} className="order-item">
                <div className="order-item-main">
                  <strong>{option?.label || order.optionId}</strong>
                  <p>{order.quantity} posiciones · {condition}</p>
                  <time>{order.time}</time>
                </div>
                <span className={`order-status order-status-${order.status.toLowerCase()}`}>{orderStatusLabel[order.status] || order.status}</span>
                {order.status === 'PENDING' && (
                  <button type="button" className="order-cancel" onClick={() => cancelOrder(order.id)} disabled={cancellingOrder === order.id}>
                    <X size={14} /> {cancellingOrder === order.id ? 'Cancelando...' : 'Cancelar'}
                  </button>
                )}
                {order.error && <small className="order-error">{order.error}</small>}
              </article>
            )
          })}</div>
        ) : <div className="empty-state">No tienes pedidos programados en este mercado.</div>}
      </section>

      <section className="social-card glass" aria-labelledby="evidence-title">
        <div className="section-heading"><div><h2 id="evidence-title">Pruebas y revelaciones</h2></div></div>
        <p className="evidence-intro">Aporta información que ayude a verificar el resultado. Las pruebas quedan pendientes hasta que una persona revisora las evalúe.</p>
        <form className="evidence-form" onSubmit={submitComment}>
          <label htmlFor="evidence-comment">Añadir una prueba</label>
          <textarea id="evidence-comment" value={message} onChange={(event) => setMessage(event.target.value)} placeholder={user?.id ? 'Describe la prueba y su relación con este mercado...' : 'Inicia sesión para aportar una prueba.'} disabled={!user?.id || submittingEvidence} required maxLength={2000} />
          <label htmlFor="evidence-option">Resultado al que corresponde</label>
          <select id="evidence-option" value={evidenceOption} onChange={(event) => setEvidenceOption(event.target.value)} disabled={!user?.id || submittingEvidence} required>
            {market.options.map((option) => <option key={option.id} value={option.id}>{option.label}</option>)}
          </select>
          <label htmlFor="evidence-images">Imágenes (JPEG, PNG o WebP; máximo 5 MB cada una)</label>
          <input
            id="evidence-images"
            ref={evidenceFilesInput}
            type="file"
            accept="image/jpeg,image/png,image/webp"
            multiple
            disabled={!user?.id || submittingEvidence}
            onChange={(event) => {
              const files = Array.from(event.target.files || [])
              const invalidFile = files.find((file) => !['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 5 * 1024 * 1024)
              if (invalidFile) {
                setEvidenceError(`${invalidFile.name}: usa JPEG, PNG o WebP de hasta 5 MB.`)
                setEvidenceFiles([])
                event.target.value = ''
                return
              }
              setEvidenceError('')
              setEvidenceFiles(files)
            }}
          />
          {evidenceFiles.length > 0 && <p className="evidence-file-list">{evidenceFiles.map((file) => file.name).join(', ')}</p>}
          <button type="submit" className="next-button" disabled={!user?.id || !message.trim() || !evidenceOption || submittingEvidence}><Send size={16} /> {submittingEvidence ? evidenceSubmitStatus || 'Enviando...' : 'Enviar prueba'}</button>
        </form>
        {evidenceError && <p className="form-error" role="alert">{evidenceError}</p>}
        {evidenceNotice && <p className="couple-state" role="status">{evidenceNotice}</p>}
        {user?.role === 'ADMIN' && (evidenceLoading ? <p className="couple-state">Cargando pruebas...</p> : evidence.length ? (
          <div className="evidence-list">{evidence.map((item) => (
            <article key={item.id} className="evidence-item">
              <div className="evidence-item-heading"><strong>{item.author === user?.id ? 'Tu prueba' : 'Prueba enviada'}</strong><span className={`evidence-state evidence-state-${item.state.toLowerCase()}`}>{evidenceStateLabel[item.state] || item.state}</span></div>
              <p>{item.text}</p>
              {item.images?.length > 0 && <div className="evidence-images">{item.images.map((image) => <a href={image.url} key={image.id} target="_blank" rel="noreferrer"><img src={image.url} alt={image.filename} loading="lazy" /></a>)}</div>}
              <time>{item.time}</time>
            </article>
          ))}</div>
        ) : <div className="empty-state">Todavía no hay pruebas para este mercado.</div>)}
        {user?.id && user.role !== 'ADMIN' && <p className="evidence-intro">Las pruebas enviadas solo son visibles para el equipo revisor.</p>}
      </section>

      <section className="social-card glass" aria-labelledby="activity-title">
        <div className="section-heading"><div><h2 id="activity-title">El vaivén del salseo</h2></div></div>
        {activity.length ? <div className="activity-list">{activity.map((a) => {
          const optionLabel = market.options.find((option) => option.id === a.option)?.label || a.option
          return <article key={a.id}><div className="activity-avatar" aria-hidden="true">{a.user?.[0] || 'U'}</div><p><strong>{a.user}</strong> apostó <b>{a.amount} 💔</b> a <span>{optionLabel}</span> · x{a.rate.toFixed(2)}</p><small>{a.time}</small></article>
        })}</div> : <div className="empty-state">Aún no hay actividad de apuestas.</div>}
      </section>
    </div>
  )
}
