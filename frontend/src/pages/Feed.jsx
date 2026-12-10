import { useEffect, useState } from 'react'
import { Flame, ChevronRight, Search, X } from 'lucide-react'
import MarketCard from '../components/MarketCard.jsx'
import JokerRack from '../components/JokerRack.jsx'
import { marketService, personService, coupleService } from '../services/api.js'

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
  const [whoQuery, setWhoQuery] = useState('')
  const [whoResults, setWhoResults] = useState({ people: [], couples: [] })
  const [whoSearching, setWhoSearching] = useState(false)
  const [whoOpen, setWhoOpen] = useState(false)
  const [protagonist, setProtagonist] = useState(null)

  const listParams = () => ({
    type: filter,
    state: statusFilter,
    personId: protagonist?.kind === 'person' ? protagonist.uuid : undefined,
    coupleId: protagonist?.kind === 'couple' ? protagonist.uuid : undefined,
  })

  useEffect(() => {
    setError('')
    setLoading(true)
    marketService.list(listParams())
      .then((data) => setMarkets(data))
      .catch((requestError) => {
        setMarkets([])
        const status = requestError.response?.status
        setError(status === 401 || status === 403
          ? 'La API rechazó el acceso a los mercados públicos. Comprueba los permisos del servidor.'
          : requestError.response?.data?.detail || 'No se pudo cargar el feed. Comprueba la conexión con la API.')
      })
      .finally(() => setLoading(false))
  }, [filter, reload, statusFilter, protagonist])
  useEffect(() => {
    const refresh = () => marketService.list(listParams()).then(setMarkets).catch(() => setMarkets([]))
    window.addEventListener('bm-bet-placed', refresh)
    window.addEventListener('bm-market-resolved', refresh)
    return () => {
      window.removeEventListener('bm-bet-placed', refresh)
      window.removeEventListener('bm-market-resolved', refresh)
    }
  }, [filter, statusFilter, protagonist])

  useEffect(() => {
    const query = whoQuery.trim()
    if (query.length < 2) {
      setWhoResults({ people: [], couples: [] })
      return
    }
    setWhoSearching(true)
    const timer = setTimeout(() => {
      Promise.all([
        personService.search(query).catch(() => []),
        coupleService.search(query).catch(() => []),
      ])
        .then(([people, couples]) => setWhoResults({
          people: people.slice(0, 5),
          couples: couples.slice(0, 5),
        }))
        .finally(() => setWhoSearching(false))
    }, 300)
    return () => clearTimeout(timer)
  }, [whoQuery])

  const pickProtagonist = (kind, uuid, label) => {
    setProtagonist({ kind, uuid, label })
    setWhoQuery('')
    setWhoResults({ people: [], couples: [] })
    setWhoOpen(false)
  }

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

      {!loading && !error && !protagonist && <JokerRack markets={markets} />}

      <section className="who-search" aria-label="Buscar apuestas por protagonista">
        <div className="who-box">
          <Search size={16} aria-hidden="true" />
          <input
            value={protagonist ? protagonist.label : whoQuery}
            onChange={(e) => { setWhoQuery(e.target.value); setWhoOpen(true) }}
            onFocus={() => setWhoOpen(true)}
            onBlur={() => setTimeout(() => setWhoOpen(false), 150)}
            placeholder="Busca una persona o pareja y mira sus apuestas..."
            aria-label="Buscar persona o pareja"
            autoComplete="off"
          />
          {protagonist ? (
            <button type="button" className="who-clear" aria-label="Limpiar protagonista" onClick={() => setProtagonist(null)}>
              <X size={15} />
            </button>
          ) : whoSearching ? <span className="who-hint">Buscando...</span> : null}
          {whoOpen && !protagonist && (whoResults.people.length > 0 || whoResults.couples.length > 0) && (
            <div className="who-drop" role="listbox">
              {whoResults.people.length > 0 && (
                <>
                  <span className="who-group">Personas</span>
                  {whoResults.people.map((person) => (
                    <button key={person.uuid} type="button" role="option" aria-selected="false" onMouseDown={(e) => e.preventDefault()} onClick={() => pickProtagonist('person', person.uuid, person.fullName)}>
                      {person.fullName}
                    </button>
                  ))}
                </>
              )}
              {whoResults.couples.length > 0 && (
                <>
                  <span className="who-group">Parejas</span>
                  {whoResults.couples.map((couple) => (
                    <button key={couple.uuid} type="button" role="option" aria-selected="false" onMouseDown={(e) => e.preventDefault()} onClick={() => pickProtagonist('couple', couple.uuid, couple.members.join(' & '))}>
                      {couple.members.join(' & ')}
                    </button>
                  ))}
                </>
              )}
            </div>
          )}
        </div>
        {protagonist && !loading && !error && (
          <p className="who-count" role="status">
            {markets.length === 0
              ? `Sin apuestas con ${protagonist.label} por ahora.`
              : `${markets.length} ${markets.length === 1 ? 'apuesta' : 'apuestas'} con ${protagonist.label}.`}
          </p>
        )}
      </section>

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
