import { X, Minus, Plus, Sparkles, CheckCircle2, Ticket, CalendarClock } from 'lucide-react'
import { useBetSlip } from '../context/BetSlipContext.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { betService, orderService } from '../services/api.js'
import { useState, useEffect } from 'react'

export default function BetSlip() {
  const { selection, amount, setAmount, closeSlip } = useBetSlip()
  const { user, refreshUser } = useAuth()
  const [submitting, setSubmitting] = useState(false)
  const [confirmed, setConfirmed] = useState(false)
  const [error, setError] = useState('')
  const [mode, setMode] = useState('ticket')
  const [orderType, setOrderType] = useState('BUY_HIGHER')
  const [orderQuantity, setOrderQuantity] = useState(1)
  const [orderTarget, setOrderTarget] = useState('')
  const [selectedOptionId, setSelectedOptionId] = useState(selection?.option?.id)

  useEffect(() => {
    setSelectedOptionId(selection?.option?.id)
  }, [selection?.option?.id, selection?.market?.id])

  useEffect(() => {
    setMode('ticket')
    setError('')
    setOrderTarget('')
    setOrderQuantity(1)
    setOrderType('BUY_HIGHER')
  }, [selection?.market?.id, selection?.option?.id])

  const selectedOption = selection?.market?.options?.find((o) => o.id === selectedOptionId) || selection?.option
  if (!selection) return null
  const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
  const hasValidUser = Boolean(user?.id && uuidPattern.test(user.id))

  const quota = selectedOption?.odds || (selectedOption?.label?.toLowerCase().startsWith('sí') ? selection.market.yesOdds : selection.market.noOdds) || 0
  const balance = user?.balance || 0
  const safeAmount = Math.max(0, Math.floor(Number(amount) || 0))
  // El backend cobra exactamente las fichas apostadas (quantity); la cuota solo estima el premio.
  const cost = safeAmount
  const returnAmount = (safeAmount * quota).toFixed(2)
  const maxAmount = Math.floor(balance)

  const safeQuantity = Math.max(1, Math.floor(Number(orderQuantity) || 0))
  const targetRate = Number(orderTarget) > 0 ? Number(orderTarget) : quota
  const orderPayout = (safeQuantity * targetRate).toFixed(2)
  const isOrder = mode === 'order'

  const confirm = async () => {
    if (!hasValidUser || safeAmount < 1 || cost > balance) {
      setError('Cierra sesión y entra de nuevo. Tu usuario actual no tiene un UUID válido.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await betService.place({ market_id: selection.market.id, option_id: selectedOption.id, user_id: user.id, amount: safeAmount })
      await refreshUser()
      window.dispatchEvent(new CustomEvent('bm-bet-placed'))
      window.dispatchEvent(new CustomEvent('bm-notification', { detail: { type: 'bet', title: 'Apuesta registrada', message: `Has apostado ${safeAmount} fichas a "${selectedOption?.label}" en ${selection.market.title}.` } }))
      setConfirmed(true)
      setTimeout(() => { setConfirmed(false); closeSlip() }, 900)
    } catch (err) {
      setError(err.response?.data?.message || 'La apuesta no pudo guardarse. Comprueba tu saldo y vuelve a intentarlo.')
    } finally {
      setSubmitting(false)
    }
  }

  const confirmOrder = async () => {
    if (!hasValidUser) {
      setError('Cierra sesión y entra de nuevo. Tu usuario actual no tiene un UUID válido.')
      return
    }
    if (!Number.isFinite(targetRate) || targetRate <= 0) {
      setError('Indica una cuota límite mayor que cero.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await orderService.create(selection.market.id, {
        userId: user.id,
        optionId: selectedOption.id,
        quantity: safeQuantity,
        order: orderType,
        targetRate,
      })
      window.dispatchEvent(new CustomEvent('bm-notification', { detail: { type: 'order', title: 'Pedido programado', message: `Has programado un pedido de ${safeQuantity} posiciones a "${selectedOption?.label}" en ${selection.market.title}.` } }))
      setConfirmed(true)
      setTimeout(() => { setConfirmed(false); closeSlip() }, 1100)
    } catch {
      setError('No se pudo programar el pedido. Revisa tu saldo y la cuota límite.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <button className="drawer-backdrop" onClick={closeSlip} aria-label="Cerrar boleto" />
      <aside className="bet-slip" aria-label="Panel de compra">
        {confirmed ? (
          <div className="confirmed">
            <Sparkles size={38} />
            <h3>{isOrder ? '¡Pedido programado!' : '¡Ticket sellado!'}</h3>
            <p>{isOrder ? 'El cupón esperará a que la cuota cumpla tu límite.' : 'Tu jugada ya está en la mesa del salseo.'}</p>
          </div>
        ) : (
          <>
            <div className="slip-header"><div><span>Exclusiva seleccionada</span><h3>{selection.market.title}</h3></div><button onClick={closeSlip} aria-label="Cerrar"><X size={20} /></button></div>

            <div className="slip-mode" role="tablist" aria-label="Tipo de jugada">
              <button
                type="button"
                role="tab"
                aria-selected={!isOrder}
                className={!isOrder ? 'active' : ''}
                onClick={() => { setMode('ticket'); setError('') }}
              >
                <Ticket size={14} /> Ticket
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={isOrder}
                className={isOrder ? 'active mode-order' : ''}
                onClick={() => { setMode('order'); setError('') }}
              >
                <CalendarClock size={14} /> Programado
              </button>
            </div>

            <div className="slip-options">
              <div className="slip-options-label"><small>Elige tu apuesta</small></div>
              <div className="slip-options-list">
                {selection.market.options?.map((opt) => {
                  const isActive = opt.id === selectedOptionId
                  const optOdds = opt.odds || (opt.label?.toLowerCase().startsWith('sí') ? selection.market.yesOdds : selection.market.noOdds)
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      className={`slip-option ${isActive ? 'active' : ''}`}
                      onClick={() => setSelectedOptionId(opt.id)}
                    >
                      <span className="slip-option-label">{opt.label}</span>
                      <span className="slip-option-odds">x{(optOdds || 0).toFixed(2)}</span>
                      {isActive && <CheckCircle2 size={14} className="slip-option-check" />}
                    </button>
                  )
                })}
              </div>
            </div>

            {isOrder ? (
              <>
                <div className="order-fields">
                  <div>
                    <label htmlFor="slip-order-quantity">Posiciones</label>
                    <input
                      id="slip-order-quantity"
                      type="number"
                      min="1"
                      step="1"
                      value={orderQuantity}
                      onChange={(event) => setOrderQuantity(event.target.value)}
                      disabled={submitting}
                    />
                  </div>
                  <div>
                    <label htmlFor="slip-order-type">Condición</label>
                    <select id="slip-order-type" value={orderType} onChange={(event) => setOrderType(event.target.value)} disabled={submitting}>
                      <option value="BUY_HIGHER">Comprar si la cuota supera</option>
                      <option value="BUY_LOWER">Comprar si la cuota baja de</option>
                    </select>
                  </div>
                  <div>
                    <label htmlFor="slip-order-target">Cuota límite</label>
                    <input
                      id="slip-order-target"
                      type="number"
                      min="0.01"
                      step="0.01"
                      value={orderTarget}
                      onChange={(event) => setOrderTarget(event.target.value)}
                      placeholder={quota.toFixed(2)}
                      disabled={submitting}
                    />
                  </div>
                </div>
                <div className="calc-machine" aria-hidden="true">
                  <span className="calc-label">Calculadora de pedido</span>
                  <div className="calc-row">
                    <div className="calc-cell is-stake"><small>Posiciones</small><strong>{safeQuantity}</strong></div>
                    <span className="calc-op">×</span>
                    <div className="calc-cell is-odds"><small>Cuota</small><strong>x{targetRate.toFixed(2)}</strong></div>
                    <span className="calc-op">=</span>
                    <div className="calc-cell is-gain"><small>Retorno</small><strong>{orderPayout}</strong></div>
                  </div>
                </div>
                <div className="return-box"><span>{orderType === 'BUY_HIGHER' ? 'Se ejecuta si la cuota supera' : 'Se ejecuta si la cuota baja de'} x{targetRate.toFixed(2)}</span><strong>{orderPayout} <b>💔</b></strong></div>
                {error && <div className="form-error" role="alert">{error}</div>}
                <button
                  className="confirm-bet slip-order-submit"
                  disabled={submitting || !hasValidUser || safeQuantity < 1 || !(targetRate > 0)}
                  onClick={confirmOrder}
                >
                  {submitting ? 'Programando...' : hasValidUser ? 'Programar pedido' : 'Inicia sesión con un usuario real'}
                </button>
              </>
            ) : (
              <>
                <label className="amount-label" htmlFor="bet-amount">Fichas a apostar</label>
                <div className="amount-control">
                  <button type="button" aria-label="Reducir cantidad" onClick={() => setAmount(Math.max(0, safeAmount - 10))}><Minus size={17} /></button>
                  <input id="bet-amount" type="number" value={amount} min="0" max={maxAmount} onChange={(e) => setAmount(e.target.value)} />
                  <button type="button" aria-label="Aumentar cantidad" onClick={() => setAmount(safeAmount + 10)}><Plus size={17} /></button>
                </div>
                <div className="quick-amounts">
                  {[10, 50, 100].map((v) => <button key={v} type="button" onClick={() => setAmount(safeAmount + v)}>+{v}</button>)}
                  <button type="button" onClick={() => setAmount(maxAmount)}>MAX</button>
                </div>
                <div className="calc-machine" aria-hidden="true">
                  <span className="calc-label">Calculadora de ganancia</span>
                  <div className="calc-row">
                    <div className="calc-cell is-stake"><small>Fichas</small><strong>{safeAmount}</strong></div>
                    <span className="calc-op">×</span>
                    <div className="calc-cell is-odds"><small>Cuota</small><strong>x{quota.toFixed(2)}</strong></div>
                    <span className="calc-op">=</span>
                    <div className="calc-cell is-gain"><small>Ganancia</small><strong>{returnAmount}</strong></div>
                  </div>
                </div>
                <div className="return-box"><span>Coste {cost} 💔 · Premio potencial</span><strong>{returnAmount} <b>💔</b></strong></div>
                {error && <div className="form-error" role="alert">{error}</div>}
                <button className="confirm-bet" disabled={submitting || !hasValidUser || safeAmount < 1 || cost > balance} onClick={confirm}>
                  {submitting ? 'Sellando...' : hasValidUser ? 'Confirmar ticket' : 'Inicia sesión con un usuario real'}
                </button>
              </>
            )}
          </>
        )}
      </aside>
    </>
  )
}
