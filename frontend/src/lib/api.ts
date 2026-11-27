import { apiBaseUrl, demoMode } from './config'
import { userResponseSchema } from './schemas'
import type {
  AttendanceSheet, AttendanceStatus, ClassDetail, ClassGroup, ClassInput, CreatedUser, Enrollment,
  Session, SessionInput, Statistics, Student, StudentHistory, StudentInput, User, UserInput,
} from './types'

export const sessionExpiredEvent = 'agil:session-expired'

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public fields: Record<string, string> = {},
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

const fallbackMessages: Record<number, string> = {
  400: 'La demande contient des données invalides.',
  401: 'Votre session a expiré. Reconnectez-vous.',
  403: 'Vous n’avez pas accès à cette ressource.',
  404: 'Cette ressource est introuvable.',
  409: 'Les données ont changé. Veuillez les vérifier.',
}

interface RequestOptions {
  body?: unknown
  method?: 'POST' | 'PUT' | 'PATCH'
  signal?: AbortSignal
  expireSession?: boolean
  empty?: boolean
}

function readCookie(name: string): string | null {
  if (typeof document === 'undefined' || !document.cookie) return null
  const prefix = name + '='
  for (const part of document.cookie.split(';')) {
    const trimmed = part.trim()
    if (trimmed.startsWith(prefix)) {
      return decodeURIComponent(trimmed.slice(prefix.length))
    }
  }
  return null
}

async function resolveCsrfToken(signal: AbortSignal): Promise<string | null> {
  const existing = readCookie('XSRF-TOKEN')
  if (existing) return existing
  if (!apiBaseUrl) return null
  try {
    const response = await fetch(apiBaseUrl + '/auth/csrf', {
      credentials: 'include',
      headers: { Accept: 'application/json' },
      signal,
    })
    const cookieToken = readCookie('XSRF-TOKEN')
    if (cookieToken) return cookieToken
    if (response.ok && response.headers.get('content-type')?.includes('application/json')) {
      const payload = await response.json().catch(() => null) as { token?: unknown } | null
      if (payload && typeof payload.token === 'string' && payload.token) return payload.token
    }
  } catch (error) {
    if (signal.aborted) throw error
  }
  return null
}

async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  if (!apiBaseUrl) throw new ApiError(0, 'Configurez l’adresse de l’API réelle avant de vous connecter.')
  if (demoMode && path.startsWith('/auth/')) {
    try {
      const { ensureMocking } = await import('@/mocks/browser')
      await ensureMocking()
    } catch {
      throw new ApiError(0, 'La simulation ne répond pas. Rechargez la page et vérifiez que les service workers sont autorisés.')
    }
  }
  const method = options.method ?? 'GET'
  const headers = new Headers({ Accept: 'application/json' })
  if (options.body !== undefined) headers.set('Content-Type', 'application/json')

  const deadline = AbortSignal.timeout(15_000)
  const signal = options.signal ? AbortSignal.any([options.signal, deadline]) : deadline
  try {
    if (!demoMode && method !== 'GET') {
      const csrf = await resolveCsrfToken(signal)
      if (csrf) headers.set('X-XSRF-TOKEN', csrf)
    }
    const response = await fetch(apiBaseUrl + path, {
      credentials: 'include',
      method,
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal,
    })
    if (!response.ok) {
      if (response.status === 401 && options.expireSession !== false) {
        window.dispatchEvent(new Event(sessionExpiredEvent))
      }
      const problem: unknown = await response.json().catch(() => null)
      const values = problem && typeof problem === 'object' ? problem as Record<string, unknown> : {}
      const fields = values.fields && typeof values.fields === 'object'
        ? Object.fromEntries(Object.entries(values.fields).filter((entry): entry is [string, string] => typeof entry[1] === 'string'))
        : {}
      throw new ApiError(response.status,
        typeof values.message === 'string' ? values.message :
          fallbackMessages[response.status] ?? 'Le service est momentanément indisponible.',
        fields)
    }
    if (options.empty) return undefined as T
    if (response.status === 204) throw new ApiError(0, 'Le service a renvoyé une réponse vide inattendue.')
    const data: unknown = await response.json().catch((error: unknown) => {
      if (signal.aborted) throw error
      throw new ApiError(0, 'Le service a renvoyé une réponse inattendue.')
    })
    return data as T
  } catch (error) {
    if (options.signal?.aborted || error instanceof ApiError) throw error
    if (deadline.aborted) throw new ApiError(0, 'Le service a mis trop de temps à répondre. Vérifiez le résultat avant de réessayer.')
    throw new ApiError(0, 'Connexion au service impossible. Vérifiez votre réseau puis réessayez.')
  }
}

async function readIdentity(path: string, options: RequestOptions): Promise<User> {
  const result = userResponseSchema.safeParse(await request<unknown>(path, options))
  if (!result.success) throw new ApiError(0, 'La réponse d’authentification ne correspond pas au contrat provisoire.')
  return result.data
}

const id = encodeURIComponent

export const api = {
  session: (signal?: AbortSignal) => readIdentity('/auth/session', { signal, expireSession: false }),
  signIn: (body: { email: string; password: string }) => readIdentity('/auth/login', { method: 'POST', body, expireSession: false }),
  signOut: () => request<void>('/auth/logout', { method: 'POST', expireSession: false, empty: true }),
  changePassword: (body: { current: string; next: string }) => request<void>('/auth/password', { method: 'PUT', body, empty: true }),

  classes: (signal?: AbortSignal) => request<ClassGroup[]>('/classes', { signal }),
  classDetail: (value: string, signal?: AbortSignal) => request<ClassDetail>('/classes/' + id(value), { signal }),
  createClass: (body: ClassInput) => request<ClassGroup>('/classes', { method: 'POST', body }),
  updateClass: (value: string, body: Partial<ClassInput & { archived: boolean }>) =>
    request<ClassGroup>('/classes/' + id(value), { method: 'PATCH', body }),

  students: (signal?: AbortSignal) => request<Student[]>('/students', { signal }),
  createStudent: (body: StudentInput) => request<Student>('/students', { method: 'POST', body }),
  updateStudent: (value: string, body: Partial<StudentInput & { active: boolean }>) =>
    request<Student>('/students/' + id(value), { method: 'PATCH', body }),
  history: (value: string, classId?: string, signal?: AbortSignal) =>
    request<StudentHistory>('/students/' + id(value) + '/history' + (classId ? '?classId=' + id(classId) : ''), { signal }),

  enroll: (classId: string, body: { studentId: string; enrolledOn: string }) =>
    request<Enrollment>('/classes/' + id(classId) + '/enrollments', { method: 'POST', body }),
  endEnrollment: (classId: string, enrollmentId: string, endedOn: string) =>
    request<Enrollment>('/classes/' + id(classId) + '/enrollments/' + id(enrollmentId), { method: 'PATCH', body: { endedOn } }),

  createSession: (classId: string, body: SessionInput) =>
    request<Session>('/classes/' + id(classId) + '/sessions', { method: 'POST', body }),
  sessionDetail: (value: string, signal?: AbortSignal) => request<Session>('/sessions/' + id(value), { signal }),
  transition: (value: string, action: 'open' | 'close') =>
    request<Session>('/sessions/' + id(value) + '/transition', { method: 'POST', body: { action } }),
  attendance: (value: string, signal?: AbortSignal) =>
    request<AttendanceSheet>('/sessions/' + id(value) + '/attendance', { signal }),
  saveAttendance: (value: string, body: { revision: number; rows: { studentId: string; status: AttendanceStatus }[] }) =>
    request<AttendanceSheet>('/sessions/' + id(value) + '/attendance', { method: 'PUT', body }),

  stats: (classId?: string, signal?: AbortSignal) =>
    request<Statistics>('/statistics' + (classId ? '?classId=' + id(classId) : ''), { signal }),
  users: (signal?: AbortSignal) => request<User[]>('/users', { signal }),
  createUser: (body: UserInput) => request<CreatedUser>('/users', { method: 'POST', body }),
  updateUser: (value: string, body: Partial<UserInput & { active: boolean }>) =>
    request<User>('/users/' + id(value), { method: 'PATCH', body }),
}
