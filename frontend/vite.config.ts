
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],

  // Forward local API requests through Ubuntu's Nginx to Spring Boot.
  server: {
    proxy: {
      '/api': {
        target: 'http://192.168.220.132:8081',
        changeOrigin: true,
      },
    },
  },
})
