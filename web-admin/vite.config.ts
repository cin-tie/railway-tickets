import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Порт 5173 зафиксирован: он прописан в redirect URI клиента web-admin в Keycloak.
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, strictPort: true },
})
