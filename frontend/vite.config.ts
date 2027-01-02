import { createHash } from 'node:crypto'
import { readFileSync } from 'node:fs'
import react from '@vitejs/plugin-react'
import { loadEnv, type Plugin } from 'vite'
import { defineConfig } from 'vitest/config'

/** Writes sw.js with the names of all built files, which change with every build. */
function serviceWorker(): Plugin {
  return {
    name: 'linecare-service-worker',
    apply: 'build',
    enforce: 'post',
    generateBundle(_, bundle) {
      const built = Object.keys(bundle).filter((file) => file.startsWith('assets/')).map((file) => `/${file}`)
      const files = JSON.stringify(['/', '/icon.svg', '/manifest.webmanifest', ...built.sort()])
      const template = readFileSync('service-worker.js', 'utf8')
      const version = createHash('sha256').update(files).update(readFileSync('index.html')).digest('hex').slice(0, 12)
      this.emitFile({
        type: 'asset',
        fileName: 'sw.js',
        source: template.replace('__VERSION__', version).replace('__FILES__', files),
      })
    },
  }
}

export default defineConfig(({ command, mode }) => {
  const env = loadEnv(mode, process.cwd(), 'VITE_')
  if (command === 'build' && (!env.VITE_FIREBASE_API_KEY || !env.VITE_FIREBASE_PROJECT_ID)) {
    throw new Error(
      'VITE_FIREBASE_API_KEY and VITE_FIREBASE_PROJECT_ID are missing. On your laptop, use "npm run build:local".',
    )
  }
  return {
    plugins: [react(), serviceWorker()],
    build: {
      // Spring Boot serves every file in this folder. Git ignores it.
      outDir: '../backend/src/main/resources/static',
      // Delete the previous build first, so old files are never served.
      emptyOutDir: true,
      // Small files stay files. The page's security rules don't allow inline fonts.
      assetsInlineLimit: 0,
    },
    server: {
      // While developing, send API calls to the backend.
      proxy: { '/api': 'http://127.0.0.1:8080' },
    },
    test: {
      // Gives the tests a pretend browser page, because Node has none.
      environment: 'jsdom',
      include: ['src/**/*.test.{ts,tsx}'],
    },
  }
})
