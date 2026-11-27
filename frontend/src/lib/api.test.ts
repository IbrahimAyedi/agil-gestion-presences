import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('./config', () => ({
  apiBaseUrl: 'http://127.0.0.1:8080',
  demoMode: false,
}))

import { ApiError, api, sessionExpiredEvent } from './api'

describe('api client (real mode)', () => {
  const originalFetch = globalThis.fetch
  const originalDocument = globalThis.document
  const originalWindow = globalThis.window

  beforeEach(() => {
    Object.defineProperty(globalThis, 'document', {
      value: { cookie: '' },
      configurable: true,
    })
    const events: string[] = []
    Object.defineProperty(globalThis, 'window', {
      value: {
        dispatchEvent: (event: Event) => {
          events.push(event.type)
          return true
        },
        __events: events,
      },
      configurable: true,
    })
  })

  afterEach(() => {
    globalThis.fetch = originalFetch
    Object.defineProperty(globalThis, 'document', { value: originalDocument, configurable: true })
    Object.defineProperty(globalThis, 'window', { value: originalWindow, configurable: true })
    vi.restoreAllMocks()
  })

  it('fetches /auth/csrf when XSRF-TOKEN cookie is absent and sends X-XSRF-TOKEN on POST', async () => {
    const calls: Array<{ url: string; method: string; headers: Headers }> = []
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      const headers = new Headers(init?.headers)
      calls.push({ url, method: init?.method ?? 'GET', headers })
      if (url.endsWith('/auth/csrf')) {
        return new Response(JSON.stringify({ token: 'csrf-token-123' }), {
          status: 200,
          headers: { 'content-type': 'application/json' },
        })
      }
      return new Response(
        JSON.stringify({
          id: 'u1',
          name: 'Claire Martin',
          email: 'claire@campuspresence.local',
          role: 'ENSEIGNANT',
          active: true,
          temporaryPassword: 'TempPass!2026',
        }),
        { status: 201, headers: { 'content-type': 'application/json' } },
      )
    }) as typeof fetch

    const created = await api.createUser({
      name: 'Claire Martin',
      email: 'claire@campuspresence.local',
      role: 'ENSEIGNANT',
    })

    expect(created.temporaryPassword).toBe('TempPass!2026')
    expect(calls).toHaveLength(2)
    expect(calls[0].url).toBe('http://127.0.0.1:8080/auth/csrf')
    expect(calls[1].url).toBe('http://127.0.0.1:8080/users')
    expect(calls[1].method).toBe('POST')
    expect(calls[1].headers.get('X-XSRF-TOKEN')).toBe('csrf-token-123')
  })

  it('reuses decoded XSRF-TOKEN cookie without calling /auth/csrf', async () => {
    ;(globalThis.document as { cookie: string }).cookie = 'AGIL_SESSION=ignored; XSRF-TOKEN=cookie%2Dtoken%2B456'
    const calls: Array<{ url: string; headers: Headers }> = []
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      const headers = new Headers(init?.headers)
      calls.push({ url, headers })
      return new Response(null, { status: 204 })
    }) as typeof fetch

    await api.changePassword({ current: 'oldPass123', next: 'newPass1234' })

    expect(calls).toHaveLength(1)
    expect(calls[0].url).toBe('http://127.0.0.1:8080/auth/password')
    expect(calls[0].headers.get('X-XSRF-TOKEN')).toBe('cookie-token+456')
  })

  it('dispatches sessionExpiredEvent on 401 for protected endpoints, but not on 403 or login', async () => {
    const win = globalThis.window as unknown as { __events: string[] }
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input)
      if (url.endsWith('/auth/login')) {
        return new Response(JSON.stringify({ message: 'Identifiants invalides.' }), {
          status: 401,
          headers: { 'content-type': 'application/json' },
        })
      }
      if (url.endsWith('/students')) {
        return new Response(JSON.stringify({ message: 'Accès refusé.' }), {
          status: 403,
          headers: { 'content-type': 'application/json' },
        })
      }
      return new Response(JSON.stringify({ message: 'Non authentifié.' }), {
        status: 401,
        headers: { 'content-type': 'application/json' },
      })
    }) as typeof fetch

    ;(globalThis.document as { cookie: string }).cookie = 'XSRF-TOKEN=tok'

    await expect(api.signIn({ email: 'a@b.c', password: 'bad' })).rejects.toBeInstanceOf(ApiError)
    expect(win.__events).toEqual([])

    await expect(api.students()).rejects.toMatchObject({ status: 403 })
    expect(win.__events).toEqual([])

    await expect(api.classes()).rejects.toMatchObject({ status: 401 })
    expect(win.__events).toEqual([sessionExpiredEvent])
  })
})
