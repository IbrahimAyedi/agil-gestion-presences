import { setupWorker } from 'msw/browser'
import { mockReadyHeader, mockReadyPath } from '@/lib/config'
import { handlers } from './handlers'

const worker = setupWorker(...handlers)
const unavailable = 'La simulation ne répond pas. Rechargez la page et vérifiez que les service workers sont autorisés.'
let started = false
let readiness: Promise<void> | undefined

async function startWorker() {
  let timer: number | undefined
  try {
    await Promise.race([
      worker.start({
        serviceWorker: { url: '/mockServiceWorker.js', options: { scope: '/', updateViaCache: 'none' } },
        onUnhandledRequest: 'bypass',
      }),
      new Promise<never>((_, reject) => {
        timer = window.setTimeout(() => reject(new Error(unavailable)), 8_000)
      }),
    ])
    started = true
  } finally {
    window.clearTimeout(timer)
  }
}

async function isIntercepting() {
  try {
    const response = await fetch(mockReadyPath, { cache: 'no-store', signal: AbortSignal.timeout(2_000) })
    return response.status === 204 && response.headers.get(mockReadyHeader) === '1'
  } catch {
    return false
  }
}

async function checkAndRecover() {
  if (!started) await startWorker()
  if (await isIntercepting()) return

  // An activated worker registration can outlive its active MSW client.
  worker.stop()
  started = false
  await startWorker()
  if (!await isIntercepting()) throw new Error(unavailable)
}

export function ensureMocking() {
  readiness ??= checkAndRecover().finally(() => { readiness = undefined })
  return readiness
}
