import { delay, http, HttpResponse, type HttpResponseResolver } from 'msw'
import { z } from 'zod'
import { mockApiPrefix as base, mockReadyHeader, mockReadyPath } from '@/lib/config'
import {
  attendanceSchema, classSchema, classUpdateSchema, endEnrollmentSchema, enrollmentSchema,
  loginSchema, passwordSchema, sessionSchema, studentSchema, studentUpdateSchema, transitionSchema,
  userSchema, userUpdateSchema,
} from '@/lib/schemas'
import type { Role } from '@/lib/types'
import { readDatabase, sessionKey, writeDatabase, type Database, type UserRecord } from './data'
import { demoPassword } from './demo-accounts'
import {
  allowRole, DemoError, enrollmentView, getGroup, getSession, getStudent, groupView,
  history, problem, requireSessionWriter, sessionView, sheetView, statistics,
  transitionSession, updateAttendance, userView, visibleGroups,
} from './domain'

type MockContext = {
  request: Request
  params: Record<string, string | readonly string[] | undefined>
  db: Database
}

async function input<S extends z.ZodType>(request: Request, schema: S): Promise<z.output<S>> {
  const result = schema.safeParse(await request.json().catch(() => undefined), { error: () => 'Valeur invalide.' })
  if (result.success) return result.data
  const fields: Record<string, string> = {}
  for (const issue of result.error.issues) {
    if (typeof issue.path[0] === 'string') fields[issue.path[0]] = issue.message
  }
  problem(400, 'Vérifiez les informations saisies.', fields)
}

function param(context: MockContext, name = 'id') {
  const value = context.params[name]
  if (typeof value !== 'string') problem(404, 'Cette ressource est introuvable.')
  return value
}

async function digest(value: string) {
  const hash = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value))
  return Array.from(new Uint8Array(hash), (part) => part.toString(16).padStart(2, '0')).join('')
}

async function validPassword(user: UserRecord, password: string) {
  return user.demoPasswordDigest ? await digest(password) === user.demoPasswordDigest : password === demoPassword
}

function currentUser(db: Database) {
  const account = db.users.find((user) => user.id === sessionStorage.getItem(sessionKey) && user.active)
  if (!account) problem(401, 'Votre session a expiré. Reconnectez-vous.')
  return account
}

let fallbackQueue: Promise<unknown> = Promise.resolve()

function route(handle: (context: MockContext) => Response | Promise<Response>): HttpResponseResolver {
  return async ({ request, params }) => {
    await delay(160)
    const run = async () => handle({ request, params, db: readDatabase() })
    try {
      if (request.method === 'GET') return await run()
      if (navigator.locks) return await navigator.locks.request('agil-demo-write', run)
      const next = fallbackQueue.then(run)
      fallbackQueue = next.catch(() => undefined)
      return await next
    } catch (error) {
      if (error instanceof DemoError) {
        return HttpResponse.json({ message: error.message, fields: error.fields }, { status: error.status })
      }
      return HttpResponse.json({ message: 'La simulation est momentanément indisponible.' }, { status: 500 })
    }
  }
}

function secured(
  roles: Role[] | undefined,
  handle: (context: MockContext & { user: UserRecord }) => Response | Promise<Response>,
) {
  return route((context) => {
    const user = currentUser(context.db)
    allowRole(user, roles)
    return handle({ ...context, user })
  })
}

const admin: Role[] = ['ADMIN']
const teacher: Role[] = ['ENSEIGNANT']
const classReaders: Role[] = ['ADMIN', 'ENSEIGNANT']
const done = () => new HttpResponse(null, { status: 204 })
const newId = () => crypto.randomUUID()

function duplicateStudent(db: Database, registration: string, excludedId?: string) {
  if (db.students.some((student) => student.id !== excludedId && student.registration.toUpperCase() === registration.toUpperCase())) {
    problem(409, 'Ce numéro d’inscription est déjà utilisé.', { registration: 'Ce numéro est déjà attribué.' })
  }
}

function duplicateEmail(db: Database, email: string, excludedId?: string) {
  if (db.users.some((user) => user.id !== excludedId && user.email.toLowerCase() === email.toLowerCase())) {
    problem(409, 'Cette adresse est déjà utilisée.', { email: 'Cette adresse est déjà attribuée.' })
  }
}

function checkAssignment(db: Database, teacherIds: string[], classId?: string, currentTeacherIds: string[] = []) {
  if (teacherIds.some((id) => !currentTeacherIds.includes(id)
    && !db.users.some((account) => account.id === id && account.role === 'ENSEIGNANT' && account.active))) {
    problem(400, 'Choisissez un enseignant actif.', { teacherId: 'Enseignant indisponible.' })
  }
  if (classId && db.sessions.some((row) => row.classId === classId && row.status !== 'CLOTUREE'
    && !teacherIds.includes(row.teacherId))) {
    problem(409, 'Les séances planifiées ou ouvertes doivent rester dans le périmètre de leur enseignant.')
  }
}

export const handlers = [
  http.get(mockReadyPath, () => new HttpResponse(null, {
    status: 204,
    headers: { [mockReadyHeader]: '1', 'Cache-Control': 'no-store' },
  })),
  http.get(base + '/auth/session', secured(undefined, ({ user }) => HttpResponse.json(userView(user)))),
  http.post(base + '/auth/login', route(async ({ db, request }) => {
    const { email, password } = await input(request, loginSchema)
    const account = db.users.find((user) => user.email.toLowerCase() === email.toLowerCase() && user.active)
    if (!account || !await validPassword(account, password)) problem(401, 'Adresse ou mot de passe incorrect.')
    sessionStorage.setItem(sessionKey, account.id)
    return HttpResponse.json(userView(account))
  })),
  http.post(base + '/auth/logout', route(() => {
    sessionStorage.removeItem(sessionKey)
    return done()
  })),
  http.put(base + '/auth/password', secured(undefined, async ({ db, request, user }) => {
    const { current, next } = await input(request, passwordSchema)
    if (!await validPassword(user, current)) problem(400, 'Le mot de passe actuel est incorrect.', { current: 'Mot de passe incorrect.' })
    user.demoPasswordDigest = await digest(next)
    writeDatabase(db)
    return done()
  })),

  http.get(base + '/classes', secured(classReaders, ({ db, user }) =>
    HttpResponse.json(visibleGroups(db, user).map((group) => groupView(db, group))),
  )),
  http.post(base + '/classes', secured(admin, async ({ db, request }) => {
    const { teacherIds = [], ...values } = await input(request, classSchema)
    checkAssignment(db, teacherIds)
    const group = { ...values, id: newId(), teacherIds, archived: false }
    db.classes.push(group)
    writeDatabase(db)
    return HttpResponse.json(groupView(db, group), { status: 201 })
  })),
  http.get(base + '/classes/:id', secured(classReaders, (context) => {
    const { db, user } = context
    const group = getGroup(db, user, param(context))
    const enrollments = db.enrollments.filter((row) => row.classId === group.id).map((row) => enrollmentView(db, row))
    const sessions = db.sessions.filter((row) => row.classId === group.id)
      .sort((a, b) => b.date.localeCompare(a.date) || b.startsAt.localeCompare(a.startsAt))
      .map((row) => sessionView(db, row))
    return HttpResponse.json({ group: groupView(db, group), enrollments, sessions })
  })),
  http.patch(base + '/classes/:id', secured(admin, async (context) => {
    const { db, user, request } = context
    const values = await input(request, classUpdateSchema)
    const group = getGroup(db, user, param(context))
    if (values.teacherIds) checkAssignment(db, values.teacherIds, group.id, group.teacherIds)
    Object.assign(group, values)
    writeDatabase(db)
    return HttpResponse.json(groupView(db, group))
  })),
  http.post(base + '/classes/:id/enrollments', secured(admin, async (context) => {
    const { db, user, request } = context
    const values = await input(request, enrollmentSchema)
    const group = getGroup(db, user, param(context))
    const student = getStudent(db, values.studentId)
    if (group.archived || !student.active) problem(409, 'La classe et l’étudiant doivent être actifs.')
    const overlapping = db.enrollments.some((row) => row.classId === group.id && row.studentId === student.id
      && (!row.endedOn || row.endedOn > values.enrolledOn))
    if (overlapping) problem(409, 'Une inscription chevauche cette période.', { studentId: 'Inscription existante pour cette période.' })
    const enrollment = { ...values, id: newId(), classId: group.id, endedOn: null }
    db.enrollments.push(enrollment)
    writeDatabase(db)
    return HttpResponse.json(enrollmentView(db, enrollment), { status: 201 })
  })),
  http.patch(base + '/classes/:id/enrollments/:enrollmentId', secured(admin, async (context) => {
    const { db, user, request } = context
    const { endedOn } = await input(request, endEnrollmentSchema)
    const group = getGroup(db, user, param(context))
    const record = db.enrollments.find((row) => row.id === param(context, 'enrollmentId') && row.classId === group.id)
    if (!record) problem(404, 'Cette inscription est introuvable.')
    if (record.endedOn) problem(409, 'Cette inscription se trouve déjà dans l’historique.')
    if (endedOn < record.enrolledOn) problem(400, 'La date de fin doit suivre l’inscription.', { endedOn: 'Date de fin invalide.' })
    record.endedOn = endedOn
    writeDatabase(db)
    return HttpResponse.json(enrollmentView(db, record))
  })),

  http.get(base + '/students', secured(admin, ({ db }) => HttpResponse.json(db.students))),
  http.post(base + '/students', secured(admin, async ({ db, request }) => {
    const values = await input(request, studentSchema)
    duplicateStudent(db, values.registration)
    const student = { ...values, id: newId(), active: true }
    db.students.push(student)
    writeDatabase(db)
    return HttpResponse.json(student, { status: 201 })
  })),
  http.patch(base + '/students/:id', secured(admin, async (context) => {
    const { db, request } = context
    const values = await input(request, studentUpdateSchema)
    const student = getStudent(db, param(context))
    if (values.registration) duplicateStudent(db, values.registration, student.id)
    Object.assign(student, values)
    writeDatabase(db)
    return HttpResponse.json(student)
  })),
  http.get(base + '/students/:id/history', secured(undefined, (context) =>
    HttpResponse.json(history(context.db, context.user, param(context), new URL(context.request.url).searchParams.get('classId') ?? undefined)),
  )),

  http.post(base + '/classes/:id/sessions', secured(teacher, async (context) => {
    const { db, request, user } = context
    const values = await input(request, sessionSchema)
    const group = getGroup(db, user, param(context))
    if (group.archived) problem(409, 'Cette classe est archivée.')
    const record = {
      ...values, id: newId(), classId: group.id, teacherId: user.id, status: 'PLANIFIEE' as const,
      roster: null, marks: {}, revision: 0,
    }
    db.sessions.push(record)
    writeDatabase(db)
    return HttpResponse.json(sessionView(db, record), { status: 201 })
  })),
  http.get(base + '/sessions/:id', secured(classReaders, (context) =>
    HttpResponse.json(sessionView(context.db, getSession(context.db, context.user, param(context)))),
  )),
  http.post(base + '/sessions/:id/transition', secured(teacher, async (context) => {
    const { db, user, request } = context
    const { action } = await input(request, transitionSchema)
    const record = getSession(db, user, param(context))
    requireSessionWriter(user, record)
    const result = transitionSession(db, record, action)
    writeDatabase(db)
    return HttpResponse.json(result)
  })),
  http.get(base + '/sessions/:id/attendance', secured(classReaders, (context) =>
    HttpResponse.json(sheetView(context.db, getSession(context.db, context.user, param(context)))),
  )),
  http.put(base + '/sessions/:id/attendance', secured(teacher, async (context) => {
    const { db, user, request } = context
    const values = await input(request, attendanceSchema)
    const record = getSession(db, user, param(context))
    requireSessionWriter(user, record)
    const sheet = updateAttendance(db, record, values, new Date().toISOString())
    writeDatabase(db)
    return HttpResponse.json(sheet)
  })),

  http.get(base + '/statistics', secured(undefined, ({ db, user, request }) => {
    const classId = new URL(request.url).searchParams.get('classId') ?? undefined
    return HttpResponse.json(statistics(db, user, classId))
  })),
  http.get(base + '/users', secured(admin, ({ db }) => HttpResponse.json(db.users.map(userView)))),
  http.post(base + '/users', secured(admin, async ({ db, request }) => {
    const values = await input(request, userSchema)
    duplicateEmail(db, values.email)
    const account = { ...values, id: newId(), active: true }
    db.users.push(account)
    writeDatabase(db)
    return HttpResponse.json(userView(account), { status: 201 })
  })),
  http.patch(base + '/users/:id', secured(admin, async (context) => {
    const { db, user, request } = context
    const values = await input(request, userUpdateSchema)
    const account = db.users.find((row) => row.id === param(context))
    if (!account) problem(404, 'Ce compte est introuvable.')
    if (account.id === user.id && (values.active === false || (values.role && values.role !== user.role))) {
      problem(409, 'Vous ne pouvez pas retirer vos propres droits pendant la session.')
    }
    if ((values.active === false || (values.role && values.role !== 'ENSEIGNANT')) &&
      db.sessions.some((row) => row.teacherId === account.id && row.status !== 'CLOTUREE')) {
      problem(409, 'Ce compte reste nécessaire à des séances planifiées ou ouvertes.')
    }
    if (values.email) duplicateEmail(db, values.email, account.id)
    Object.assign(account, values)
    writeDatabase(db)
    return HttpResponse.json(userView(account))
  })),

  http.all(base + '/*', () => HttpResponse.json({ message: 'Opération indisponible dans la démonstration.' }, { status: 404 })),
]
