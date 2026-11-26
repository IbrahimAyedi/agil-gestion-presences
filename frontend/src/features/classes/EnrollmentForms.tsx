import { useQuery } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { api } from '@/lib/api'
import { endEnrollmentSchema, enrollmentSchema } from '@/lib/schemas'
import type { Enrollment } from '@/lib/types'
import { fullName, today } from '@/lib/utils'
import { DialogShell } from '@/ui/dialog'
import { FormActions, FormError, SelectField, TextField, setFormError } from '@/ui/forms'
import { Empty, ErrorPanel, Loading } from '@/ui/states'

export function EnrollStudent({ classId, close, saved }: {
  classId: string; close: () => void; saved: () => Promise<void>
}) {
  const students = useQuery({ queryKey: ['students'], queryFn: ({ signal }) => api.students(signal) })
  const form = useForm({
    resolver: zodResolver(enrollmentSchema), defaultValues: { studentId: '', enrolledOn: today() },
  })
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async (values) => {
    try {
      await api.enroll(classId, values)
      await saved()
      close()
    } catch (error) {
      setFormError(error, form.setError, ['studentId', 'enrolledOn'])
    }
  })
  const available = students.data?.filter((student) => student.active) ?? []
  return <DialogShell title="Inscrire un étudiant" description="Associez un étudiant actif à cette classe."
    open pending={isSubmitting} onOpenChange={(open) => { if (!open) close() }}>
    {students.isPending ? <Loading title="Chargement des étudiants…" /> :
      students.isError ? <ErrorPanel error={students.error} retry={() => { void students.refetch() }} /> :
      !available.length ? <Empty title="Aucun étudiant actif" detail="Ajoutez d’abord un étudiant au référentiel." /> :
      <form className="form-stack" noValidate onSubmit={submit}>
        <SelectField label="Étudiant" error={errors.studentId?.message} {...form.register('studentId')}>
          <option value="">Choisir un étudiant</option>
          {available.map((student) => <option key={student.id} value={student.id}>{fullName(student)} · {student.registration}</option>)}
        </SelectField>
        <TextField label="Date d’inscription" type="date" error={errors.enrolledOn?.message} {...form.register('enrolledOn')} />
        <FormError>{errors.root?.message}</FormError>
        <FormActions cancel={close} pending={isSubmitting} action="Inscrire" />
      </form>}
  </DialogShell>
}

export function EndEnrollment({ row, close, saved }: {
  row: Enrollment; close: () => void; saved: () => Promise<void>
}) {
  const form = useForm({
    resolver: zodResolver(endEnrollmentSchema), defaultValues: { endedOn: today() },
  })
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async ({ endedOn }) => {
    try {
      await api.endEnrollment(row.classId, row.id, endedOn)
      await saved()
      close()
    } catch (error) {
      setFormError(error, form.setError, ['endedOn'])
    }
  })
  return <DialogShell title="Terminer l’inscription"
    description={'L’inscription de ' + fullName(row.student) + ' restera consultable dans l’historique.'}
    open pending={isSubmitting} onOpenChange={(open) => { if (!open) close() }}>
    <form className="form-stack" noValidate onSubmit={submit}>
      <TextField label="Date de fin" type="date" min={row.enrolledOn} error={errors.endedOn?.message} {...form.register('endedOn')} />
      <FormError>{errors.root?.message}</FormError>
      <FormActions cancel={close} pending={isSubmitting} action="Terminer l’inscription" />
    </form>
  </DialogShell>
}
