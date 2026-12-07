import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': process.env.BOLGEMANA_API_URL ?? 'http://localhost:8080',
    },
  },
})
