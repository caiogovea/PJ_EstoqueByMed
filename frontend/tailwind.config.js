/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: { extend: { colors: { med: { bg: '#0b0c0b', panel: '#141513', accent: '#e8ea19' } } } },
  plugins: [],
};
