export const editionFor = (market = {}) => {
  const haystack = `${market.title || ''} ${(market.options || []).map((option) => option.label || '').join(' ')}`.toLowerCase()
  const negative = /(infiel|cuern|engañ|tercer|amante|mentira|\bex\b)/.test(haystack)
  if (negative) return 'Negativa'
  const hot = Boolean(market.trending) || Number(market.volume) >= 9000
  return hot ? 'Policromada' : 'Laminada'
}

export const editionTone = (edition) => {
  if (edition === 'Negativa') return 'negative'
  if (edition === 'Policromada') return 'poly'
  return 'laminated'
}

export const isClosingSoon = (closing) => /hoy|ahora|min/i.test(String(closing || ''))

export const topOption = (market = {}) => (market.options || []).reduce(
  (best, option) => (Number(option.probability) > Number(best?.probability ?? -1) ? option : best),
  null,
)

export const formatPool = (value) => Number(value || 0).toLocaleString('es-ES')

export const serialFor = (id) => String(id || 'BM')
  .replace(/[^a-z0-9]/gi, '')
  .slice(0, 4)
  .toUpperCase() || 'BM'
