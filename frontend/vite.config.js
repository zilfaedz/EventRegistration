import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '..', '')
  return {
    envDir: '..',
    plugins: [react(), tailwindcss()],
    server: {
      proxy: { '/api': 'http://127.0.0.1:' + (env.PORT || 8080) },
    },
  }
})
