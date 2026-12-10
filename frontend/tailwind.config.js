/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        institutional: {
          ivory: '#F5F3ED',
          white: '#FFFFFF',
          card: '#FFFFFF',
          well: '#FAF8F5',
          border: '#E5E1D7',
          borderDark: '#D4CEBF',
          forest: '#315B48',
          forestHover: '#264839',
          forestTint: '#E8EFEA',
          ochre: '#C18B45',
          ochreHover: '#A87635',
          ochreTint: '#FAF4E8',
          terracotta: '#A65D48',
          terracottaHover: '#8C4D3B',
          terracottaTint: '#F7EEEB',
          charcoal: '#343A35',
          charcoalMuted: '#5B635D',
          charcoalLight: '#858D86',
        },
        priority: {
          low: '#315B48',        // Forest Green
          moderate: '#5E7A8A',   // Muted Slate Blue
          high: '#C18B45',       // Muted Ochre
          critical: '#A65D48',   // Terracotta Red
          neutral: '#6B736D',    // Muted Charcoal
        }
      }
    },
  },
  plugins: [],
}
