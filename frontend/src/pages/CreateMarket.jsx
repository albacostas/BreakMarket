import { Fragment, useEffect, useMemo, useState } from 'react'
import {
  ArrowLeft,
  ArrowRight,
  CalendarDays,
  Check,
  Club,
  Coins,
  Crown,
  Diamond,
  Heart,
  Layers,
  Plus,
  Scale,
  Sparkles,
  Spade,
  Trash2,
  Users,
  Zap,
} from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { coupleService, marketService, personService } from '../services/api.js'
import { useAuth } from '../context/AuthContext.jsx'

const STEPS = [
  { id: 1, name: 'Ciega pequeña', hint: 'Elige el joker', Icon: Spade },
  { id: 2, name: 'Ciega grande', hint: 'Protagonistas', Icon: Users },
  { id: 3, name: 'Ciega jefe', hint: 'Publica la mano', Icon: Crown },
]

const MARKET_TYPES = [
  {
    value: 'YES_NO',
    tone: 'red',
    badge: 'COMÚN',
    name: 'JOKER CARMESÍ',
    title: 'Sí / No',
    desc: 'Dos caras, una sola jugada. Puro cara o cruz.',
    effect: 'Al elegir: duplica la tensión en la mesa.',
    Icon: Scale,
    Suit: Heart,
    suitName: 'CORAZONES',
    rank: 'A',
    statLabel: 'MULT',
    statValue: '×2',
  },
  {
    value: 'PERSON',
    tone: 'blue',
    badge: 'POCO COMÚN',
    name: 'JOKER ELÉCTRICO',
    title: 'Por persona',
    desc: 'Reparte el salseo entre varios sospechosos.',
    effect: 'Al elegir: +50 fichas por cada sospechoso.',
    Icon: Users,
    Suit: Spade,
    suitName: 'PICAS',
    rank: 'K',
    statLabel: 'CHIPS',
    statValue: '+50',
  },
  {
    value: 'DATE',
    tone: 'gold',
    badge: 'LEGENDARIO',
    name: 'JOKER LEGENDARIO',
    title: 'Por fecha',
    desc: 'El calendario decide quién cae primero.',
    effect: 'Al elegir: el tiempo juega a tu favor.',
    Icon: CalendarDays,
    Suit: Diamond,
    suitName: 'DIAMANTES',
    rank: 'Q',
    statLabel: 'ORO',
    statValue: '×1.5',
  },
]

const OPTION_SUITS = [Spade, Heart, Diamond, Club]
const OPTION_RANKS = ['10', 'J', 'Q', 'K', 'A']
const OPTION_ENHANCEMENTS = ['BONUS', 'MULT', 'WILD', 'GLASS', 'GOLD']

const initials = (name = '') => name
  .trim()
  .split(/\s+/)
  .slice(0, 2)
  .map((part) => part.charAt(0))
  .join('')
  .toUpperCase() || '?'

export default function CreateMarket() {
  const [step, setStep] = useState(1)
  const [type, setType] = useState('YES_NO')
  const [form, setForm] = useState({ title: '', person_a: '', person_b: '', closes_at: '' })
  const [coupleMode, setCoupleMode] = useState('existing')
  const [couples, setCouples] = useState([])
  const [couplesLoaded, setCouplesLoaded] = useState(false)
  const [couplesLoading, setCouplesLoading] = useState(false)
  const [couplesError, setCouplesError] = useState('')
  const [coupleSearch, setCoupleSearch] = useState('')
  const [selectedCouple, setSelectedCouple] = useState(null)
  const [personHints, setPersonHints] = useState({ a: [], b: [] })
  const [hintFor, setHintFor] = useState(null)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const { user } = useAuth()
  const [options, setOptions] = useState(['Con su ex', 'Compañero/a'])
  const navigate = useNavigate()

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })
  const filteredCouples = useMemo(() => {
    const query = coupleSearch.trim().toLocaleLowerCase()
    return couples.filter((couple) => couple.members.some((member) => member.fullName.toLocaleLowerCase().includes(query)))
  }, [couples, coupleSearch])

  const selectedType = MARKET_TYPES.find((item) => item.value === type) || MARKET_TYPES[0]
  const SelectedTypeIcon = selectedType.Icon
  const SelectedTypeSuit = selectedType.Suit
  const forgedNames = (coupleMode === 'existing' && selectedCouple
    ? selectedCouple.members.map((member) => member.fullName)
    : [form.person_a, form.person_b]
  ).map((name) => (name || '').trim()).filter(Boolean)
  const forgedOptions = (type === 'YES_NO' ? ['Sí', 'No'] : options.map((option) => option.trim()).filter(Boolean)).slice(0, 4)
  const forgedClose = form.closes_at ? `${form.closes_at.slice(8, 10)}/${form.closes_at.slice(5, 7)}` : 'sin fecha'

  useEffect(() => {
    if (step !== 2 || couplesLoaded || couplesLoading || couplesError) return
    setCouplesLoading(true)
    coupleService.list()
      .then((results) => {
        setCouples(results)
        setCouplesLoaded(true)
      })
      .catch(() => setCouplesError('No se pudieron cargar las parejas existentes. Puedes volver a intentarlo o crear una nueva.'))
      .finally(() => setCouplesLoading(false))
  }, [step, couplesLoaded, couplesLoading, couplesError])

  useEffect(() => {
    if (coupleMode !== 'new') return
    const fields = [['a', form.person_a], ['b', form.person_b]]
    const timer = setTimeout(() => {
      fields.forEach(([key, value]) => {
        const query = (value || '').trim()
        if (query.length < 2) {
          setPersonHints((current) => (current[key].length ? { ...current, [key]: [] } : current))
          return
        }
        personService.search(query)
          .then((results) => setPersonHints((current) => ({ ...current, [key]: results.slice(0, 5) })))
          .catch(() => setPersonHints((current) => ({ ...current, [key]: [] })))
      })
    }, 300)
    return () => clearTimeout(timer)
  }, [form.person_a, form.person_b, coupleMode])

  const goNext = () => {
    setError('')
    if (step === 2) {
      if (!form.title.trim()) {
        setError('Escribe la pregunta del mercado.')
        return
      }
      if (coupleMode === 'existing' && !selectedCouple) {
        setError('Busca y selecciona la pareja sobre la que se hará la apuesta.')
        return
      }
      if (coupleMode === 'new' && (!form.person_a.trim() || !form.person_b.trim())) {
        setError('Escribe el nombre de las dos personas de la nueva pareja.')
        return
      }
      if (coupleMode === 'new' && form.person_a.trim().toLocaleLowerCase() === form.person_b.trim().toLocaleLowerCase()) {
        setError('Una pareja debe estar formada por dos personas distintas.')
        return
      }
    }
    setStep(step + 1)
  }

  const setQuickClose = (days) => {
    const date = new Date(Date.now() + days * 24 * 60 * 60 * 1000)
    const pad = (value) => String(value).padStart(2, '0')
    const value = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    setForm((current) => ({ ...current, closes_at: value }))
  }

  const todayStr = () => {
    const now = new Date()
    const pad = (value) => String(value).padStart(2, '0')
    return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
  }

  const submit = async () => {
    setError('')
    setSubmitting(true)
    try {
      if (!user?.id) throw new Error('Debes iniciar sesión antes de crear un mercado.')
      if (!form.title.trim()) throw new Error('Escribe la pregunta del mercado.')
      if (!form.closes_at) throw new Error('Indica la fecha de cierre del mercado.')
      if (form.closes_at < todayStr()) throw new Error('La fecha de cierre no puede ser pasada. Todas las mesas cierran a las 23:59 (hora de Madrid).')
      if (type !== 'YES_NO') {
        const validOptions = options.map((o) => o.trim()).filter(Boolean)
        if (validOptions.length < 2) throw new Error('Debes añadir al menos dos opciones para el mercado.')
      }
      let couple = selectedCouple
      if (coupleMode === 'new') {
        const names = [form.person_a.trim(), form.person_b.trim()]
        const alreadyExists = couples.find((candidate) => {
          const members = candidate.members.map((member) => member.fullName.toLocaleLowerCase())
          return members.length === 2 && names.every((name) => members.includes(name.toLocaleLowerCase()))
        })
        if (alreadyExists) throw new Error('Esa pareja ya existe. Selecciónala desde la búsqueda de parejas existentes.')

        const [personA, personB] = await Promise.all(names.map((name) => personService.findOrCreate(name)))
        couple = await coupleService.create([personA.uuid, personB.uuid])
      }
      await marketService.create({
        title: form.title,
        type,
        options: type === 'DATE' ? options.map((o) => o.trim()).filter(Boolean) : type === 'YES_NO' ? ['Sí', 'No'] : options.map((o) => o.trim()).filter(Boolean),
        closes_at: form.closes_at,
        coupleUuid: couple.uuid,
      })
      navigate('/')
    } catch (submitError) {
      setError(submitError.message || 'No se pudo crear el mercado.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="create-page create-page--balatro">
      <section className="create-hud" aria-label="Progreso de la partida">
        <div className="create-hud-top">
          <span className="hud-ante">ANTE <b>1</b></span>
          <span className="hud-round"><Spade size={10} aria-hidden="true" /> CALLE {step}/3</span>
          <span className="hud-credits"><Coins size={12} aria-hidden="true" /> FICHAS <b>∞</b></span>
        </div>
        <div className="blind-track" role="list">
          {STEPS.map(({ id, name, hint, Icon }) => {
            const state = step > id ? 'is-cleared' : step === id ? 'is-active' : 'is-locked'
            return (
              <button
                key={id}
                type="button"
                role="listitem"
                className={`blind ${state}`}
                disabled={id > step}
                aria-current={step === id ? 'step' : undefined}
                onClick={() => (id < step ? setStep(id) : undefined)}
              >
                <span className="blind-icon"><Icon size={16} aria-hidden="true" /></span>
                <span className="blind-copy"><b>{name}</b><small>{hint}</small></span>
                <span className="blind-state">
                  {step > id ? <><Check size={10} aria-hidden="true" /> HECHA</> : step === id ? 'EN JUEGO' : 'BLOQ.'}
                </span>
              </button>
            )
          })}
        </div>
      </section>

      <div className="create-mat">
        <div className="create-card glass">
          <div className="create-heading">
            <button type="button" aria-label="Volver" onClick={() => (step > 1 ? setStep(step - 1) : navigate('/'))}><ArrowLeft size={18} /></button>
            <div>
              <span>Ronda {step} de 3 · Ante 1</span>
              <div className="step-line"><i style={{ width: `${step * 33.33}%` }} /></div>
            </div>
          </div>

          {step === 1 && <>
            <div className="create-title">
              <span className="create-kicker"><Sparkles size={12} aria-hidden="true" /> FORJA TU JOKER</span>
              <h1>Elige el <em>comodín</em> de la mesa</h1>
              <p>Cada Joker cambia las reglas de la partida. Escoge el formato de la exclusiva: su color, su ilustración y su efecto viajarán con la carta.</p>
            </div>
            <div className="joker-pick-grid" role="radiogroup" aria-label="Tipo de mercado">
              {MARKET_TYPES.map(({ value, tone, badge, name, title, desc, effect, Icon, Suit, suitName, rank, statLabel, statValue }) => {
                const active = type === value
                return (
                  <button
                    key={value}
                    type="button"
                    role="radio"
                    aria-checked={active}
                    className={`joker-pick joker-pick--${tone} ${active ? 'is-active' : ''}`}
                    onClick={() => {
                      setType(value)
                      if (value === 'DATE') setOptions(['2026-12-01', '2026-12-31'])
                      else if (value === 'PERSON') setOptions(['Con su ex', 'Compañero/a'])
                    }}
                  >
                    <span className="pc-card">
                      <span className="joker-pick-badge">{badge}</span>
                      <span className="pc-index pc-index--tl" aria-hidden="true"><b>{rank}</b><Suit size={15} /></span>
                      <span className="pc-index pc-index--br" aria-hidden="true"><b>{rank}</b><Suit size={15} /></span>
                      <span className="pc-suit-field" aria-hidden="true">
                        <Suit className="pc-watermark" size={132} strokeWidth={1} />
                        <span className="pc-medallion"><Icon size={42} strokeWidth={1.9} /></span>
                      </span>
                      <span className="joker-pick-name">{name}</span>
                      <span className="pc-tagline">{rank} DE {suitName}</span>
                    </span>
                    <span className="joker-pick-info">
                      <span className="joker-pick-info-head">
                        <strong>{title}</strong>
                        <span className="joker-pick-stats"><span>{statLabel}</span><b>{statValue}</b></span>
                      </span>
                      <small>{desc}</small>
                      <span className="joker-pick-effect"><b>EFECTO</b>{effect}</span>
                    </span>
                    <span className="joker-pick-check"><Check size={11} aria-hidden="true" /> EN MANO</span>
                  </button>
                )
              })}
            </div>
            <p className="ante-note"><Sparkles size={14} aria-hidden="true" /> Pista: los jokers legendarios pagan más, pero dependen del calendario. Elige con cabeza.</p>
          </>}

          {step === 2 && <>
            <div className="create-title">
              <span className="create-kicker"><Users size={12} aria-hidden="true" /> CIEGA GRANDE</span>
              <h1>Dales cara a la <em>carta</em></h1>
              <p>Cada exclusiva va sobre una pareja. Busca una existente o registra una nueva en la mesa.</p>
            </div>
            <div className="create-form">
              <label className="arcade-field">
                <span className="field-label"><Spade size={13} aria-hidden="true" /> Pregunta del mercado <i>OBLIGATORIO</i></span>
                <input value={form.title} onChange={set('title')} placeholder="¿Romperán antes de fin de año?" />
              </label>
              <div className="mode-label">MODO DE PAREJA</div>
              <div className="couple-mode-tabs" role="tablist" aria-label="Cómo elegir la pareja">
                <button type="button" role="tab" aria-selected={coupleMode === 'existing'} className={coupleMode === 'existing' ? 'active' : ''} onClick={() => { setCoupleMode('existing'); setSelectedCouple(null); setError('') }}><Users size={14} aria-hidden="true" /> Pareja existente</button>
                <button type="button" role="tab" aria-selected={coupleMode === 'new'} className={coupleMode === 'new' ? 'active' : ''} onClick={() => { setCoupleMode('new'); setSelectedCouple(null); setError('') }}><Plus size={14} aria-hidden="true" /> Nueva pareja</button>
              </div>
              {coupleMode === 'existing' ? <>
                <label className="arcade-field arcade-field--search">
                  <span className="field-label"><Spade size={13} aria-hidden="true" /> Buscar por nombre</span>
                  <input value={coupleSearch} onChange={(event) => setCoupleSearch(event.target.value)} placeholder="Escribe el nombre de una persona" />
                </label>
                {couplesLoading ? <p className="couple-state">Barajando parejas...</p> : couplesError ? <div className="form-error" role="alert">{couplesError}<button type="button" onClick={() => setCouplesError('')}>Reintentar</button></div> : (
                  <div className="couple-results">
                    {filteredCouples.map((couple, index) => (
                      <button type="button" key={couple.uuid} className={`couple-option ${selectedCouple?.uuid === couple.uuid ? 'selected' : ''}`} onClick={() => setSelectedCouple(couple)}>
                        <span className="couple-rank">{String(index + 1).padStart(2, '0')}</span>
                        <span className="couple-info">
                          <span className="couple-names">
                            {couple.members.map((member, memberIndex) => (
                              <span key={member.uuid || member.id || memberIndex}>
                                {memberIndex > 0 && <Heart size={11} fill="currentColor" aria-hidden="true" />}
                                {member.fullName}
                              </span>
                            ))}
                          </span>
                          <small>{couple.status.replace(/_/g, ' ')}</small>
                        </span>
                        {selectedCouple?.uuid === couple.uuid && <Check size={16} aria-hidden="true" />}
                      </button>
                    ))}
                    {!filteredCouples.length && <p className="couple-state">{coupleSearch ? 'No hay parejas con ese nombre.' : 'No hay parejas registradas todavía. Puedes crear una.'}</p>}
                  </div>
                )}
              </> : (
                <div className="person-fields">
                  {[
                    { key: 'a', field: 'person_a', label: 'Persona A' },
                    { key: 'b', field: 'person_b', label: 'Persona B' },
                  ].map(({ key, field, label }, index) => (
                    <React.Fragment key={key}>
                      {index === 1 && <div aria-hidden="true"><Heart size={17} fill="currentColor" /></div>}
                      <label className="arcade-field arcade-field--person">
                        <span className="field-label"><Heart size={13} aria-hidden="true" /> {label}</span>
                        <input
                          value={form[field]}
                          onChange={set(field)}
                          onFocus={() => setHintFor(key)}
                          onBlur={() => setTimeout(() => setHintFor(null), 150)}
                          placeholder="Nombre"
                          autoComplete="off"
                        />
                        {hintFor === key && personHints[key].length > 0 && (
                          <span className="who-drop person-drop">
                            <span className="who-group">Ya existen · elige para no duplicar</span>
                            {personHints[key].map((person) => (
                              <button
                                key={person.uuid}
                                type="button"
                                onMouseDown={(e) => e.preventDefault()}
                                onClick={() => {
                                  setForm((current) => ({ ...current, [field]: person.fullName }))
                                  setHintFor(null)
                                }}
                              >
                                {person.fullName}
                              </button>
                            ))}
                          </span>
                        )}
                      </label>
                    </React.Fragment>
                  ))}
                  <p className="couple-state person-note">Se busca en la API mientras escribes. Si no existe, se crea al publicar el mercado.</p>
                </div>
              )}
            </div>
          </>}

          {step === 3 && <>
            <div className="create-title">
              <span className="create-kicker"><Crown size={12} aria-hidden="true" /> CIEGA JEFE</span>
              <h1>Sella la carta</h1>
              <p>Coloca los últimos modificadores y clava la fecha de cierre. Lo que ves a la derecha es el Joker que saldrá a la mesa.</p>
            </div>
            <div className="round-summary">
              <span className={`round-joker round-joker--${selectedType.tone}`}><SelectedTypeIcon size={14} aria-hidden="true" /> {selectedType.name}</span>
              <span>{type === 'YES_NO' ? 'SÍ / NO' : `${options.length} modificadores`}</span>
            </div>
            <div className="forge-grid">
              <div className="create-form forge-form">
                {type !== 'YES_NO' && (
                  <div className="dynamic-options option-hand">
                    <header className="options-head">
                      <span className="field-label"><Layers size={13} aria-hidden="true" /> Modificadores de la carta</span>
                      <span className="options-count">{options.length} MODS</span>
                    </header>
                    <p className="options-hint">Cada modificador se reparte como una carta jugable. Añade los sospechosos del salseo.</p>
                    {options.map((option, index) => {
                      const suitIndex = index % OPTION_SUITS.length
                      const SuitIcon = OPTION_SUITS[suitIndex]
                      const redSuit = suitIndex === 1 || suitIndex === 2
                      return (
                        <div className={`option-card ${redSuit ? 'is-red' : 'is-black'}`} key={index}>
                          <span className="option-rank">
                            <b>{OPTION_RANKS[index % OPTION_RANKS.length]}</b>
                            <SuitIcon size={12} aria-hidden="true" />
                          </span>
                          <span className="option-enhancement">{OPTION_ENHANCEMENTS[index % OPTION_ENHANCEMENTS.length]}</span>
                          <input value={option} onChange={(e) => setOptions(options.map((o, j) => (j === index ? e.target.value : o)))} aria-label={`Modificador ${index + 1}`} placeholder="Escribe un modificador..." />
                          <button type="button" aria-label={`Eliminar modificador ${index + 1}`} disabled={options.length <= 2} onClick={() => setOptions(options.filter((_, j) => j !== index))}><Trash2 size={16} /></button>
                        </div>
                      )
                    })}
                    <button type="button" className="add-option" onClick={() => setOptions([...options, 'Nueva opción'])}><Plus size={16} /> Añadir modificador</button>
                    {options.length < 2 && <p className="couple-state" style={{ color: '#B42318' }}>Se necesitan al menos 2 modificadores.</p>}
                  </div>
                )}
                <label className="arcade-field arcade-field--date">
                  <span className="field-label"><CalendarDays size={13} aria-hidden="true" /> Fecha de cierre <i>OBLIGATORIO</i></span>
                  <input type="date" value={form.closes_at} onChange={set('closes_at')} />
                  <small className="field-hint">Todas las mesas cierran a las 23:59 (hora de Madrid) del día elegido.</small>
                </label>
                <div className="close-presets">
                  <span>CIERRE RÁPIDO</span>
                  <button type="button" onClick={() => setQuickClose(1)}>Mañana</button>
                  <button type="button" onClick={() => setQuickClose(7)}>+7 días</button>
                  <button type="button" onClick={() => setQuickClose(30)}>+30 días</button>
                </div>
              </div>

              <aside className="forge-preview" aria-label="Vista previa de la carta">
                <span className="forge-preview-kicker">EN MANO · VISTA PREVIA</span>
                <div className={`forge-card forge-card--${selectedType.tone}`}>
                  <span className="forge-frame" aria-hidden="true" />
                  <SelectedTypeSuit className="forge-watermark" size={158} strokeWidth={1} aria-hidden="true" />
                  <header className="forge-head">
                    <span className="forge-head-index"><b>{selectedType.rank}</b><SelectedTypeSuit size={12} aria-hidden="true" /></span>
                    <span>{selectedType.title}</span>
                  </header>
                  <span className="forge-art" aria-hidden="true"><SelectedTypeIcon size={46} strokeWidth={1.5} /></span>
                  <div className="forge-duo">
                    {forgedNames.length ? forgedNames.slice(0, 2).map((name, index) => (
                      <span className="forge-face" key={`${name}-${index}`}>{initials(name)}</span>
                    )) : (
                      <>
                        <span className="forge-face">?</span>
                        <span className="forge-face">?</span>
                      </>
                    )}
                  </div>
                  <h3 className="forge-title">{form.title.trim() || 'Tu pregunta aparecerá aquí'}</h3>
                  <ul className="forge-mods">
                    {forgedOptions.map((option, index) => (
                      <li key={`${option}-${index}`}>
                        <span>{option}</span>
                        <b>{Math.round(100 / Math.max(forgedOptions.length, 1))}%</b>
                      </li>
                    ))}
                  </ul>
                  <footer className="forge-foot">
                    <span>BOUNTY <b>0</b></span>
                    <span>CIERRA <b>{forgedClose}</b></span>
                  </footer>
                </div>
                <p className="forge-note"><Sparkles size={13} aria-hidden="true" /> La carta entra en la mesa en cuanto pulses ALL-IN.</p>
              </aside>
            </div>
          </>}

          {error && <div className="form-error" role="alert">{error}</div>}

          <div className={`create-actions ${step === 3 ? 'is-final' : ''}`}>
            {step > 1 ? (
              <button type="button" className="back-button" onClick={() => setStep(step - 1)}><ArrowLeft size={15} /> Atrás</button>
            ) : (
              <span className="action-note"><Diamond size={12} aria-hidden="true" /> 3 ciegas · 1 Joker</span>
            )}
            <button type="button" className={`next-button ${step === 3 ? 'publish-button' : ''}`} disabled={submitting} onClick={() => (step < 3 ? goNext() : submit())}>
              {submitting ? (
                <><Sparkles size={16} /> Forjando carta...</>
              ) : step < 3 ? (
                <>Siguiente ciega <ArrowRight size={18} /></>
              ) : (
                <>
                  <span className="publish-stack"><b>ALL-IN</b><small>Publicar en la mesa</small></span>
                  <Zap size={22} />
                </>
              )}
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
