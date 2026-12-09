import { useEffect, useState } from 'react'
import { Flame, ChevronRight } from 'lucide-react'
import MarketCard from '../components/MarketCard.jsx'
import JokerRack from '../components/JokerRack.jsx'
import { marketService } from '../services/api.js'

const filters = [
  ['ALL', 'Todo el salseo'], ['YES_NO', 'Sí o no'], ['PERSON', 'Por persona'], ['DATE', 'Por fecha'],
]

export default function Feed() {
  const [markets, setMarkets] = useState([])
  const [filter, setFilter] = useState('ALL')
  const [statusFilter, setStatusFilter] = useState('ACTIVE')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [reload, setReload] = useState(0)

  useEffect(() => {
    setError('')
    setLoading(true)
    marketService.list({ type: filter, state: statusFilter })
      .then((data) => setMarkets(data))
      .catch((requestError) => {
        setMarkets([])
        const status = requestError.response?.status
        setError(status === 401 || status === 403
          ? 'La API rechazó el acceso a los mercados públicos. Comprueba los permisos del servidor.'
          : requestError.response?.data?.detail || 'No se pudo cargar el feed. Comprueba la conexión con la API.')
      })
      .finally(() => setLoading(false))
  }, [filter, reload, statusFilter])
  useEffect(() => {
    const refresh = () => marketService.list({ type: filter, state: statusFilter }).then(setMarkets).catch(() => setMarkets([]))
    window.addEventListener('bm-bet-placed', refresh)
    window.addEventListener('bm-market-resolved', refresh)
    return () => {
      window.removeEventListener('bm-bet-placed', refresh)
      window.removeEventListener('bm-market-resolved', refresh)
    }
  }, [filter, statusFilter])

  const trending = markets.filter((market) => market.trending)
  const highlights = statusFilter === 'ACTIVE' ? (trending.length ? trending : markets).slice(0, 3) : []

  return (
    <div className="feed-page">
      <section className="feed-masthead" aria-labelledby="feed-title">
        <div className="masthead-kicker">
          <span>Nº 069 · Arcade edition</span>
          <span>Sala del Salseo · Las Vegas del corazón</span>
          <span>CRÉDITOS ∞</span>
        </div>
        <h1 id="feed-title">El salseo <em>en juego</em></h1>
        <p>Corazones en la cuerda floja, terceros en discordia y rupturas que se huelen a kilómetros. Mete una ficha, elige tu jugada y deja que el drama reparta las cartas.</p>
        <div className="masthead-ticker" aria-hidden="true">
          <div className="masthead-ticker-track">
            <span>¡Bomba! · ¿Ruptura a la vista?</span>
            <span>Exclusiva · El tercero tiene nombre</span>
            <span>Última hora · Karma Coins calientes en la mesa</span>
            <span>Jackpot · El salseo paga x5 esta noche</span>
            <span>¡Bomba! · ¿Ruptura a la vista?</span>
            <span>Exclusiva · El tercero tiene nombre</span>
            <span>Última hora · Karma Coins calientes en la mesa</span>
            <span>Jackpot · El salseo paga x5 esta noche</span>
          </div>
        </div>
      </section>

      {!loading && !error && <JokerRack markets={markets} />}

      <section className="filters" aria-label="Filtros de mercado">
        <div className="status-filter">
          <button type="button" className={statusFilter === 'ACTIVE' ? 'active' : ''} onClick={() => setStatusFilter('ACTIVE')}>Activas</button>
          <button type="button" className={statusFilter === 'CLOSED' ? 'active' : ''} onClick={() => setStatusFilter('CLOSED')}>Cerradas</button>
        </div>
        {filters.map(([value, label]) => (
          <button key={value} type="button" className={filter === value ? 'active' : ''} onClick={() => setFilter(value)}>{label}</button>
        ))}
      </section>

      <section className="market-grid" aria-label="Listado de mercados">
        {loading ? (
          [1, 2, 3, 4, 5, 6].map((item) => (
            <div className="market-card skeleton-card" key={item} aria-hidden="true">
              <div className="skeleton skeleton-tag" />
              <div className="skeleton skeleton-avatar" />
              <div className="skeleton skeleton-title" />
              <div className="skeleton skeleton-line" />
              <div className="skeleton skeleton-bets" />
            </div>
          ))
        ) : error ? (
          <div className="api-error" role="alert"><strong>La pista no llegó</strong><span>{error}</span><button type="button" onClick={() => setReload((value) => value + 1)}>Reintentar</button></div>
        ) : markets.length === 0 ? (
          <div className="empty-state">No hay mercados que coincidan con tu búsqueda.</div>
        ) : markets.map((market) => <MarketCard key={market.id} market={market} />)}
      </section>
    </div>
  )
}
