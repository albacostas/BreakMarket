import { Link } from 'react-router-dom'
import { ArrowUpRight, Heart } from 'lucide-react'
import { useBetSlip } from '../context/BetSlipContext.jsx'

export default function MarketCard({ market, featured = false }) {
  const { openSlip } = useBetSlip()
  const multiple = market.market_type === 'multiple'
  return (
    <article className={`market-card ${featured ? 'featured-card' : ''}`}>
      <div className="card-top">
        <span className="bet-type-tag">{market.typeLabel}</span>
        <span className="volume"><ArrowUpRight size={13} /> {market.volume.toLocaleString('es-ES')} 💔</span>
      </div>
      <div className="couple-avatars">
        <img src={market.personA.avatar} alt={market.personA.name} />
        <div className="heart-seal" aria-hidden="true"><Heart size={16} fill="currentColor" /></div>
        <img src={market.personB.avatar} alt={market.personB.name} />
      </div>
      <Link to={`/market/${market.id}`} className="market-question">
        <h3>{market.title}</h3>
      </Link>
      {(() => {
        const isBinary = market.market_type !== 'multiple'
        const yesOpt = isBinary ? (market.options?.find(o => /s[ií]/i.test(o.label)) || market.options?.[0]) : null
        const noOpt = isBinary ? (market.options?.find(o => /no/i.test(o.label)) || market.options?.[1]) : null
        const yesProb = yesOpt?.probability ?? market.probability ?? 0
        const noProb = noOpt?.probability ?? (100 - (market.probability || 0))
        return (
          <>
            <div className="probability-row">
              <strong>{multiple ? market.options?.map((o) => `${o.label} ${o.probability}%`).join(' · ') : `${yesProb}% SÍ · ${noProb}% NO`}</strong>
              <span>{market.closing}</span>
            </div>
            {multiple ? (
              <>
                <div className="probability-bar multiple" aria-hidden="true">
                  {market.options?.map((option, index) => (
                    <div key={option.id || index} style={{ width: `${option.probability}%` }} title={`${option.label}: ${option.probability}%`} />
                  ))}
                </div>
                <button className="multiple-button" onClick={() => openSlip(market, market.options[0])}>Ver {market.options.length} opciones <ArrowUpRight size={16} /></button>
              </>
            ) : (
              <>
                <div className="probability-bar" aria-hidden="true">
                  <div style={{ width: `${Math.max(0, Math.min(100, yesProb))}%` }} />
                  <div style={{ width: `${Math.max(0, Math.min(100, noProb))}%` }} />
                </div>
                <div className="quick-bets">
                  <button className="bet-yes" onClick={() => openSlip(market, yesOpt || market.options?.[0])}><span>{yesOpt?.label || 'SÍ'}</span><b>x{(yesOpt?.odds ?? market.yesOdds ?? 0).toFixed(2)}</b></button>
                  <button className="bet-no" onClick={() => openSlip(market, noOpt || market.options?.[1])}><span>{noOpt?.label || 'NO'}</span><b>x{(noOpt?.odds ?? market.noOdds ?? 0).toFixed(2)}</b></button>
                </div>
              </>
            )}
          </>
        )
      })()}
    </article>
  )
}
