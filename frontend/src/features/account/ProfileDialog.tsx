import { useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { api } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { passwordFormSchema } from '@/lib/schemas'
import { roleLabels, type User } from '@/lib/types'
import { DialogShell } from '@/ui/dialog'
import { Button } from '@/ui/button'
import { FormActions, FormError, TextField, setFormError } from '@/ui/forms'
import { Avatar } from '@/ui/presentation'
import { Notice } from '@/ui/states'

export function ProfileDialog({ user, close, logout }: { user: User; close: () => void; logout: () => void }) {
  const [changed, setChanged] = useState(false)
  const form = useForm({
    resolver: zodResolver(passwordFormSchema), defaultValues: { current: '', next: '', confirm: '' },
  })
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async ({ current, next }) => {
    try {
      await api.changePassword({ current, next })
      form.reset()
      setChanged(true)
    } catch (error) {
      setFormError(error, form.setError, ['current', 'next'])
    }
  })

  return <DialogShell open onOpenChange={(open) => { if (!open) close() }} title="Mon profil"
    description="Informations du compte authentifié." pending={isSubmitting}>
    <div className="profile-card"><Avatar name={user.name} /><div><strong>{user.name}</strong><p>{user.email}</p></div></div>
    <dl className="profile-details"><dt>Rôle</dt><dd>{roleLabels[user.role]}</dd></dl>
    {demoMode ? <>
      <h3 className="profile-section-title">Sécurité du compte</h3>
      <Notice>Changement de mot de passe provisoire, limité à la démonstration locale.</Notice>
      {changed && <Notice tone="success">Le mot de passe de démonstration a été modifié.</Notice>}
      <form className="form-stack" noValidate onSubmit={submit}>
        <TextField label="Mot de passe actuel" type="password" autoComplete="current-password" error={errors.current?.message} {...form.register('current')} />
        <TextField label="Nouveau mot de passe" type="password" autoComplete="new-password" error={errors.next?.message} {...form.register('next')} />
        <TextField label="Confirmation" type="password" autoComplete="new-password" error={errors.confirm?.message} {...form.register('confirm')} />
        <FormError>{errors.root?.message}</FormError>
        <FormActions cancel={close} pending={isSubmitting} action="Modifier le mot de passe" />
      </form>
    </> : <Notice>Le changement de mot de passe sera disponible après validation du contrat réel.</Notice>}
    <div className="profile-logout"><Button variant="secondary" onClick={logout} disabled={isSubmitting}>Se déconnecter</Button></div>
  </DialogShell>
}
