import react from '@vitejs/plugin-react'
import { createLogger, defineConfig } from 'vite'

const logger = createLogger()
const logError = logger.error
logger.error = (message, options) => {
  logError(message.replace(/([?&]token=)[^&#\s\u001b]+/g, '$1[redacted]'), options)
}

export default defineConfig({
  plugins: [react()],
  customLogger: logger,
  server: {
    proxy: {
      '/api': process.env.BOLGEMANA_API_URL ?? 'http://localhost:8080',
    },
  },
})
