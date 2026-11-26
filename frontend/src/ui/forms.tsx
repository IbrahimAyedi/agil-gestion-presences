import { useId, type ComponentProps, type ReactNode } from 'react'
import { Search } from 'lucide-react'
import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { ApiError } from '@/lib/api'
import { cn } from '@/lib/utils'
import { Button } from './button'
import { Notice } from './states'

interface FieldInfo {
  label: string
  error?: string
  hint?: string
}

function FieldMessage({ id, error, hint }: { id: string; error?: string; hint?: string }) {
  if (!error && !hint) return null
  return <span id={id} className={error ? 'field-error' : 'field-hint'}>{error ?? hint}</span>
}

export function TextField({ label, error, hint, id, className, endAction, ...props }: FieldInfo & ComponentProps<'input'> & { endAction?: ReactNode }) {
  const fallback = useId()
  const fieldId = id ?? fallback
  const messageId = fieldId + '-message'
  return <div className="form-field">
    <label htmlFor={fieldId}>{label}</label>
    <div className={endAction ? 'field-with-action' : undefined}>
      <input {...props} id={fieldId} className={cn('input', className)} aria-invalid={Boolean(error)}
        aria-describedby={error || hint ? messageId : undefined} />
      {endAction}
    </div>
    <FieldMessage id={messageId} error={error} hint={hint} />
  </div>
}

export function SelectField({ label, error, hint, id, className, children, ...props }: FieldInfo & ComponentProps<'select'>) {
  const fallback = useId()
  const fieldId = id ?? fallback
  const messageId = fieldId + '-message'
  return <div className="form-field">
    <label htmlFor={fieldId}>{label}</label>
    <select {...props} id={fieldId} className={cn('input', className)} aria-invalid={Boolean(error)}
      aria-describedby={error || hint ? messageId : undefined}>{children}</select>
    <FieldMessage id={messageId} error={error} hint={hint} />
  </div>
}

export function SearchBox({ value, onChange, placeholder = 'Rechercher…' }: {
  value: string; onChange: (value: string) => void; placeholder?: string
}) {
  return <div className="searchbox">
    <Search aria-hidden="true" size={17} />
    <input type="search" className="input" aria-label={placeholder} placeholder={placeholder}
      value={value} onChange={(event) => onChange(event.target.value)} />
  </div>
}

export function setFormError<T extends FieldValues>(error: unknown, setError: UseFormSetError<T>, fields: Path<T>[]) {
  if (error instanceof ApiError) {
    for (const field of fields) {
      if (error.fields[field]) setError(field, { type: 'server', message: error.fields[field] })
    }
  }
  setError('root', { type: 'server', message: error instanceof Error ? error.message : 'L’opération a échoué.' })
}

export function FormActions({ cancel, pending, disabled, action = 'Enregistrer' }: {
  cancel: () => void; pending: boolean; disabled?: boolean; action?: string
}) {
  return <footer className="dialog-actions">
    <Button variant="secondary" disabled={pending} onClick={cancel}>Annuler</Button>
    <Button type="submit" disabled={pending || disabled}>{pending ? 'Enregistrement…' : action}</Button>
  </footer>
}

export function FormError({ children }: { children?: ReactNode }) {
  return children ? <Notice tone="error">{children}</Notice> : null
}
