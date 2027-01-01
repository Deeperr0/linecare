import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  build: {
    // Spring Boot serves every file in this folder. Git ignores it.
    outDir: '../backend/src/main/resources/static',
    // Delete the previous build first, so old files are never served.
    emptyOutDir: true,
  },
  test: {
    // Gives the tests a pretend browser page, because Node has none.
    environment: 'jsdom',
  },
})
