import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { api } from '@/lib/api'
import { studentSchema } from '@/lib/schemas'
import type { Student } from '@/lib/types'
import { DialogShell } from '@/ui/dialog'
import { FormActions, FormError, TextField, setFormError } from '@/ui/forms'

export function StudentEditor({ student, close, saved }: {
  student?: Student; close: () => void; saved: (student: Student) => Promise<void>
}) {
  const form = useForm({
    resolver: zodResolver(studentSchema),
    defaultValues: { registration: student?.registration ?? '', firstName: student?.firstName ?? '',
      lastName: student?.lastName ?? '', email: student?.email ?? '' },
  })
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async (values) => {
    try {
      await saved(student ? await api.updateStudent(student.id, values) : await api.createStudent(values))
      close()
    } catch (error) {
      setFormError(error, form.setError, ['registration', 'firstName', 'lastName', 'email'])
    }
  })
  return <DialogShell title={student ? 'Modifier l’étudiant' : 'Nouvel étudiant'} description="Renseignez les données du référentiel étudiant."
    open pending={isSubmitting} onOpenChange={(open) => { if (!open) close() }}>
    <form className="form-stack" noValidate onSubmit={submit}>
      <TextField label="Numéro d’inscription" error={errors.registration?.message} {...form.register('registration')} />
      <div className="paired-fields">
        <TextField label="Prénom" error={errors.firstName?.message} {...form.register('firstName')} />
        <TextField label="Nom" error={errors.lastName?.message} {...form.register('lastName')} />
      </div>
      <TextField label="Courriel (facultatif)" type="email" error={errors.email?.message} {...form.register('email')} />
      <FormError>{errors.root?.message}</FormError>
      <FormActions cancel={close} pending={isSubmitting} action={student ? 'Enregistrer' : 'Ajouter l’étudiant'} />
    </form>
  </DialogShell>
}
