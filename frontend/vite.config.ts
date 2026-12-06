import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    host: 'localhost',
    port: 5173,
    // 5173 が使用中のときは、別ポートで起動せずエラーにする
    strictPort: true,
    proxy: {
      // 開発中は /api を backend(Spring Boot)へ転送する。CORS の設定は不要
      '/api': 'http://127.0.0.1:8080',
    },
  },
})
