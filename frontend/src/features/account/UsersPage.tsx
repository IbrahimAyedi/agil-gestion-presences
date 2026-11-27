import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { zodResolver } from '@hookform/resolvers/zod'
import { Check, Copy, Plus, SquarePen } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { useAuth } from '@/app/auth'
import { api } from '@/lib/api'
import { demoMode } from '@/lib/config'
import { refreshData } from '@/lib/queries'
import { userSchema } from '@/lib/schemas'
import { roleLabels, roles, type CreatedUser, type User } from '@/lib/types'
import { searchText } from '@/lib/utils'
import { Button } from '@/ui/button'
import { ConfirmAction } from '@/ui/confirm'
import { DialogShell } from '@/ui/dialog'
import { FormActions, FormError, SearchBox, SelectField, TextField, setFormError } from '@/ui/forms'
import { Avatar, Badge, PageHeader } from '@/ui/presentation'
import { Empty, ErrorPanel, Loading, Notice } from '@/ui/states'

function UserEditor({ user, close, saved }: { user?: User; close: () => void; saved: (created?: CreatedUser) => Promise<void> }) {
  const form = useForm({
    resolver: zodResolver(userSchema),
    defaultValues: { name: user?.name ?? '', email: user?.email ?? '', role: user?.role ?? 'ENSEIGNANT' },
  })
  const { errors, isSubmitting } = form.formState
  const submit = form.handleSubmit(async (values) => {
    try {
      if (user) {
        await api.updateUser(user.id, values)
        await saved()
      } else {
        const created = await api.createUser(values)
        await saved(created)
      }
      close()
    } catch (error) {
      setFormError(error, form.setError, ['name', 'email', 'role'])
    }
  })

  return <DialogShell title={user ? 'Modifier le compte' : 'Nouveau compte'}
    description={demoMode ? 'Gestion provisoire des comptes de démonstration.' : 'Créez ou mettez à jour un compte utilisateur.'}
    open pending={isSubmitting} onOpenChange={(open) => { if (!open) close() }}>
    <form className="form-stack" noValidate onSubmit={submit}>
      <TextField label="Nom complet" error={errors.name?.message} {...form.register('name')} />
      <TextField label="Adresse électronique" type="email" error={errors.email?.message} {...form.register('email')} />
      <SelectField label="Rôle" error={errors.role?.message} {...form.register('role')}>
        {roles.map((role) => <option key={role} value={role}>{roleLabels[role]}</option>)}
      </SelectField>
      <FormError>{errors.root?.message}</FormError>
      <FormActions cancel={close} pending={isSubmitting} action={user ? 'Enregistrer' : 'Créer le compte'} />
    </form>
  </DialogShell>
}

function TemporaryPasswordDialog({ created, close }: { created: CreatedUser; close: () => void }) {
  const [copied, setCopied] = useState(false)
  async function copyPassword() {
    if (!created.temporaryPassword) return
    try {
      await navigator.clipboard.writeText(created.temporaryPassword)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return <DialogShell open onOpenChange={(open) => { if (!open) close() }}
    title="Mot de passe temporaire généré"
    description={`Compte créé pour ${created.name} (${created.email}).`}>
    <Notice tone="success">Ce mot de passe temporaire n’est affiché qu’une seule fois. Communiquez-le de manière sécurisée à l’utilisateur pour sa première connexion.</Notice>
    <div className="form-stack">
      <div className="tool-row">
        <code className="mono" aria-label="Mot de passe temporaire">{created.temporaryPassword}</code>
        <Button type="button" variant="secondary" onClick={() => { void copyPassword() }}>
          {copied ? <><Check size={16} aria-hidden="true" /> Copié</> : <><Copy size={16} aria-hidden="true" /> Copier le mot de passe</>}
        </Button>
      </div>
      <footer className="dialog-actions">
        <Button type="button" onClick={close}>Fermer</Button>
      </footer>
    </div>
  </DialogShell>
}

export function UsersPage() {
  const auth = useAuth()
  const cache = useQueryClient()
  const result = useQuery({ queryKey: ['users'], queryFn: ({ signal }) => api.users(signal) })
  const [search, setSearch] = useState('')
  const [role, setRole] = useState('')
  const [editing, setEditing] = useState<User | 'new' | null>(null)
  const [createdSecret, setCreatedSecret] = useState<CreatedUser | null>(null)
  const [confirm, setConfirm] = useState<User | null>(null)
  const [notice, setNotice] = useState('')
  const shown = result.data?.filter((user) => (!role || user.role === role) &&
    searchText(user.name + ' ' + user.email).includes(searchText(search)))
  const saved = async (message: string) => { await refreshData(cache); setNotice(message) }

  return <>
    <PageHeader title="Utilisateurs" subtitle={demoMode ? 'Gérez les accès de la démonstration.' : 'Gérez les comptes et les rôles d’accès à CampusPrésence.'}
      action={<Button onClick={() => setEditing('new')}><Plus size={17} /> Nouveau compte</Button>} />
    {demoMode && <Notice>Fonction provisoire de démonstration. Les comptes ajoutés utilisent le mot de passe fictif des comptes de test.</Notice>}
    {notice && <Notice tone="success">{notice}</Notice>}
    <div className="tool-row">
      <SearchBox value={search} onChange={setSearch} placeholder="Rechercher un compte…" />
      <SelectField label="Rôle" value={role} onChange={(event) => setRole(event.target.value)}>
        <option value="">Tous les rôles</option>{roles.map((value) => <option key={value} value={value}>{roleLabels[value]}</option>)}
      </SelectField>
    </div>
    {result.isPending ? <Loading title="Chargement des comptes…" /> :
      result.isError ? <ErrorPanel error={result.error} retry={() => { void result.refetch() }} /> :
      !shown?.length ? <Empty title="Aucun compte correspondant" /> :
      <section className="panel table-wrap" aria-label={demoMode ? 'Comptes de démonstration' : 'Comptes utilisateurs'}>
        <table>
          <thead><tr><th scope="col">Compte</th><th scope="col">Rôle</th><th scope="col">État</th><th scope="col">Actions</th></tr></thead>
          <tbody>{shown.map((user) => <tr key={user.id}>
            <td><span className="person-link"><Avatar name={user.name} /><span><strong>{user.name}</strong><small>{user.email}</small></span></span></td>
            <td>{roleLabels[user.role]}</td><td><Badge tone={user.active ? 'green' : 'neutral'}>{user.active ? 'Actif' : 'Inactif'}</Badge></td>
            <td>{auth.user?.id === user.id ? <span className="muted">Compte courant</span> : <div className="action-row">
              <Button variant="ghost" size="icon" aria-label={'Modifier ' + user.name}
                onClick={() => setEditing(user)}><SquarePen size={17} /></Button>
              <Button variant="ghost" size="small" onClick={() => setConfirm(user)}>{user.active ? 'Désactiver' : 'Réactiver'}</Button>
            </div>}</td>
          </tr>)}</tbody>
        </table>
      </section>}
    {editing && <UserEditor user={editing === 'new' ? undefined : editing} close={() => setEditing(null)}
      saved={async (created) => {
        await saved('Compte enregistré.')
        if (created?.temporaryPassword) setCreatedSecret(created)
      }} />}
    {createdSecret && <TemporaryPasswordDialog created={createdSecret} close={() => setCreatedSecret(null)} />}
    {confirm && <ConfirmAction title={confirm.active ? 'Désactiver le compte' : 'Réactiver le compte'}
      description={confirm.name + (confirm.active ? ' ne pourra plus se connecter.' : ' pourra de nouveau se connecter.')}
      action={confirm.active ? 'Désactiver' : 'Réactiver'} danger={confirm.active} close={() => setConfirm(null)}
      run={async () => { await api.updateUser(confirm.id, { active: !confirm.active }); await saved('État du compte mis à jour.') }} />}
  </>
}
