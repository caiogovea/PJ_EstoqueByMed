/** @type {import('tailwindcss').Config} */
/** Mapeia os tokens CSS da byMED para as classes utilitárias do Tailwind. */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        med: {
          bg: 'var(--color-warm-paper)',
          panel: 'var(--color-neutral-surface)',
          primary: 'var(--color-primary)',
          text: 'var(--color-neutral-text)',
          muted: 'var(--color-neutral-muted)',
          border: 'var(--color-neutral-border)',
          accent: 'var(--color-brand-yellow)',
          success: 'var(--color-success)',
          warning: 'var(--color-warning)',
          danger: 'var(--color-danger)',
        },
      },
    },
  },
  plugins: [],
};
