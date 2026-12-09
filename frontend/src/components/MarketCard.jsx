import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, CalendarDays, Coins, Heart, Scale, Users } from 'lucide-react'
import { useBetSlip } from '../context/BetSlipContext.jsx'
import {
  editionFor,
  editionTone,
  formatPool,
  isClosingSoon,
  serialFor,
  topOption,
} from '../utils/balatro.js'

const PROB_COLORS = ['#ffd166', '#7dd3fc', '#86efac', '#fca5a5']
const colorFor = (index) => PROB_COLORS[index % PROB_COLORS.length]

const TYPE_ART = {
  YES_NO: { name: 'SÍ O NO', Icon: Scale, mark: '⚖' },
  PERSON: { name: 'POR PERSONA', Icon: Users, mark: '☍' },
  DATE: { name: 'POR FECHA', Icon: CalendarDays, mark: '⌛' },
}

export default function MarketCard({ market, featured = false }) {
  const editionClass = market.type === 'YES_NO' ? 'edition-yesno' : market.type === 'PERSON' ? 'edition-person' : 'edition-date'
  const { openSlip } = useBetSlip()
  const multiple = market.market_type === 'multiple'
  const options = market.options || []
  const yesOption = options.find((option) => /s[ií]/i.test(option.label)) || options[0]
  const noOption = options.find((option) => /^no/i.test(option.label)) || options[1]
  const yesProbability = Number(yesOption?.probability ?? market.probability ?? 0)
  const noProbability = Number(noOption?.probability ?? (100 - (market.probability || 0)))
  const pct = (value) => Math.round(Math.max(0, Math.min(100, Number(value) || 0)))
  const odds = (value) => Number(value || 0).toFixed(2)
  const top = topOption(market)
  const topProbability = pct(multiple ? top?.probability : yesProbability)
  const edition = editionFor(market)
  const tone = editionTone(edition)
  const soon = isClosingSoon(market.closing)
  const [flash, setFlash] = useState(null)
  const timer = useRef(null)
  const typeKey = market.type?.toLowerCase() || 'unknown'
  const art = TYPE_ART[market.type] || TYPE_ART.YES_NO
  const ArtIcon = art.Icon

  useEffect(() => () => clearTimeout(timer.current), [])

  const tilt = (event) => {
    if (event.pointerType && event.pointerType !== 'mouse') return
    const card = event.currentTarget
    const rect = card.getBoundingClientRect()
    const x = (event.clientX - rect.left) / rect.width - 0.5
    const y = (event.clientY - rect.top) / rect.height - 0.5
    card.style.setProperty('--ry', `${(x * 7).toFixed(2)}deg`)
    card.style.setProperty('--rx', `${(-y * 7).toFixed(2)}deg`)
  }

  const resetTilt = (event) => {
    event.currentTarget.style.setProperty('--ry', '0deg')
    event.currentTarget.style.setProperty('--rx', '0deg')
  }

  const pick = (event, option, label) => {
    event.stopPropagation()
    openSlip(market, option)
    setFlash({ label, key: Date.now() })
    clearTimeout(timer.current)
    timer.current = setTimeout(() => setFlash(null), 1000)
  }

  const shownOptions = multiple ? options.slice(0, 3) : []

  return (
    <article
      className={`market-card joker-trading-card jtype-${typeKey} ${featured ? 'featured-card' : ''} is-${tone} ${editionClass}`}
      onPointerMove={tilt}
      onPointerLeave={resetTilt}
      data-edition={edition}
    >
      <span className="card-edition jc-edition" aria-hidden="true">{edition}</span>
      <span
        className={`card-seal ${soon ? 'is-soon' : 'is-joker'}`}
        title={soon ? `Cierra pronto: ${market.closing}` : `Probabilidad ${topProbability}%`}
        aria-hidden="true"
      >
        <strong>{topProbability}%</strong>
        <small>{soon ? 'HOT' : multiple ? 'TOP' : 'SÍ'}</small>
      </span>

      <span className="jc-frame" aria-hidden="true" />

      <div className="jc-body">
        <header className="jc-head">
          <span className="jc-type">
            <ArtIcon size={12} strokeWidth={2.6} aria-hidden="true" />
            {art.name}
          </span>
          <span className="jc-serial" aria-hidden="true">Nº {serialFor(market.id)}</span>
        </header>

        <div className="jc-art">
          <span className="jc-art-mark" aria-hidden="true"><ArtIcon size={104} strokeWidth={1.3} /></span>
          <span className="jc-art-grid" aria-hidden="true" />
          <div className="jc-duo">
            <figure className="jc-portrait">
              <img src={market.personA?.avatar} alt={market.personA?.name} loading="lazy" />
              <figcaption>{market.personA?.name}</figcaption>
            </figure>
            <span className="jc-heart" aria-hidden="true"><Heart size={15} fill="currentColor" /></span>
            <figure className="jc-portrait">
              <img src={market.personB?.avatar} alt={market.personB?.name} loading="lazy" />
              <figcaption>{market.personB?.name}</figcaption>
            </figure>
          </div>
          {featured && <span className="jc-flag" aria-hidden="true">PORTADA</span>}
        </div>

        <Link to={`/market/${market.id}`} className="market-question jc-name">
          <h3>{market.title}</h3>
        </Link>
        <p className="jc-byline">
          <span>{art.mark}</span>
          {multiple ? `${options.length} cartas en la mano` : 'Duelo a dos caras'}
          <i aria-hidden="true" />
          {market.closing}
        </p>

        <div
          className={`jc-meters ${multiple ? 'is-multi' : 'is-binary'}`}
          role="group"
          aria-label={multiple
            ? `Probabilidades: ${options.map((option) => `${option.label} ${pct(option.probability)}%`).join(', ')}`
            : `Probabilidades: ${pct(yesProbability)}% ${yesOption?.label || 'SÍ'}, ${pct(noProbability)}% ${noOption?.label || 'NO'}`}
        >
          {multiple ? shownOptions.map((option, index) => {
            const value = pct(option.probability)
            return (
              <div
                key={option.id || index}
                className="jc-meter"
                style={{ '--meter': colorFor(index) }}
                title={`${option.label}: ${value}% · paga ×${odds(option.odds)}`}
              >
                <span className="jc-meter-label">{option.label}</span>
                <b className="jc-meter-num">{value}%</b>
                <span className="jc-meter-odds">×{odds(option.odds)}</span>
                <span className="jc-meter-bar" aria-hidden="true"><i style={{ width: `${value}%` }} /></span>
              </div>
            )
          }) : (
            <>
              <div className="jc-meter is-yes" style={{ '--meter': '#ff6b6b' }} title={`${yesOption?.label || 'SÍ'}: ${pct(yesProbability)}% · paga ×${odds(yesOption?.odds ?? market.yesOdds)}`}>
                <span className="jc-meter-label">{yesOption?.label || 'SÍ'}</span>
                <b className="jc-meter-num">{pct(yesProbability)}%</b>
                <span className="jc-meter-odds">×{odds(yesOption?.odds ?? market.yesOdds)}</span>
                <span className="jc-meter-bar" aria-hidden="true"><i style={{ width: `${pct(yesProbability)}%` }} /></span>
              </div>
              <div className="jc-meter is-no" style={{ '--meter': '#7dd3fc' }} title={`${noOption?.label || 'NO'}: ${pct(noProbability)}% · paga ×${odds(noOption?.odds ?? market.noOdds)}`}>
                <span className="jc-meter-label">{noOption?.label || 'NO'}</span>
                <b className="jc-meter-num">{pct(noProbability)}%</b>
                <span className="jc-meter-odds">×{odds(noOption?.odds ?? market.noOdds)}</span>
                <span className="jc-meter-bar" aria-hidden="true"><i style={{ width: `${pct(noProbability)}%` }} /></span>
              </div>
            </>
          )}
          {multiple && options.length > 3 && (
            <span className="jc-meter-more">+{options.length - 3}</span>
          )}
        </div>

        <div className="jc-bounty">
          <span className="jc-bounty-label">BOUNTY</span>
          <b><Coins size={12} aria-hidden="true" /> {formatPool(market.volume)}</b>
          <span className="jc-bounty-note">{soon ? '¡CIERRA YA!' : 'POOL'}</span>
        </div>

        {multiple ? (
          <button type="button" className="jc-play" onClick={(event) => pick(event, options[0], `${options.length} opciones`)}>
            Repartir {options.length} cartas <ArrowUpRight size={15} aria-hidden="true" />
          </button>
        ) : (
          <div className="quick-bets jc-bets">
            <button type="button" className="bet-yes" onClick={(event) => pick(event, yesOption || options[0], yesOption?.label || 'SÍ')}>
              <span>{yesOption?.label || 'SÍ'}</span>
              <b>×{odds(yesOption?.odds ?? market.yesOdds)}</b>
            </button>
            <button type="button" className="bet-no" onClick={(event) => pick(event, noOption || options[1], noOption?.label || 'NO')}>
              <span>{noOption?.label || 'NO'}</span>
              <b>×{odds(noOption?.odds ?? market.noOdds)}</b>
            </button>
          </div>
        )}
      </div>

      {flash && (
        <span className="pick-float" role="status" key={flash.key}>+ {flash.label}</span>
      )}
    </article>
  )
}
