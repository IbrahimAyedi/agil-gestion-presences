import { useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowRight, ChartNoAxesCombined, Eye, EyeOff, GraduationCap, LoaderCircle, ShieldCheck } from 'lucide-react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '@/app/auth'
import { demoMode } from '@/lib/config'
import { loginSchema } from '@/lib/schemas'
import { roleLabels } from '@/lib/types'
import { demoAccounts, demoPassword } from '@/mocks/demo-accounts'
import { Button } from '@/ui/button'
import { BrandLogo } from '@/ui/BrandLogo'
import { FormError, TextField, setFormError } from '@/ui/forms'
import { Notice } from '@/ui/states'

function safePath(value: unknown) {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//') && !value.startsWith('/connexion') ? value : '/'
}

const roleIcons = { ADMIN: ShieldCheck, ENSEIGNANT: GraduationCap, RESPONSABLE: ChartNoAxesCombined }

export function Login() {
  const auth = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const target = safePath(location.state?.from)
  const form = useForm({ resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' } })
  const { errors, isSubmitting } = form.formState
  const email = useWatch({ control: form.control, name: 'email' })
  const [showPassword, setShowPassword] = useState(false)
  const submitting = useRef(false)
  if (auth.user) return <Navigate to={target} replace />

  const submit = form.handleSubmit(async (values) => {
    if (submitting.current) return
    submitting.current = true
    try {
      await auth.signIn(values.email, values.password)
      void navigate(target, { replace: true })
    } catch (error) {
      setFormError(error, form.setError, ['email', 'password'])
    } finally {
      submitting.current = false
    }
  })

  return <main className="login-layout">
    <aside className="login-art" aria-label="CampusPrésence">
      <div className="login-art-brand"><BrandLogo variant="light" /><p>Gestion des présences étudiantes</p></div>
      <div className="login-art-content">
        <span className="login-accent" aria-hidden="true" />
        <h2>La présence,<br />en toute simplicité.</h2>
        <p>Les feuilles de présence et le suivi pédagogique dans un même espace.</p>
      </div>
      {demoMode && <span className="login-demo-tag">Démonstration · données synthétiques</span>}
    </aside>
    <section className="login-main" aria-labelledby="login-title">
      <div className="login-brand"><BrandLogo /></div>
      <div className="login-form-wrap">
        <h1 id="login-title">Connexion à votre espace</h1>
        <p className="muted">Saisissez vos identifiants pour accéder à CampusPrésence.</p>
        {auth.expired && <Notice>Votre session a expiré. Reconnectez-vous pour continuer.</Notice>}
        <form noValidate onSubmit={submit} className="form-stack">
          <TextField label="Adresse électronique" type="email" autoComplete="username"
            placeholder="nom@institut.example" error={errors.email?.message} {...form.register('email')} />
          <TextField id="login-password" label="Mot de passe" type={showPassword ? 'text' : 'password'} autoComplete="current-password"
            autoCapitalize="none" autoCorrect="off" spellCheck={false}
            error={errors.password?.message} {...form.register('password')}
            endAction={<Button variant="ghost" size="icon" className="password-toggle" aria-controls="login-password"
              aria-label={showPassword ? 'Masquer le mot de passe' : 'Afficher le mot de passe'}
              onClick={() => setShowPassword(!showPassword)}>{showPassword ? <EyeOff size={18} /> : <Eye size={18} />}</Button>} />
          <FormError>{errors.root?.message}</FormError>
          <Button type="submit" disabled={isSubmitting || auth.isPending}>
            {isSubmitting ? <><LoaderCircle className="spinner button-spinner" size={17} aria-hidden="true" /> Connexion…</>
              : <>Se connecter <ArrowRight size={17} aria-hidden="true" /></>}
          </Button>
        </form>
        {demoMode && <div className="demo-choices">
          <h2>Comptes de démonstration</h2>
          <p>Choisissez un rôle pour préremplir le formulaire.</p>
          <div className="demo-buttons">
            {demoAccounts.map((account) => {
              const Icon = roleIcons[account.role]
              return <Button key={account.id} variant="secondary" disabled={isSubmitting} aria-pressed={email === account.email}
                onClick={() => { setShowPassword(false); form.reset({ email: account.email, password: demoPassword }) }}>
                <Icon size={18} aria-hidden="true" />{roleLabels[account.role]}
              </Button>
            })}
          </div>
        </div>}
      </div>
      <p className="login-footer">AGIL · Conception Agile des solutions d’entreprise · 2026–2027</p>
    </section>
  </main>
}
