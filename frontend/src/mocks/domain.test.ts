import { describe, expect, it } from 'vitest'
import { seed } from './data'
import { countAttendance, getGroup, history, statistics, transitionSession, updateAttendance } from './domain'
import { sessionSchema } from '@/lib/schemas'

describe('conventions de la démonstration', () => {
  it('calcule seulement les observations des séances clôturées', () => {
    const db = seed()
    const counts = countAttendance(db.sessions)
    expect(counts.sessions).toBe(12)
    expect(counts.observations).toBe(116)
    expect(counts.present + counts.absent + counts.late).toBe(116)
    expect(counts.justified).toBeGreaterThan(0)
    expect(counts.justified).toBeLessThanOrEqual(counts.absent)
    expect(counts.attendanceRate).toBeCloseTo(counts.present / counts.observations * 100)
    expect(countAttendance(db.sessions, 'unknown').attendanceRate).toBeNull()
  })

  it('présente le seuil inclusif uniquement au responsable', () => {
    const db = seed()
    const manager = db.users.find((row) => row.id === 'manager')!
    const teacher = db.users.find((row) => row.id === 'teacher')!
    const reports = statistics(db, manager)
    expect(reports.alertThreshold).toBe(20)
    expect(reports.students.some((row) => row.atRisk)).toBe(true)
    expect(reports.students.every((row) => row.atRisk === ((row.absenceRate ?? 0) >= 20))).toBe(true)
    expect(statistics(db, teacher).students).toEqual([])
    expect(statistics(db, manager, 'marketing').totals.attendanceRate).toBeNull()
    const extra = structuredClone(db.sessions.find((row) => row.id === 'info-closed-3')!)
    extra.id = 'threshold-boundary'
    extra.roster = ['student-1']
    db.sessions.push(extra)
    const boundary = statistics(db, manager, 'info').students.find((row) => row.student.id === 'student-1')
    expect(boundary).toMatchObject({ absenceRate: 20, atRisk: true })
  })

  it('refuse une classe et un historique hors affectation', () => {
    const db = seed()
    const teacher = db.users.find((row) => row.id === 'teacher')!
    expect(() => getGroup(db, teacher, 'reseaux')).toThrow('affectations')
    expect(() => history(db, teacher, 'student-24')).toThrow('périmètre')
    expect(history(db, teacher, 'student-1').entries.length).toBe(4)
  })

  it('fige les étudiants à l’ouverture selon la date d’inscription', () => {
    const db = seed()
    const session = db.sessions.find((row) => row.id === 'gestion-planned')!
    const first = db.enrollments.find((row) => row.classId === 'gestion')!
    first.enrolledOn = '2026-11-28'
    transitionSession(db, session, 'open')
    expect(session.roster).toHaveLength(8)
    expect(session.roster).not.toContain(first.studentId)
    first.enrolledOn = '2026-11-26'
    expect(session.roster).not.toContain(first.studentId)
  })

  it('maintient une séance vide à l’état planifié pour permettre la reprise', () => {
    const db = seed()
    const session = db.sessions.find((row) => row.id === 'gestion-planned')!
    session.classId = 'marketing'
    expect(() => transitionSession(db, session, 'open')).toThrow('étudiant admissible')
    expect(session).toMatchObject({ status: 'PLANIFIEE', roster: null, revision: 0 })
  })

  it('refuse une clôture incomplète, prévient le doublon et interdit une écriture après clôture', () => {
    const db = seed()
    const session = db.sessions.find((row) => row.id === 'agile-today')!
    const id = session.roster![0]
    const recordedAt = '2026-11-26T10:00:00Z'
    const one = { studentId: id, status: 'ABSENT' as const }
    expect(() => transitionSession(db, session, 'close')).toThrow('chaque étudiant')
    expect(() => updateAttendance(db, session, { revision: 0, rows: [one, one] }, recordedAt)).toThrow('double')
    const rows = session.roster!.map((studentId) => ({ studentId, status: 'RETARD' as const }))
    expect(updateAttendance(db, session, { revision: 0, rows }, recordedAt).revision).toBe(1)
    expect(() => updateAttendance(db, session, { revision: 0, rows: [one] }, recordedAt)).toThrow('a changé')
    expect(transitionSession(db, session, 'close').status).toBe('CLOTUREE')
    expect(() => updateAttendance(db, session, { revision: 2, rows: [one] }, recordedAt)).toThrow('ouverte')
  })

  it('garde les absences justifiées dans l’historique, séparées des retards', () => {
    const db = seed()
    const manager = db.users.find((row) => row.id === 'manager')!
    const first = history(db, manager, 'student-1')
    expect(first.entries.some((row) => row.status === 'ABSENT' && row.justified)).toBe(true)
    expect(first.totals.justified).toBeGreaterThan(0)
  })

  it('rejette des horaires inversés et accepte une séance bien formée', () => {
    const base = { subject: 'Communication', date: '2026-11-26', startsAt: '09:00' }
    expect(sessionSchema.safeParse({ ...base, endsAt: '08:30' }).success).toBe(false)
    expect(sessionSchema.safeParse({ ...base, endsAt: '10:30' }).success).toBe(true)
  })
})
