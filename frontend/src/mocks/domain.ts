import type {
  AttendanceSheet, AttendanceStatus, Counts, Enrollment, Role, Session, Statistics,
  Student, StudentHistory, StudentSummary, User,
} from '@/lib/types'
import type { Database, EnrollmentRecord, GroupRecord, SessionRecord, UserRecord } from './data'
import { enrollmentStatus, today } from '@/lib/utils'

export const absenceThreshold = 20

export class DemoError extends Error {
  constructor(public status: number, message: string, public fields?: Record<string, string>) {
    super(message)
  }
}

export function problem(status: number, message: string, fields?: Record<string, string>): never {
  throw new DemoError(status, message, fields)
}

export function studentSummary(student: Student): StudentSummary {
  const { id, registration, firstName, lastName } = student
  return { id, registration, firstName, lastName }
}

export function userView(account: UserRecord): User {
  const { id, name, email, role, active } = account
  return { id, name, email, role, active }
}

export function visibleGroups(db: Database, user: User) {
  return db.classes.filter((group) => user.role !== 'ENSEIGNANT' || group.teacherIds.includes(user.id))
}

export function getGroup(db: Database, user: User, id: string) {
  const group = db.classes.find((item) => item.id === id)
  if (!group) problem(404, 'Cette classe est introuvable.')
  if (user.role === 'ENSEIGNANT' && !group.teacherIds.includes(user.id)) {
    problem(403, 'Cette classe ne fait pas partie de vos affectations.')
  }
  return group
}

export function getStudent(db: Database, id: string) {
  const student = db.students.find((item) => item.id === id)
  if (!student) problem(404, 'Cet étudiant est introuvable.')
  return student
}

export function getSession(db: Database, user: User, id: string) {
  const session = db.sessions.find((item) => item.id === id)
  if (!session) problem(404, 'Cette séance est introuvable.')
  getGroup(db, user, session.classId)
  return session
}

export function groupView(db: Database, group: GroupRecord) {
  const date = today()
  const count = db.enrollments.filter((row) =>
    row.classId === group.id && enrollmentStatus(row, date) === 'Active'
    && db.students.some((student) => student.id === row.studentId && student.active),
  ).length
  return { ...group, studentCount: count }
}

export function sessionView(db: Database, record: SessionRecord): Session {
  const { id, classId, teacherId, date, startsAt, endsAt, subject, status } = record
  return {
    id, classId, teacherId, date, startsAt, endsAt, subject, status,
    className: db.classes.find((group) => group.id === classId)?.name ?? 'Classe indisponible',
    teacherName: db.users.find((user) => user.id === record.teacherId)?.name ?? 'Enseignant indisponible',
  }
}

export function enrollmentView(db: Database, record: EnrollmentRecord): Enrollment {
  const { id, classId, enrolledOn, endedOn } = record
  return { id, classId, enrolledOn, endedOn, student: studentSummary(getStudent(db, record.studentId)) }
}

export function eligibleStudents(db: Database, record: SessionRecord) {
  if (record.roster) return record.roster
  return [...new Set(db.enrollments.filter((row) =>
    row.classId === record.classId && row.enrolledOn <= record.date && (!row.endedOn || row.endedOn > record.date)
    && db.students.some((student) => student.id === row.studentId && student.active),
  ).map((row) => row.studentId))]
}

export function sheetView(db: Database, record: SessionRecord): AttendanceSheet {
  return {
    revision: record.revision,
    rows: eligibleStudents(db, record).map((id) => ({
      student: studentSummary(getStudent(db, id)),
      status: record.marks[id]?.status ?? null,
      justified: record.marks[id]?.justified ?? false,
      recordedAt: record.marks[id]?.recordedAt ?? null,
    })),
  }
}

export function requireSessionWriter(user: User, record: SessionRecord) {
  if (user.role !== 'ENSEIGNANT' || record.teacherId !== user.id) {
    problem(403, 'Seul l’enseignant de la séance peut effectuer cette action.')
  }
}

export function updateAttendance(
  db: Database,
  record: SessionRecord,
  body: { revision: number; rows: { studentId: string; status: AttendanceStatus }[] },
  recordedAt: string,
) {
  if (record.status !== 'OUVERTE') problem(409, 'La séance doit être ouverte pour enregistrer la feuille.')
  if (record.revision !== body.revision) problem(409, 'La feuille a changé. Rechargez la version enregistrée avant de continuer.')
  const allowed = new Set(eligibleStudents(db, record))
  const distinct = new Set(body.rows.map((row) => row.studentId))
  if (distinct.size !== body.rows.length || body.rows.some((row) => !allowed.has(row.studentId))) {
    problem(400, 'La feuille comporte des étudiants en double ou non admissibles.')
  }
  for (const row of body.rows) {
    const previous = record.marks[row.studentId]
    if (previous?.status !== row.status) {
      record.marks[row.studentId] = { status: row.status, justified: false, recordedAt }
    }
  }
  record.revision += 1
  return sheetView(db, record)
}

export function transitionSession(db: Database, record: SessionRecord, action: 'open' | 'close') {
  if (action === 'open' && record.status === 'PLANIFIEE') {
    const roster = eligibleStudents(db, record)
    if (!roster.length) problem(409, 'Inscrivez au moins un étudiant admissible avant d’ouvrir cette séance.')
    record.roster = roster
    record.status = 'OUVERTE'
  } else if (action === 'close' && record.status === 'OUVERTE') {
    const ids = eligibleStudents(db, record)
    if (!ids.length || ids.some((id) => !record.marks[id])) {
      problem(409, 'Enregistrez un statut pour chaque étudiant avant la clôture.')
    }
    record.status = 'CLOTUREE'
  } else {
    problem(409, 'Cette transition n’est pas possible dans l’état actuel.')
  }
  record.revision += 1
  return sessionView(db, record)
}

export function countAttendance(sessions: SessionRecord[], studentId?: string): Counts {
  const closed = sessions.filter((row) => row.status === 'CLOTUREE'
    && (!studentId || row.roster?.includes(studentId)))
  let observations = 0
  let present = 0
  let absent = 0
  let late = 0
  let justified = 0
  for (const row of closed) {
    const roster = studentId ? [studentId] : row.roster ?? []
    observations += roster.length
    for (const id of roster) {
      const mark = row.marks[id]
      if (mark?.status === 'PRESENT') present++
      if (mark?.status === 'ABSENT') {
        absent++
        if (mark.justified) justified++
      }
      if (mark?.status === 'RETARD') late++
    }
  }
  return {
    sessions: closed.length, observations, present, absent, late, justified,
    attendanceRate: observations ? present * 100 / observations : null,
    absenceRate: observations ? absent * 100 / observations : null,
  }
}

export function statistics(db: Database, user: User, classId?: string): Statistics {
  const groups = visibleGroups(db, user)
  if (classId) getGroup(db, user, classId)
  const scoped = classId ? groups.filter((row) => row.id === classId) : groups
  const allowed = new Set(scoped.map((row) => row.id))
  const sessions = db.sessions.filter((row) => allowed.has(row.classId))
  const studentRows = user.role === 'RESPONSABLE' ? db.students.flatMap((student) => {
    const counts = countAttendance(sessions, student.id)
    if (!counts.observations) return []
    const names = [...new Set(sessions.filter((row) => row.status === 'CLOTUREE' && row.roster?.includes(student.id))
      .map((row) => db.classes.find((group) => group.id === row.classId)?.name))]
    return [{
      ...counts, student: studentSummary(student), className: names.filter(Boolean).join(', '),
      atRisk: (counts.absenceRate ?? 0) >= absenceThreshold,
    }]
  }) : []
  return {
    totals: countAttendance(sessions),
    availableClasses: groups.map(({ id, name }) => ({ id, name })),
    classes: scoped.map(({ id, name }) => ({
      id, name, ...countAttendance(sessions.filter((row) => row.classId === id)),
    })),
    students: studentRows.sort((a, b) => (b.absenceRate ?? 0) - (a.absenceRate ?? 0)),
    recentSessions: [...sessions].sort((a, b) => b.date.localeCompare(a.date) || b.startsAt.localeCompare(a.startsAt))
      .slice(0, 5).map((record) => sessionView(db, record)),
    alertThreshold: user.role === 'RESPONSABLE' ? absenceThreshold : null,
  }
}

export function history(db: Database, user: User, studentId: string, classId?: string): StudentHistory {
  const student = getStudent(db, studentId)
  if (classId) getGroup(db, user, classId)
  const allowed = new Set(visibleGroups(db, user).filter((row) => !classId || row.id === classId).map((row) => row.id))
  const scoped = db.sessions.filter((row) => allowed.has(row.classId))
  if (user.role === 'ENSEIGNANT' && !db.enrollments.some((row) => row.studentId === studentId && allowed.has(row.classId))
    && !scoped.some((row) => row.roster?.includes(studentId))) {
    problem(403, 'Cet historique est hors de votre périmètre.')
  }
  return {
    student: studentSummary(student),
    entries: scoped.flatMap((row) => {
      const mark = row.marks[studentId]
      if (!mark) return []
      const view = sessionView(db, row)
      return [{ sessionId: row.id, className: view.className, subject: row.subject, date: row.date, ...mark }]
    }).sort((a, b) => b.date.localeCompare(a.date)),
    totals: countAttendance(scoped, studentId),
  }
}

export function allowRole(user: User, roles?: Role[]) {
  if (roles && !roles.includes(user.role)) problem(403, 'Cette action est réservée à un autre rôle.')
}
