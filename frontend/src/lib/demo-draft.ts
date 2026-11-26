import { attendanceStatuses, type AttendanceStatus } from './types'

const prefix = 'agil-demo-draft:'

export interface AttendanceDraft {
  revision: number
  edits: Record<string, AttendanceStatus>
}

export function draftKey(userId: string, sessionId: string) {
  return prefix + userId + ':' + sessionId
}

export function readDraft(key: string | null): AttendanceDraft | null {
  if (!key) return null
  try {
    const json = sessionStorage.getItem(key)
    const value = json ? JSON.parse(json) as Partial<AttendanceDraft> : null
    if (typeof value?.revision !== 'number' || !Number.isInteger(value.revision) || !value.edits) return null
    const edits = Object.fromEntries(Object.entries(value.edits).filter(([, status]) => attendanceStatuses.includes(status)))
    return Object.keys(edits).length ? { revision: value.revision, edits } : null
  } catch {
    return null
  }
}

export function persistDraft(key: string | null, draft: AttendanceDraft | null) {
  if (!key) return
  if (draft) sessionStorage.setItem(key, JSON.stringify(draft))
  else sessionStorage.removeItem(key)
}

export function clearDemoDrafts() {
  for (const key of Object.keys(sessionStorage)) {
    if (key.startsWith(prefix)) sessionStorage.removeItem(key)
  }
}
