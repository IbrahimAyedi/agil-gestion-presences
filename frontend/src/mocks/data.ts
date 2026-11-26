import type { AttendanceStatus, ClassGroup, SessionInput, SessionState, Student, User } from '@/lib/types'
import { demoAccounts } from './demo-accounts'

export type GroupRecord = Omit<ClassGroup, 'studentCount'>
export interface UserRecord extends User { demoPasswordDigest?: string }
export interface EnrollmentRecord {
  id: string
  classId: string
  studentId: string
  enrolledOn: string
  endedOn: string | null
}
export interface Mark {
  status: AttendanceStatus
  justified: boolean
  recordedAt: string
}
export interface SessionRecord extends SessionInput {
  id: string
  classId: string
  teacherId: string
  status: SessionState
  roster: string[] | null
  marks: Record<string, Mark>
  revision: number
}
export interface Database {
  classes: GroupRecord[]
  students: Student[]
  enrollments: EnrollmentRecord[]
  sessions: SessionRecord[]
  users: UserRecord[]
}

const groups: GroupRecord[] = [
  { id: 'info', name: 'L2 Informatique', level: '2ᵉ année', program: 'Informatique', teacherIds: ['teacher'], archived: false },
  { id: 'gestion', name: 'L1 Gestion', level: '1ʳᵉ année', program: 'Sciences de gestion', teacherIds: ['teacher'], archived: false },
  { id: 'reseaux', name: 'L3 Réseaux', level: '3ᵉ année', program: 'Réseaux et télécoms', teacherIds: ['other-teacher'], archived: false },
  { id: 'marketing', name: 'L2 Marketing', level: '2ᵉ année', program: 'Marketing digital', teacherIds: ['teacher'], archived: false },
]

const firstNames = ['Inès', 'Yassine', 'Meriem', 'Amine', 'Nour', 'Adam', 'Lina', 'Rayen', 'Salma', 'Rania', 'Malek', 'Yasmine', 'Anis', 'Sarra', 'Omar', 'Farah']
const lastNames = ['Trabelsi', 'Jaziri', 'Mansouri', 'Ayari', 'Baccar', 'Cherif', 'Hamdi', 'Khalfallah', 'Bouzid', 'Kooli', 'Gharbi', 'Bensaïd']
const sizes = [12, 9, 8]

export function seed(): Database {
  const students: Student[] = []
  const enrollments: EnrollmentRecord[] = []
  const sessions: SessionRecord[] = []
  for (const [groupIndex, size] of sizes.entries()) {
    const group = groups[groupIndex]
    const roster: string[] = []
    for (let index = 0; index < size; index++) {
      const counter = students.length + 1
      const studentId = 'student-' + counter
      students.push({
        id: studentId, registration: 'AG-' + String(counter).padStart(4, '0'),
        firstName: firstNames[(counter - 1) % firstNames.length],
        lastName: lastNames[(counter - 1) % lastNames.length],
        email: 'etudiant' + counter + '@agil.example', active: true,
      })
      enrollments.push({ id: 'enrollment-' + counter, classId: group.id, studentId, enrolledOn: '2026-09-14', endedOn: null })
      roster.push(studentId)
    }

    const subjects = ['Conception agile', 'Communication professionnelle', 'Atelier pratique', 'Méthodologie']
    for (const [sessionIndex, subject] of subjects.entries()) {
      const date = '2026-11-' + [4, 10, 16, 23][sessionIndex].toString().padStart(2, '0')
      const marks: Record<string, Mark> = {}
      for (const [index, studentId] of roster.entries()) {
        const selector = (index * 7 + sessionIndex * 3 + groupIndex) % 17
        const status = selector < 2 ? 'ABSENT' : selector < 4 ? 'RETARD' : 'PRESENT'
        marks[studentId] = { status, justified: selector === 0, recordedAt: date + 'T10:00:00Z' }
      }
      sessions.push({
        id: group.id + '-closed-' + (sessionIndex + 1), classId: group.id, teacherId: group.teacherIds[0],
        status: 'CLOTUREE', date, startsAt: '08:30', endsAt: '10:00', subject,
        roster: [...roster], marks, revision: 1,
      })
    }
  }
  sessions.push(
    { id: 'agile-today', classId: 'info', teacherId: 'teacher', status: 'OUVERTE', date: '2026-11-26', startsAt: '09:00', endsAt: '10:30', subject: 'Conception agile', roster: enrollments.filter((row) => row.classId === 'info').map((row) => row.studentId), marks: {}, revision: 0 },
    { id: 'gestion-planned', classId: 'gestion', teacherId: 'teacher', status: 'PLANIFIEE', date: '2026-11-27', startsAt: '10:00', endsAt: '11:30', subject: 'Gestion de projet', roster: null, marks: {}, revision: 0 },
  )
  return {
    classes: structuredClone(groups), students, enrollments, sessions,
    users: [
      ...demoAccounts.map((account) => ({ ...account, active: true })),
      { id: 'other-teacher', name: 'Imed Gharbi', email: 'reseaux@agil.example', role: 'ENSEIGNANT', active: true },
    ],
  }
}

export const databaseKey = 'agil-demo-data-v1'
export const sessionKey = 'agil-demo-session-v1'

function dataStorage() {
  return navigator.locks ? localStorage : sessionStorage
}

export function readDatabase(): Database {
  const saved = dataStorage().getItem(databaseKey)
  if (saved) {
    try {
      return JSON.parse(saved) as Database
    } catch {
      return seed()
    }
  }
  return seed()
}

export function writeDatabase(db: Database) {
  dataStorage().setItem(databaseKey, JSON.stringify(db))
}
