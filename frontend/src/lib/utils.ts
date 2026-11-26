import { clsx, type ClassValue } from 'clsx'
import { twMerge } from 'tailwind-merge'
import type { StudentSummary } from './types'

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}

export function fullName(person: Pick<StudentSummary, 'firstName' | 'lastName'>) {
  return person.firstName + ' ' + person.lastName
}

export function initials(name: string) {
  return name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]?.toUpperCase()).join('')
}

export function searchText(value: string) {
  return value.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLocaleLowerCase('fr').trim()
}

export function today() {
  const date = new Date()
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 10)
}

export function enrollmentStatus({ enrolledOn, endedOn }: { enrolledOn: string; endedOn: string | null }, date: string) {
  if (endedOn && endedOn <= date) return 'Terminée'
  if (enrolledOn > date) return 'À venir'
  return 'Active'
}

const dateFormat = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' })
const decimal = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 1 })
export const formatDate = (value: string) => dateFormat.format(new Date(value))
export const percent = (value: number | null) => value === null ? '—' : decimal.format(value) + ' %'
