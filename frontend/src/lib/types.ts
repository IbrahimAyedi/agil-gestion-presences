export const roles = ['ADMIN', 'ENSEIGNANT', 'RESPONSABLE'] as const
export type Role = (typeof roles)[number]
export const roleLabels: Record<Role, string> = {
  ADMIN: 'Administration',
  ENSEIGNANT: 'Enseignant',
  RESPONSABLE: 'Responsable pédagogique',
}

export const attendanceStatuses = ['PRESENT', 'ABSENT', 'RETARD'] as const
export type AttendanceStatus = (typeof attendanceStatuses)[number]
export const attendanceLabels: Record<AttendanceStatus, string> = {
  PRESENT: 'Présent', ABSENT: 'Absent', RETARD: 'En retard',
}

export type SessionState = 'PLANIFIEE' | 'OUVERTE' | 'CLOTUREE'
export const sessionLabels: Record<SessionState, string> = {
  PLANIFIEE: 'Planifiée', OUVERTE: 'Ouverte', CLOTUREE: 'Clôturée',
}

export interface User {
  id: string
  name: string
  email: string
  role: Role
  active: boolean
}

export interface CreatedUser extends User {
  temporaryPassword?: string
}

export interface ClassGroup {
  id: string
  name: string
  level: string
  program: string
  teacherIds: string[]
  archived: boolean
  studentCount: number
}

export interface Student {
  id: string
  registration: string
  firstName: string
  lastName: string
  email: string
  active: boolean
}

export interface StudentSummary {
  id: string
  registration: string
  firstName: string
  lastName: string
}

export interface Enrollment {
  id: string
  classId: string
  student: StudentSummary
  enrolledOn: string
  endedOn: string | null
}

export interface Session {
  id: string
  classId: string
  className: string
  teacherId: string
  teacherName: string
  date: string
  startsAt: string
  endsAt: string
  subject: string
  status: SessionState
}

export interface ClassDetail {
  group: ClassGroup
  enrollments: Enrollment[]
  sessions: Session[]
}

export interface AttendanceRow {
  student: StudentSummary
  status: AttendanceStatus | null
  justified: boolean
  recordedAt: string | null
}

export interface AttendanceSheet {
  revision: number
  rows: AttendanceRow[]
}

export interface HistoryEntry {
  sessionId: string
  className: string
  subject: string
  date: string
  status: AttendanceStatus
  justified: boolean
  recordedAt: string | null
}

export interface Counts {
  sessions: number
  observations: number
  present: number
  absent: number
  late: number
  justified: number
  attendanceRate: number | null
  absenceRate: number | null
}

export interface StudentStatistic extends Counts {
  student: StudentSummary
  className: string
  atRisk: boolean
}

export interface Statistics {
  totals: Counts
  availableClasses: Pick<ClassGroup, 'id' | 'name'>[]
  classes: Array<Counts & Pick<ClassGroup, 'id' | 'name'>>
  students: StudentStatistic[]
  recentSessions: Session[]
  alertThreshold: number | null
}

export interface StudentHistory {
  student: StudentSummary
  entries: HistoryEntry[]
  totals: Counts
}

export interface ClassInput {
  name: string
  level: string
  program: string
  teacherIds?: string[]
}

export interface StudentInput {
  registration: string
  firstName: string
  lastName: string
  email: string
}

export interface SessionInput {
  subject: string
  date: string
  startsAt: string
  endsAt: string
}

export interface UserInput {
  name: string
  email: string
  role: Role
}
