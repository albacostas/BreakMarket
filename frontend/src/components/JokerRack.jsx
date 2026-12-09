import { Link } from 'react-router-dom'
import { editionFor, editionTone, formatPool, isClosingSoon, topOption } from '../utils/balatro.js'

export default function JokerRack({ markets = [] }) {
  const picks = [...markets]
    .sort((a, b) => (Number(Boolean(b.trending)) - Number(Boolean(a.trending))) || (Number(b.volume || 0) - Number(a.volume || 0)))
    .slice(0, 5)

  if (!picks.length) return null

  return (
    <section className="joker-rack" aria-labelledby="jokers-title">
      <div className="joker-rack-head">
        <h2 id="jokers-title">Comodines</h2>
        <span className="joker-rack-note">Mercados calientes · pásale el ratón</span>
      </div>
      <div className="joker-rack-row">
        {picks.map((market, index) => {
          const tone = editionTone(editionFor(market))
          const option = topOption(market)
          const odds = Number(option?.odds || market.yesOdds || 0)
          const probability = Number(option?.probability ?? market.probability ?? 0)
          const soon = isClosingSoon(market.closing)
          return (
            <Link
              key={market.id}
              to={`/market/${market.id}`}
              className={`joker-card tone-${tone} joker-type-${market.type?.toLowerCase() || 'unknown'}`}
              style={{ '--i': index }}
              aria-label={`${market.title}. ${market.typeLabel}. Cuota ${odds.toFixed(2)}, probabilidad ${probability}%. Cierra ${market.closing}.`}
              title={`${market.title} · x${odds.toFixed(2)} · cierra ${market.closing}`}
            >
              <span className={`joker-edition edition-${tone}`}>{editionFor(market)}</span>
              <span className="joker-art" aria-hidden="true">
                <img src={market.personA?.avatar} alt="" loading="lazy" />
                <img src={market.personB?.avatar} alt="" loading="lazy" />
              </span>
              <span className="joker-name">{market.title}</span>
              <span className="joker-stats" aria-hidden="true">
                <span className="joker-chip">{formatPool(market.volume)}</span>
                <span className="joker-mult">×{odds.toFixed(2)}</span>
              </span>
              {soon && <span className="joker-soon" aria-hidden="true">HOT</span>}
              <span className="joker-tip" role="tooltip" aria-hidden="true">
                <strong>{market.title}</strong>
                <span>{market.typeLabel} · {market.personA?.name} &amp; {market.personB?.name}</span>
                <span className="joker-tip-stats">
                  <b className="tip-chip">POOL {formatPool(market.volume)}</b>
                  <b className="tip-mult">CUOTA ×{odds.toFixed(2)}</b>
                </span>
                <span className="joker-tip-foot">Cierra {market.closing}{soon ? ' · ¡se acaba!' : ''}</span>
              </span>
            </Link>
          )
        })}
        {Array.from({ length: Math.max(0, 5 - picks.length) }, (_, index) => (
          <span className="joker-slot" aria-hidden="true" key={`slot-${index}`}>+</span>
        ))}
      </div>
    </section>
  )
}
