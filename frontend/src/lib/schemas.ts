import { z } from 'zod'
import { attendanceStatuses, roles } from './types'

const name = z.string().trim().min(2, 'Saisissez au moins 2 caractères.').max(100, 'Limite de 100 caractères.')
const email = z.email('Saisissez une adresse électronique valide.').max(160, 'Limite de 160 caractères.')
const date = z.iso.date('Saisissez une date valide.')
const time = z.string().regex(/^([01]\d|2[0-3]):[0-5]\d$/, 'Saisissez une heure valide.')

export const loginSchema = z.object({ email, password: z.string().min(1, 'Saisissez le mot de passe.') })
const classFields = z.object({ name, level: name, program: name })
export const classSchema = classFields.extend({ teacherIds: z.array(z.string().min(1)).max(1).optional() })
export const classFormSchema = classFields.extend({ teacherId: z.string() })
export const classUpdateSchema = classSchema.partial().extend({ archived: z.boolean().optional() })
export const studentSchema = z.object({
  registration: z.string().trim().min(2, 'Saisissez un numéro d’inscription.').max(30, 'Limite de 30 caractères.'),
  firstName: name,
  lastName: name,
  email: z.union([email, z.literal('')]),
})
export const studentUpdateSchema = studentSchema.partial().extend({ active: z.boolean().optional() })
export const userSchema = z.object({ name, email, role: z.enum(roles) })
export const userResponseSchema = userSchema.extend({ id: z.string().min(1), active: z.boolean() })
export const userUpdateSchema = userSchema.partial().extend({ active: z.boolean().optional() })
export const enrollmentSchema = z.object({ studentId: z.string().min(1, 'Sélectionnez un étudiant.'), enrolledOn: date })
export const endEnrollmentSchema = z.object({ endedOn: date })
export const sessionSchema = z.object({ subject: name, date, startsAt: time, endsAt: time }).refine(
  (values) => values.endsAt > values.startsAt,
  { path: ['endsAt'], message: 'L’heure de fin doit suivre l’heure de début.' },
)
export const transitionSchema = z.object({ action: z.enum(['open', 'close']) })
export const attendanceSchema = z.object({
  revision: z.number().int().nonnegative(),
  rows: z.array(z.object({ studentId: z.string().min(1), status: z.enum(attendanceStatuses) })).min(1),
})
export const passwordSchema = z.object({
  current: z.string().min(1, 'Saisissez le mot de passe actuel.'),
  next: z.string().min(8, 'Utilisez au moins 8 caractères.').max(128, 'Limite de 128 caractères.'),
}).refine((value) => value.next !== value.current, {
  path: ['next'], message: 'Choisissez un mot de passe différent.',
})
export const passwordFormSchema = z.object({
  current: z.string().min(1, 'Saisissez le mot de passe actuel.'),
  next: z.string().min(8, 'Utilisez au moins 8 caractères.').max(128, 'Limite de 128 caractères.'),
  confirm: z.string(),
}).refine((value) => value.next !== value.current, {
  path: ['next'], message: 'Choisissez un mot de passe différent.',
}).refine((value) => value.confirm === value.next, {
  path: ['confirm'], message: 'Les deux saisies doivent être identiques.',
})
