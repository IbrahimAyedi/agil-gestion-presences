import type { Role } from '@/lib/types'

export const demoPassword = 'AgilDemo2026'
export const demoAccounts: { role: Role; name: string; email: string; id: string }[] = [
  { role: 'ADMIN', name: 'Leïla Haddad', email: 'admin@agil.example', id: 'admin' },
  { role: 'ENSEIGNANT', name: 'Nadia Ben Salem', email: 'enseignant@agil.example', id: 'teacher' },
  { role: 'RESPONSABLE', name: 'Sami Mansour', email: 'responsable@agil.example', id: 'manager' },
]
