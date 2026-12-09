import { Link } from 'react-router-dom'
import { ArrowUpRight, Heart } from 'lucide-react'
import { useBetSlip } from '../context/BetSlipContext.jsx'

export default function MarketCard({ market, featured = false }) {
  const { openSlip } = useBetSlip()
  const multiple = market.market_type === 'multiple'

  const tilt = (event) => {
    if (event.pointerType && event.pointerType !== 'mouse') return
    const card = event.currentTarget
    const rect = card.getBoundingClientRect()
    const x = (event.clientX - rect.left) / rect.width - 0.5
    const y = (event.clientY - rect.top) / rect.height - 0.5
    card.style.setProperty('--ry', `${(x * 6).toFixed(2)}deg`)
    card.style.setProperty('--rx', `${(-y * 6).toFixed(2)}deg`)
  }

  const resetTilt = (event) => {
    event.currentTarget.style.setProperty('--ry', '0deg')
    event.currentTarget.style.setProperty('--rx', '0deg')
  }

  return (
    <article
      className={`market-card ${featured ? 'featured-card' : ''}`}
      onPointerMove={tilt}
      onPointerLeave={resetTilt}
    >
      <div className="card-top">
        <span className="bet-type-tag">{market.typeLabel}</span>
        <span className="volume"><ArrowUpRight size={13} /> {market.volume.toLocaleString('es-ES')} 💔</span>
      </div>
      <div className="couple-avatars">
        <img src={market.personA.avatar} alt={market.personA.name} />
        <div className="heart-seal" aria-hidden="true"><Heart size={16} fill="currentColor" /></div>
        <img src={market.personB.avatar} alt={market.personB.name} />
      </div>
      <p className="card-kicker"><span>{featured ? 'Portada' : multiple ? 'Multi-exclusiva' : 'Exclusiva'} · {market.personA.name} &amp; {market.personB.name}</span></p>
      <Link to={`/market/${market.id}`} className="market-question">
        <h3>{market.title}</h3>
      </Link>
      {(() => {
        const isBinary = market.market_type !== 'multiple'
        const options = market.options || []
        const yesOpt = isBinary ? (options.find(o => /s[ií]/i.test(o.label)) || options[0]) : null
        const noOpt = isBinary ? (options.find(o => /no/i.test(o.label)) || options[1]) : null
        const yesProb = yesOpt?.probability ?? market.probability ?? 0
        const noProb = noOpt?.probability ?? (100 - (market.probability || 0))
        const yesOdds = yesOpt?.odds ?? market.yesOdds ?? 0
        const topProb = multiple ? Math.max(0, ...options.map((o) => Number(o.probability) || 0)) : yesProb
        return (
          <>
            <div className="prob-stats">
              <div className="stat-box stat-chip">
                <small>{multiple ? 'Opciones' : 'Prob. SÍ'}</small>
                <strong>{multiple ? String(options.length) : `${yesProb}%`}</strong>
              </div>
              <div className="stat-box stat-mult">
                <small>{multiple ? 'Top' : 'Paga'}</small>
                <strong>{multiple ? `${topProb}%` : `×${Number(yesOdds).toFixed(2)}`}</strong>
              </div>
            </div>
            {multiple ? (
              <>
                <div className="probability-bar multiple" aria-hidden="true">
                  {options.map((option, index) => (
                    <div key={option.id || index} style={{ width: `${option.probability}%` }} title={`${option.label}: ${option.probability}%`} />
                  ))}
                </div>
                <p className="closing-note">Cierra {market.closing}</p>
                <button className="multiple-button" onClick={() => openSlip(market, options[0])}>Ver {options.length} opciones <ArrowUpRight size={16} /></button>
              </>
            ) : (
              <>
                <div className="probability-bar" aria-hidden="true">
                  <div style={{ width: `${Math.max(0, Math.min(100, yesProb))}%` }} />
                  <div style={{ width: `${Math.max(0, Math.min(100, noProb))}%` }} />
                </div>
                <p className="closing-note">Cierra {market.closing} · {noProb}% NO</p>
                <div className="quick-bets">
                  <button className="bet-yes" onClick={() => openSlip(market, yesOpt || options[0])}><span>{yesOpt?.label || 'SÍ'}</span><b>x{(yesOpt?.odds ?? market.yesOdds ?? 0).toFixed(2)}</b></button>
                  <button className="bet-no" onClick={() => openSlip(market, noOpt || options[1])}><span>{noOpt?.label || 'NO'}</span><b>x{(noOpt?.odds ?? market.noOdds ?? 0).toFixed(2)}</b></button>
                </div>
              </>
            )}
          </>
        )
      })()}
    </article>
  )
}
