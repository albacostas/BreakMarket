import { X, Minus, Plus, Sparkles, CheckCircle2 } from 'lucide-react'
import { useBetSlip } from '../context/BetSlipContext.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { betService } from '../services/api.js'
import { useState, useEffect } from 'react'

export default function BetSlip() {
  const { selection, amount, setAmount, closeSlip, openSlip } = useBetSlip()
  const { user, refreshUser } = useAuth()
  const [submitting, setSubmitting] = useState(false)
  const [confirmed, setConfirmed] = useState(false)
  const [error, setError] = useState('')
  const [selectedOptionId, setSelectedOptionId] = useState(selection?.option?.id)

  useEffect(() => {
    setSelectedOptionId(selection?.option?.id)
  }, [selection?.option?.id, selection?.market?.id])

  const selectedOption = selection?.market?.options?.find((o) => o.id === selectedOptionId) || selection?.option
  if (!selection) return null
  const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
  const hasValidUser = Boolean(user?.id && uuidPattern.test(user.id))

  const quota = selectedOption?.odds || (selectedOption?.label?.toLowerCase().startsWith('sí') ? selection.market.yesOdds : selection.market.noOdds)
  const balance = user?.balance || 0
  const safeAmount = Math.max(0, Math.floor(Number(amount) || 0))
  // El backend cobra exactamente las fichas apostadas (quantity); la cuota solo estima el premio.
  const cost = safeAmount
  const returnAmount = (safeAmount * quota).toFixed(2)
  const maxAmount = Math.floor(balance)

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

  return (
    <>
      <button className="drawer-backdrop" onClick={closeSlip} aria-label="Cerrar boleto" />
      <aside className="bet-slip" aria-label="Boleto de apuesta">
        {confirmed ? (
          <div className="confirmed"><Sparkles size={38} /><h3>¡Apuesta sellada!</h3><p>Tu jugada ya está en la mesa VIP.</p></div>
        ) : (
          <>
            <div className="slip-header"><div><span>Boleto VIP</span><h3>{selection.market.title}</h3></div><button onClick={closeSlip} aria-label="Cerrar"><X size={20} /></button></div>
            <div className="slip-options">
              <div className="slip-options-label"><small>Selecciona opción</small></div>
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
            <div className="return-box"><span>Coste {cost} 💔 · Premio potencial</span><strong>{returnAmount} <b>💔</b></strong></div>
            {error && <div className="form-error" role="alert">{error}</div>}
            <button className="confirm-bet" disabled={submitting || !hasValidUser || safeAmount < 1 || cost > balance} onClick={confirm}>
              {submitting ? 'Sellando...' : hasValidUser ? 'Confirmar jugada' : 'Inicia sesión con un usuario real'}
            </button>
          </>
        )}
      </aside>
    </>
  )
}
