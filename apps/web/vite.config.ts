import path from 'node:path'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const polling = (process.env.VITE_USE_POLLING ?? '') !== ''

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': path.resolve(import.meta.dirname, './src'),
    },
  },
  server: {
    // Listens on every interface, not only 127.0.0.1: under WSL2 the Windows browser reaches the server through
    // localhost:5173 only this way.
    host: true,
    // File events do not always cross a volume mounted into a container, so hot reload never fires there: polling is
    // turned on by VITE_USE_POLLING only, and costs nothing outside Docker.
    ...(polling ? { watch: { usePolling: true } } : {}),
  },
})
