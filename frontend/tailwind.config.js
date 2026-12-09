/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        // Mesa y fondo del vórtice
        night: '#1a1a2e',
        nightDeep: '#0d0d18',
        felt: '#163a30',
        deepBlue: '#132238',
        crimson: '#4a1525',
        panel: '#1b2c47',

        // Carta física
        paper: '#f4f1ea',
        paperShade: '#e7e1d5',
        ink: '#101014',
        inkSoft: '#2a2a33',
        paperMuted: '#6b6558',

        // Fichas, mult y botones Balatro
        chip: '#009dff',
        chipDeep: '#006bb3',
        mult: '#ff4d4d',
        multDeep: '#b31b1b',
        play: '#ff9800',
        playDeep: '#b36a00',
        cash: '#22c55e',
        cashDeep: '#15803d',
        balGold: '#ffcc4d',

        // Texto sobre mesa
        text: '#f4f1ea',
        textDim: '#b9cbd4',
        textFaint: '#7e94a1',
      },
      fontFamily: {
        pixel: ['"Press Start 2P"', '"Courier New"', 'monospace'],
        arcade: ['"Press Start 2P"', '"Courier New"', 'monospace'],
        terminal: ['"VT323"', '"Courier New"', 'monospace'],
        ui: ['"Chakra Petch"', '"Trebuchet MS"', 'system-ui', 'sans-serif'],
        display: ['"Chakra Petch"', '"Trebuchet MS"', 'system-ui', 'sans-serif'],
        sans: ['"Chakra Petch"', 'system-ui', 'sans-serif'],
        mono: ['"VT323"', '"Courier New"', 'monospace'],
      },
      boxShadow: {
        hard: '6px 6px 0 #000',
        hardSm: '3px 3px 0 #000',
        hardLg: '9px 9px 0 #000',
        lip: 'inset 0 -4px 0 rgba(0, 0, 0, .22), 4px 4px 0 #000',
        hardChip: '4px 4px 0 #009dff',
        hardMult: '4px 4px 0 #ff4d4d',
        hardPlay: '4px 4px 0 #ff9800',
      },
      borderRadius: {
        card: '10px',
        arcade: '7px',
        chipBox: '6px',
      },
      keyframes: {
        'vortex-spin': {
          from: { transform: 'rotate(0deg) scale(1)' },
          to: { transform: 'rotate(360deg) scale(1.08)' },
        },
        'joker-float': {
          '0%, 100%': { transform: 'translateY(0) rotate(var(--tilt, 0deg))' },
          '50%': { transform: 'translateY(-7px) rotate(calc(var(--tilt, 0deg) * -1))' },
        },
        'rainbow-slide': {
          from: { backgroundPosition: '0% 50%' },
          to: { backgroundPosition: '300% 50%' },
        },
        'crt-roll': {
          from: { transform: 'translateY(-120px)' },
          to: { transform: 'translateY(100vh)' },
        },
      },
      animation: {
        'vortex-spin': 'vortex-spin 70s linear infinite',
        'joker-float': 'joker-float 5s ease-in-out infinite',
        'rainbow-slide': 'rainbow-slide 5s linear infinite',
        'crt-roll': 'crt-roll 9s linear infinite',
      },
    },
  },
  plugins: [],
}
