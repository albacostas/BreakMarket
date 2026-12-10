import axios from 'axios'

let accessTokenProvider

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
  timeout: 10000,
})

export const setAccessTokenProvider = (provider) => {
  accessTokenProvider = provider
}

export const getAccessToken = async () => accessTokenProvider ? accessTokenProvider() : ''

export const getApiUrl = (path) => {
  const baseURL = (api.defaults.baseURL || '/api').replace(/\/+$/, '')
  return `${baseURL}/${path.replace(/^\/+/, '')}`
}

api.interceptors.request.use(async (config) => {
  const requiresAuth = config.requiresAuth !== false
  delete config.requiresAuth
  if (requiresAuth && accessTokenProvider) {
    const token = await accessTokenProvider()
    if (token) config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

const avatars = {
  lucia: 'https://i.pravatar.cc/160?img=47',
  marcos: 'https://i.pravatar.cc/160?img=11',
  alex: 'https://i.pravatar.cc/160?img=68',
  sara: 'https://i.pravatar.cc/160?img=32',
  hugo: 'https://i.pravatar.cc/160?img=33',
  valeria: 'https://i.pravatar.cc/160?img=45',
}

export const mockMarkets = [
  {
    id: 'lucia-marcos', type: 'YES_NO', typeLabel: 'Sí / No', status: 'OPEN',
    title: '¿Romperán Lucía y Marcos antes del 31/12?',
    personA: { name: 'Lucía', avatar: avatars.lucia }, personB: { name: 'Marcos', avatar: avatars.marcos },
    probability: 68, yesOdds: 1.45, noOdds: 2.80, volume: 18420, closing: '31 Dic, 23:59',
    market_type: 'binary', trending: true,
    options: [
      { id: 'yes', label: 'Sí, romperán', probability: 68, odds: 1.45, color: '#FF2A6D' },
      { id: 'no', label: 'No romperán', probability: 32, odds: 2.80, color: '#9D4EDD' },
    ],
    history: [52,54,55,57,56,60,58,63,65,64,67,68].map((probability, i) => ({ time: `${i + 8}:00`, probability })),
  },
  {
    id: 'sara-hugo', type: 'PERSON', typeLabel: 'Por persona', status: 'OPEN',
    title: '¿Quién es el tercero de Sara y Hugo?',
    personA: { name: 'Sara', avatar: avatars.sara }, personB: { name: 'Hugo', avatar: avatars.hugo },
    probability: 54, yesOdds: 1.85, noOdds: 2.10, volume: 9260, closing: '24 Dic, 20:00',
    market_type: 'multiple', trending: true,
    options: [
      { id: 'ex', label: 'Su ex', probability: 54, odds: 2.10, avatar: avatars.alex },
      { id: 'classmate', label: 'Compañero de clase', probability: 29, odds: 3.40, avatar: avatars.valeria },
      { id: 'gym', label: 'Del gimnasio', probability: 17, odds: 5.25, avatar: avatars.marcos },
    ],
    history: [38,41,39,44,47,43,49,51,50,52,55,54].map((probability, i) => ({ time: `${i + 8}:00`, probability })),
  },
  {
    id: 'alex-valeria', type: 'YES_NO', typeLabel: 'Sí / No', status: 'OPEN',
    title: '¿Alex y Valeria se liarán esta noche?',
    personA: { name: 'Alex', avatar: avatars.alex }, personB: { name: 'Valeria', avatar: avatars.valeria },
    probability: 72, yesOdds: 1.38, noOdds: 3.10, volume: 6730, closing: 'Hoy, 02:00',
    market_type: 'binary', trending: true,
    options: [
      { id: 'yes', label: 'Sí se lían', probability: 72, odds: 1.38, color: '#FF2A6D' },
      { id: 'no', label: 'No se lían', probability: 28, odds: 3.10, color: '#9D4EDD' },
    ],
    history: [62,65,64,66,68,67,69,71,70,72,74,72].map((probability, i) => ({ time: `${i + 8}:00`, probability })),
  },
  {
    id: 'paula-dani', type: 'DATE', typeLabel: 'Por fecha', status: 'OPEN',
    title: '¿Cuándo anunciará su ruptura Paula?',
    personA: { name: 'Paula', avatar: avatars.valeria }, personB: { name: 'Dani', avatar: avatars.hugo },
    probability: 46, yesOdds: 2.20, noOdds: 1.90, volume: 4150, closing: '30 Ene, 00:00',
    market_type: 'multiple', trending: false,
    options: [
      { id: 'week', label: 'Esta semana', probability: 46, odds: 2.20 },
      { id: 'month', label: 'En 2–4 semanas', probability: 34, odds: 2.95 },
      { id: 'later', label: 'Más tarde', probability: 20, odds: 4.80 },
    ],
    history: [35,36,38,40,39,42,44,43,45,46,44,46].map((probability, i) => ({ time: `${i + 8}:00`, probability })),
  },
]

export const mockComments = [
  { id: 1, author: 'mariax', avatar: 'https://i.pravatar.cc/80?img=25', text: 'Los vi cenar separados ayer. Alguien tiene fotos?', upvotes: 42, time: 'hace 8 min' },
  { id: 2, author: 'ojosdetiktok', avatar: 'https://i.pravatar.cc/80?img=5', text: 'Dejó de seguir a Marcos a las 00:12. Esto pinta mal.', upvotes: 28, time: 'hace 21 min' },
  { id: 3, author: 'patataVIP', avatar: 'https://i.pravatar.cc/80?img=14', text: 'Yo digo que siguen juntos por pura inercia.', upvotes: 16, time: 'hace 1 h' },
]

export const mockActivity = [
  { id: 1, user: 'RosaOscura', amount: 100, option: 'Sí', odds: 1.45, time: 'hace 1 min' },
  { id: 2, user: 'exo4ever', amount: 25, option: 'No', odds: 2.80, time: 'hace 4 min' },
  { id: 3, user: 'cristalero', amount: 75, option: 'Sí', odds: 1.48, time: 'hace 7 min' },
]

const fallback = (data) => Promise.resolve({ data })

const unwrapCollection = (data) => {
  if (Array.isArray(data)) return data
  if (Array.isArray(data?.content)) return data.content
  const embedded = data?._embedded
  if (!embedded) return []
  return Object.values(embedded).find(Array.isArray) || []
}

const linkHref = (resource, relation, fallback) => {
  const href = resource?._links?.[relation]?.href || fallback
  if (!href) return undefined

  const url = new URL(href, window.location.origin)
  const apiPath = new URL(api.defaults.baseURL, window.location.origin).pathname.replace(/\/$/, '')
  const path = apiPath && (url.pathname === apiPath || url.pathname.startsWith(`${apiPath}/`))
    ? url.pathname.slice(apiPath.length) || '/'
    : url.pathname
  return `${path}${url.search}`
}

// Tamaño de página por defecto para listados: el backend pagina a 10 y sus
// enlaces `next` salen templados (los ignora el bucle de abajo), así que se
// pide una página grande para no recortar resultados (feed, cartera...).
const DEFAULT_PAGE_SIZE = 200

const getCollection = async (url, config) => {
  const mergedConfig = { ...(config || {}), params: { size: DEFAULT_PAGE_SIZE, ...(config?.params || {}) } }
  let response = await api.get(url, mergedConfig)
  const items = unwrapCollection(response.data)
  const visited = new Set()
  let next = response.data?._links?.next

  while (next?.href && !next.templated && !visited.has(next.href)) {
    visited.add(next.href)
    response = await api.get(linkHref({ _links: { next } }, 'next'), {
      requiresAuth: config?.requiresAuth,
    })
    items.push(...unwrapCollection(response.data))
    next = response.data?._links?.next
  }

  return items
}

const useMocks = import.meta.env.VITE_USE_MOCKS === 'true'

const avatarFor = (name = '') => `https://ui-avatars.com/api/?name=${encodeURIComponent(name)}&background=2E213B&color=F8F9FA&bold=true`

const formatClosingDate = (value) => {
  if (!value) return 'Sin fecha de cierre'
  return new Intl.DateTimeFormat('es-ES', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }).format(new Date(value))
}

const betTypeLabels = {
  YES_NO: 'Sí / No',
  PERSON: 'Por persona',
  DATE: 'Por fecha',
}

const normalizeMarket = (bet, couple, options = []) => {
  const members = couple?.members || []
  const personA = members[0] || { fullName: 'Persona A' }
  const personB = members[1] || { fullName: 'Persona B' }
  const pools = options.map(option => Number(option.totalPool || 0))
  const totalPool = pools.reduce((sum, pool) => sum + pool, 0)
  const rawProbabilities = options.map((option, index) => {
    if (totalPool > 0) return (pools[index] / totalPool) * 100
    const implied = 1 / Number(option.currentRate || 1)
    const impliedTotal = options.reduce((sum, item) => sum + (1 / Number(item.currentRate || 1)), 0)
    return (implied / impliedTotal) * 100
  })
  const probabilities = rawProbabilities.map((value) => Math.round(value))
  const roundingError = 100 - probabilities.reduce((sum, value) => sum + value, 0)
  if (probabilities.length > 0) probabilities[probabilities.length - 1] = Math.max(0, probabilities[probabilities.length - 1] + roundingError)
  const normalizedOptions = options.map((option, index) => ({
    id: option.uuid,
    label: option.description,
    probability: probabilities[index] || 0,
    odds: Number(option.currentRate),
    totalPool: option.totalPool,
    avatar: avatarFor(option.description),
  }))
  const firstOption = normalizedOptions[0]
  const secondOption = normalizedOptions[1]
  return {
    id: bet.uuid,
    type: bet.type,
    typeLabel: betTypeLabels[bet.type] || bet.type,
    status: bet.state,
    title: bet.description,
    personA: { name: personA.fullName, avatar: avatarFor(personA.fullName) },
    personB: { name: personB.fullName, avatar: avatarFor(personB.fullName) },
    probability: probabilities[0] || 0,
    yesOdds: firstOption?.odds || 0,
    noOdds: secondOption?.odds || 0,
    volume: totalPool,
    closing: formatClosingDate(bet.endDate),
    market_type: bet.type === 'YES_NO' ? 'binary' : 'multiple',
    trending: false,
    options: normalizedOptions,
    history: [],
    backend: { bet, couple, options },
  }
}

const getBackendMarkets = async (params = {}) => {
  const bets = await getCollection('/bets', {
    requiresAuth: false,
    params: {
      state: params.state || 'ACTIVE',
      description: params.search || undefined,
      type: params.type && params.type !== 'ALL' ? params.type : undefined,
      personId: params.personId || undefined,
      coupleId: params.coupleId || undefined,
    },
  })
  return Promise.all(bets.map(async (bet) => {
    const fullBet = bet.coupleUuid
      ? bet
      : (await api.get(linkHref(bet, 'self', `/bets/${bet.uuid}`), { requiresAuth: false })).data
    const coupleHref = linkHref(
      fullBet,
      'couple',
      fullBet.coupleUuid ? `/couples/${fullBet.coupleUuid}` : undefined,
    )
    if (!coupleHref) {
      throw new Error(`La apuesta ${bet.uuid} no incluye un enlace ni un identificador de pareja.`)
    }
    const [{ data: couple }, options] = await Promise.all([
      api.get(coupleHref, { requiresAuth: false }),
      getCollection(linkHref(fullBet, 'options', `/bets/${bet.uuid}/options`), { requiresAuth: false }),
    ])
    return normalizeMarket(fullBet, couple, options)
  }))
}

export const marketService = {
  list: async (params = {}) => {
    try { return await getBackendMarkets(params) }
    catch (error) {
      if (!useMocks) throw error
      let data = mockMarkets
      if (params.type && params.type !== 'ALL') data = data.filter(m => m.type === params.type)
      if (params.search) data = data.filter(m => m.title.toLowerCase().includes(params.search.toLowerCase()))
      return data
    }
  },
  get: async (id) => {
    try {
      const { data: bet } = await api.get(`/bets/${id}`, { requiresAuth: false })
      const [{ data: couple }, options] = await Promise.all([
        api.get(linkHref(bet, 'couple', `/couples/${bet.coupleUuid}`), { requiresAuth: false }),
        getCollection(linkHref(bet, 'options', `/bets/${id}/options`), { requiresAuth: false }),
      ])
      return normalizeMarket(bet, couple, options)
    } catch (error) {
      if (!useMocks) throw error
      return mockMarkets.find(m => m.id === id) || mockMarkets[0]
    }
  },
  create: async (payload) => {
    const { data } = await api.post('/bets', {
      coupleUuid: payload.coupleUuid,
      type: payload.type,
      description: payload.title,
      endDate: payload.closes_at ? payload.closes_at.slice(0, 10) : undefined,
      options: payload.options,
    })
    return data
  },
}

const normalizeEvidence = (item, images = []) => ({
  ...item,
  id: item.uuid,
  author: item.authorUuid,
  avatar: avatarFor(item.authorUuid),
  text: item.comment,
  time: formatClosingDate(item.submittedDate),
  images,
})

const getEvidenceDetails = async (item) => {
  if (item.authorUuid) return item
  const href = linkHref(item, 'self', `/evidence/${item.uuid}`)
  return (await api.get(href)).data
}

const getEvidenceImages = (evidence) => getCollection(linkHref(
  evidence,
  'images',
  `/evidence/${evidence.uuid}/images`,
))

const uploadEvidenceImage = async (uuid, file) => {
  const allowedTypes = ['image/jpeg', 'image/png', 'image/webp']
  if (!allowedTypes.includes(file.type)) {
    throw new Error('El formato debe ser JPEG, PNG o WebP.')
  }
  if (file.size > 5 * 1024 * 1024) {
    throw new Error('Cada imagen debe ocupar como máximo 5 MB.')
  }

  let upload
  try {
    ({ data: upload } = await api.post(`/evidence/${uuid}/upload-urls`, {
      filename: file.name,
      contentType: file.type,
    }))
  } catch (error) {
    throw new Error(error.response?.data?.detail || error.response?.data?.title || error.message)
  }
  const controller = new AbortController()
  const timeout = window.setTimeout(() => controller.abort(), 30_000)
  let response
  try {
    response = await fetch(upload.uploadUrl, {
      method: 'PUT',
      headers: { 'Content-Type': file.type },
      body: file,
      signal: controller.signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') {
      throw new Error('La subida tardó más de 30 segundos. Comprueba la conexión y que el bucket permita PUT desde el origen del frontend.')
    }
    const uploadHost = new URL(upload.uploadUrl).host
    throw new Error(`El navegador no pudo subir el archivo a ${uploadHost}. Comprueba que el CORS del bucket permite PUT desde ${window.location.origin} y la cabecera Content-Type; también revisa que la URL siga vigente.`)
  } finally {
    window.clearTimeout(timeout)
  }
  if (!response.ok) {
    throw new Error(`La subida del archivo falló (HTTP ${response.status}).`)
  }

  let image
  try {
    ({ data: image } = await api.post(`/evidence/${uuid}/images`, {
      imageId: upload.imageId,
      key: upload.key,
      filename: file.name,
      contentType: file.type,
    }))
  } catch (error) {
    throw new Error(error.response?.data?.detail || error.response?.data?.title || error.message)
  }
  return image
}

export const evidenceService = {
  listForBet: async (id) => {
    const items = await getCollection(`/bets/${id}/evidence`)
    return Promise.all(items.map(async (item) => {
      const detail = await getEvidenceDetails(item)
      const images = await getEvidenceImages(detail)
      return { ...normalizeEvidence(detail, images), state: detail.state }
    }))
  },
  submit: async (id, text, optionUUID, files = [], onImageProgress) => {
    let data
    try {
      ({ data } = await api.post(`/bets/${id}/evidence`, { optionUUID, comment: text }))
    } catch (error) {
      throw new Error(error.response?.data?.detail || error.response?.data?.title || error.message)
    }
    let completed = 0
    const uploads = await Promise.all(files.map(async (file) => {
      try {
        return { status: 'fulfilled', value: await uploadEvidenceImage(data.uuid, file) }
      } catch (reason) {
        return { status: 'rejected', reason }
      } finally {
        completed += 1
        onImageProgress?.(completed, files.length)
      }
    }))
    const images = uploads
      .filter(result => result.status === 'fulfilled')
      .map(result => result.value)
    const imageErrors = uploads
      .map((result, index) => result.status === 'rejected'
        ? `${files[index].name}: ${result.reason?.response?.data?.detail || result.reason?.message || 'error desconocido'}`
        : null)
      .filter(Boolean)
    return {
      ...normalizeEvidence(data, images),
      state: data.state,
      imageErrors,
    }
  },
  pending: async () => {
    const items = await getCollection('/evidence', { params: { state: 'PENDING' } })
    return Promise.all(items.map(async (item) => {
      const detail = await getEvidenceDetails(item)
      const images = await getEvidenceImages(detail)
      return { ...normalizeEvidence(detail, images), state: detail.state }
    }))
  },
  review: async (uuid, state) => (
    await api.patch(`/evidence/${uuid}`, [
      { op: 'replace', path: '/state', value: state },
    ], { headers: { 'Content-Type': 'application/json-patch+json' } })
  ).data,
}

export const ticketService = {
  listForBet: async (id) => {
    const items = await getCollection(`/bets/${id}/tickets`)
    return items.map(item => ({
      id: item.uuid,
      user: item.userUuid,
      amount: item.quantity,
      option: item.optionUuid,
      rate: Number(item.rate),
      state: item.state,
      createdDate: item.createdDate,
      resolvedDate: item.resolvedDate,
      time: formatClosingDate(item.createdDate),
      resolvedTime: item.resolvedDate ? formatClosingDate(item.resolvedDate) : '',
    }))
  },
}

export const orderService = {
  listForBet: async (betId, authorID) => {
    if (!authorID) return []
    const orders = await getCollection(`/users/${authorID}/orders`)
    return orders
      .filter(order => order.betUUID === betId)
      .map(normalizeOrder)
  },
  create: async (betId, payload) => {
    const { data } = await api.post(`/bets/${betId}/orders`, {
      userUUID: payload.userId,
      optionUUID: payload.optionId,
      quantity: payload.quantity,
      order: payload.order,
      targetRate: payload.targetRate,
    })
    return normalizeOrder(data)
  },
  cancel: async (betId, orderId) => {
    await api.delete(`/bets/${betId}/orders/${orderId}`)
  },
  notificationDetails: async (order) => {
    const [{ data: bet }, options] = await Promise.all([
      api.get(`/bets/${order.betUUID}`),
      getCollection(`/bets/${order.betUUID}/options`),
    ])
    return {
      market: bet.description || 'Mercado',
      option: options.find((option) => option.uuid === order.optionUUID)?.description || 'opción',
    }
  },
  portfolio: async (userId) => {
    if (!userId) return []
    const [orders, bets] = await Promise.all([
      getCollection(`/users/${userId}/orders`),
      getCollection('/bets'),
    ])
    const betById = new Map(bets.map(bet => [bet.uuid, bet]))
    const optionLabels = new Map()
    await Promise.all([...new Set(orders.map(order => order.betUUID))].map(async (betUUID) => {
      const options = await getCollection(`/bets/${betUUID}/options`)
      optionLabels.set(betUUID, new Map(options.map(option => [option.uuid, option.description])))
    }))
    return orders.map(order => ({
      ...normalizeOrder(order),
      market: betById.get(order.betUUID)?.description || 'Mercado',
      option: optionLabels.get(order.betUUID)?.get(order.optionUUID) || order.optionUUID,
    }))
  },
}

const normalizeOrder = (order) => ({
  id: order.orderUUID,
  betId: order.betUUID,
  optionId: order.optionUUID,
  userId: order.userUUID,
  type: order.orderType,
  targetRate: Number(order.targetRate),
  quantity: order.quantity,
  status: order.status,
  ticket: order.ticket || null,
  error: order.errorMessage || '',
  createdDate: order.createdDate,
  time: formatClosingDate(order.createdDate),
})

export const betService = {
  place: async (payload) => {
    const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
    if (!uuidPattern.test(payload.market_id || '') || !uuidPattern.test(payload.option_id || '')) {
      throw new Error('Selección de mercado inválida. Recarga la página e inténtalo de nuevo.')
    }
    if (!Number.isInteger(payload.amount) || payload.amount < 1) {
      throw new Error('La cantidad debe ser un número entero mayor que cero.')
    }
    const { data } = await api.post(`/bets/${payload.market_id}/tickets`, {
      optionUUID: payload.option_id,
      quantity: payload.amount,
    })
    return data
  },
  portfolio: async (status, userId) => {
    if (!userId) return []
    const [bets, userTickets] = await Promise.all([
      getCollection('/bets'),
      getCollection(`/users/${userId}/tickets`),
    ])
    const betById = new Map(bets.map(bet => [bet.uuid, bet]))
    const betIds = [...new Set(userTickets.map(ticket => ticket.betUuid))]
    await Promise.all(betIds.filter(betId => !betById.has(betId)).map(async (betId) => {
      const { data: bet } = await api.get(`/bets/${betId}`)
      betById.set(bet.uuid, bet)
    }))
    const optionLabels = new Map()
    await Promise.all(betIds.map(async (betId) => {
      const options = await getCollection(`/bets/${betId}/options`)
      optionLabels.set(betId, new Map(options.map(option => [option.uuid, option.description])))
    }))
    const tickets = userTickets.map(ticket => {
      const bet = betById.get(ticket.betUuid)
      const state = ticket.state
      const resolved = state === 'REDEEMED' || state === 'LOST'
      const won = ticket.state === 'REDEEMED'
      const payout = Number((ticket.quantity * ticket.rate).toFixed(2))
      return {
        id: ticket.uuid,
        marketId: ticket.betUuid,
        optionId: ticket.optionUuid,
        market: bet?.description || 'Mercado',
        option: optionLabels.get(ticket.betUuid)?.get(ticket.optionUuid) || ticket.optionUuid,
        amount: ticket.quantity,
        odds: ticket.rate,
        potential: payout,
        status: resolved ? 'RESOLVED' : state === 'PENDING' ? 'ACTIVE' : 'UNKNOWN',
        state,
        marketState: bet?.state,
        resolvedDate: ticket.resolvedDate ? formatClosingDate(ticket.resolvedDate) : '',
      }
    })
    return tickets.filter((ticket) => status === 'resolved'
      ? ticket.status === 'RESOLVED'
      : ticket.status !== 'RESOLVED')
  },
}

export const authService = {
  me: async () => normalizeUser((await api.get('/auth/me')).data),
}

const normalizeUser = (user) => ({
  ...user,
  id: user.uuid,
  balance: Number(user.coins || 0),
  avatar_url: avatarFor(user.username || user.fullName),
})

export const userService = {
  list: async () => {
    return (await getCollection('/users', { requiresAuth: false })).map(normalizeUser)
  },
  me: async () => {
    return authService.me()
  },
  leaderboard: async () => {
    const users = await userService.list()
    return users.sort((a, b) => b.balance - a.balance).map((user, index) => ({
      rank: index + 1,
      username: user.username,
      avatar: user.avatar_url,
      balance: user.balance,
      roi: '—',
      accuracy: '—',
    }))
  },
}

export const personService = {
  create: async (fullName) => (await api.post('/people', { fullName })).data,
  search: async (fullName) => {
    const items = await getCollection('/people', { requiresAuth: false, params: { fullName: fullName || undefined } })
    return items.map((person) => ({ uuid: person.uuid, fullName: person.fullName }))
  },
  findOrCreate: async (fullName) => {
    const matches = await getCollection('/people', { params: { fullName } })
    const existing = matches.find((person) => person.fullName.trim().toLocaleLowerCase() === fullName.trim().toLocaleLowerCase())
    return existing || personService.create(fullName)
  },
}

export const coupleService = {
  list: async () => getCollection('/couples'),
  search: async (name) => {
    const items = await getCollection('/couples', { requiresAuth: false, params: { name: name || undefined } })
    return items.map((couple) => ({
      uuid: couple.uuid,
      members: (couple.members || []).map((member) => member.fullName),
    }))
  },
  create: async (members) => (await api.post('/couples', { status: 'RELATIONSHIP', startDate: new Date().toISOString(), members })).data,
}
