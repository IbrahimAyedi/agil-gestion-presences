import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { api } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { classFormSchema } from '@/lib/schemas'
import type { ClassGroup } from '@/lib/types'
import { DialogShell } from '@/ui/dialog'
import { FormActions, FormError, SelectField, TextField, setFormError } from '@/ui/forms'
import { Button } from '@/ui/button'

export function ClassEditor({ group, close, saved }: {
  group?: ClassGroup; close: () => void; saved: (group: ClassGroup) => Promise<void>
}) {
  const form = useForm({
    resolver: zodResolver(classFormSchema),
    defaultValues: { name: group?.name ?? '', level: group?.level ?? '', program: group?.program ?? '', teacherId: group?.teacherIds[0] ?? '' },
  })
  const teachers = useQuery({ queryKey: ['users'], queryFn: ({ signal }) => api.users(signal), enabled: demoMode })
  const available = (teachers.data ?? []).filter((user) => user.role === 'ENSEIGNANT' && user.active)
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async ({ teacherId, ...fields }) => {
    const values = demoMode ? { ...fields, teacherIds: teacherId ? [teacherId] : [] } : fields
    try {
      await saved(group ? await api.updateClass(group.id, values) : await api.createClass(values))
      close()
    } catch (error) {
      setFormError(error, form.setError, ['name', 'level', 'program', 'teacherId'])
    }
  })

  return <DialogShell title={group ? 'Modifier la classe' : 'Nouvelle classe'} description="Renseignez le référentiel de la classe."
    open pending={isSubmitting} onOpenChange={(open) => { if (!open) close() }}>
    <form className="form-stack" noValidate onSubmit={submit}>
      <TextField label="Nom de la classe" error={errors.name?.message} {...form.register('name')} />
      <TextField label="Niveau" error={errors.level?.message} {...form.register('level')} />
      <TextField label="Filière" error={errors.program?.message} {...form.register('program')} />
      {demoMode && <SelectField label="Enseignant affecté" error={errors.teacherId?.message}
        hint="Affectation provisoire de démonstration." disabled={!teachers.isSuccess} {...form.register('teacherId')}>
        <option value="">{teachers.isPending ? 'Chargement des enseignants…' : 'Aucune affectation'}</option>
        {available.map((user) => <option key={user.id} value={user.id}>{user.name}</option>)}
        {group?.teacherIds[0] && !available.some((user) => user.id === group.teacherIds[0])
          && <option value={group.teacherIds[0]}>Enseignant actuellement indisponible</option>}
      </SelectField>}
      {demoMode && teachers.isError && <FormError>
        La liste des enseignants est indisponible. <Button variant="secondary" size="small"
          onClick={() => { void teachers.refetch() }}>Réessayer</Button>
      </FormError>}
      <FormError>{errors.root?.message}</FormError>
      <FormActions cancel={close} pending={isSubmitting} disabled={demoMode && !teachers.isSuccess}
        action={group ? 'Enregistrer' : 'Créer la classe'} />
    </form>
  </DialogShell>
}
