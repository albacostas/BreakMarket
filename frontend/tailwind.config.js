/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        // Mesa / tapete
        void: '#0f172a',
        voidDeep: '#080d18',
        hud: '#101c33',
        hud2: '#1b2b49',
        panel: '#223250',

        // Carta física
        card: '#f8fafc',
        cardShade: '#e2e8f0',
        ink: '#0f172a',
        inkSoft: '#24314a',
        onPaperMuted: '#5b6b85',

        // Acentos
        chip: '#3b82f6',
        chipDeep: '#1d4ed8',
        mult: '#ff4d4d',
        crimson: '#991b1b',
        felt: '#064e3b',
        planet: '#22c55e',
        planetDeep: '#047857',
        gold: '#f59e0b',
        goldDeep: '#b45309',
        tarot: '#a855f7',
        tarotDeep: '#7e22ce',

        // Texto sobre mesa
        text: '#e2e8f0',
        textDim: '#a8b6cc',
        textFaint: '#7487a3',
      },
      fontFamily: {
        display: ['"Chakra Petch"', '"Trebuchet MS"', 'system-ui', 'sans-serif'],
        ui: ['"Chakra Petch"', 'system-ui', 'sans-serif'],
        arcade: ['"Silkscreen"', '"Chakra Petch"', 'monospace'],
        pixel: ['"Silkscreen"', '"Chakra Petch"', 'monospace'],
        terminal: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
        sans: ['"Space Grotesk"', 'system-ui', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
      },
      boxShadow: {
        hard: '4px 4px 0 #000',
        hardSm: '2px 2px 0 #000',
        hardLg: '7px 7px 0 #000',
        lip: 'inset 0 -4px 0 rgba(0, 0, 0, .28), 4px 4px 0 #000',
        lipSm: 'inset 0 -3px 0 rgba(0, 0, 0, .26), 3px 3px 0 #000',
        hardGold: '4px 4px 0 #f59e0b',
        hardMult: '4px 4px 0 #ff4d4d',
        hardChip: '4px 4px 0 #3b82f6',
      },
      borderRadius: {
        card: '9px',
        arcade: '5px',
      },
    },
  },
  plugins: [],
}
