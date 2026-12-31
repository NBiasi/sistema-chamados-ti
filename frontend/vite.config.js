import fs from 'node:fs'
import path from 'node:path'
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const versaoBuild = Date.now().toString()

function pluginVersaoBuild() {
  return {
    name: 'plugin-versao-build',
    writeBundle(options) {
      const pastaSaida = options.dir || 'dist'
      fs.writeFileSync(
        path.resolve(pastaSaida, 'version.json'),
        JSON.stringify({ version: versaoBuild }),
        'utf-8'
      )
    },
  }
}

export default defineConfig({
  plugins: [react(), pluginVersaoBuild()],
  define: {
    global: 'globalThis',
    __APP_VERSION__: JSON.stringify(versaoBuild),
  },
  server: {
    host: '0.0.0.0',
    port: 5173,
    strictPort: true,
    watch: {
      usePolling: true,
    },
    hmr: {
      clientPort: 5173,
    },
    proxy: {
      '/api': {
        target: 'http://backend:8080',
        changeOrigin: true,
        secure: false,
      },
      '/ws-chamados': {
        target: 'ws://backend:8080',
        ws: true,
        changeOrigin: true,
      },
    },
  },
})