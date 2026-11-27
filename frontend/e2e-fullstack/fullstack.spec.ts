import { expect, test, type BrowserContext, type Page } from '@playwright/test'

const apiUrl = process.env.E2E_API_BASE_URL?.trim() || ''
const adminEmail = process.env.E2E_ADMIN_EMAIL?.trim() || ''
const adminPassword = process.env.E2E_ADMIN_PASSWORD || ''

function assertIsolatedConfig() {
  if (!apiUrl || apiUrl.includes(':8080')) {
    throw new Error('Configuration E2E invalide : E2E_API_BASE_URL doit cibler le Backend isolé (ex: http://127.0.0.1:8081).')
  }
  if (!adminEmail || !adminPassword) {
    throw new Error('Variables obligatoires manquantes : E2E_ADMIN_EMAIL et E2E_ADMIN_PASSWORD doivent être fournies par le runner.')
  }
}

interface Telemetry {
  pageErrors: string[]
  unexpected5xx: string[]
}

function attachTelemetry(page: Page): Telemetry {
  const telemetry: Telemetry = { pageErrors: [], unexpected5xx: [] }
  page.on('pageerror', (err) => telemetry.pageErrors.push(err.message))
  page.on('response', (res) => {
    if (res.status() >= 500) {
      telemetry.unexpected5xx.push(`${res.status()} ${res.request().method()} ${res.url()}`)
    }
  })
  return telemetry
}

async function loginReal(page: Page, email: string, password: string) {
  await page.goto('/connexion')
  await expect(page.getByText('Comptes de démonstration')).toHaveCount(0)
  const swCount = await page.evaluate(async () => (await navigator.serviceWorker?.getRegistrations() ?? []).length)
  expect(swCount).toBe(0)
  await page.getByLabel('Adresse électronique').fill(email)
  await page.getByLabel('Mot de passe', { exact: true }).fill(password)
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Tableau de bord', exact: true })).toBeVisible()
}

async function apiJson<T>(context: BrowserContext, method: string, path: string, body?: unknown): Promise<{ status: number; data: T }> {
  const cookies = await context.cookies(apiUrl)
  let xsrf = cookies.find((c) => c.name === 'XSRF-TOKEN')?.value
  if (!xsrf && method !== 'GET') {
    const csrfRes = await context.request.get(`${apiUrl}/auth/csrf`)
    const csrfJson = await csrfRes.json() as { token: string }
    xsrf = csrfJson.token
  }
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (xsrf && method !== 'GET') headers['X-XSRF-TOKEN'] = decodeURIComponent(xsrf)
  const res = await context.request.fetch(`${apiUrl}${path}`, {
    method,
    headers,
    data: body === undefined ? undefined : JSON.stringify(body),
  })
  const data = res.status() === 204 ? (undefined as T) : (await res.json().catch(() => null)) as T
  return { status: res.status(), data }
}

test.describe('Full Stack PostgreSQL + Spring Boot + React (isolé)', () => {
  test.beforeAll(async ({ request }) => {
    assertIsolatedConfig()
    const health = await request.get(`${apiUrl}/actuator/health`)
    expect(health.status()).toBe(200)
    const body = await health.json() as { status: string }
    expect(body.status).toBe('UP')
  })

  test('scénario complet ADMIN -> ENSEIGNANT -> RESPONSABLE, concurrence 409, sécurité et statistiques 60%/30%/10%', async ({ browser }) => {
    assertIsolatedConfig()
    const runId = Date.now().toString(36)
    const todayIso = new Date().toLocaleDateString('en-CA')

    const teacherEmail = `prof.${runId}@campuspresence.local`
    const respEmail = `resp.${runId}@campuspresence.local`
    const teacherNewPwd = `ProfPass!${runId}26`
    const respNewPwd = `RespPass!${runId}26`

    let teacherTempPwd: string
    let respTempPwd: string
    let classId: string

    // 1. ADMIN (Desktop 1440x900 + Tablet 768x1024)
    await test.step('ADMIN : utilisateurs, classe, étudiants, inscriptions, tablette et accès interdit', async () => {
      const adminCtx = await browser.newContext({ viewport: { width: 1440, height: 900 } })
      try {
        const adminPage = await adminCtx.newPage()
        const telemetry = attachTelemetry(adminPage)
        await loginReal(adminPage, adminEmail, adminPassword)

        // Users: create ENSEIGNANT & RESPONSABLE, capture one-time temporaryPassword
        await adminPage.getByRole('link', { name: 'Utilisateurs', exact: true }).click()
        await adminPage.getByRole('button', { name: 'Nouveau compte' }).click()
        let dialog = adminPage.getByRole('dialog')
        await dialog.getByLabel('Nom complet').fill(`Prof ${runId}`)
        await dialog.getByLabel('Adresse électronique').fill(teacherEmail)
        await dialog.getByLabel('Rôle').selectOption('ENSEIGNANT')
        await dialog.getByRole('button', { name: 'Créer le compte' }).click()
        teacherTempPwd = (await adminPage.getByLabel('Mot de passe temporaire', { exact: true }).textContent())?.trim() ?? ''
        expect(teacherTempPwd.length).toBeGreaterThanOrEqual(8)
        await adminPage.getByRole('dialog').getByRole('button', { name: 'Fermer', exact: true }).filter({ hasText: /^Fermer$/ }).click()

        // Duplicate email check
        await adminPage.getByRole('button', { name: 'Nouveau compte' }).click()
        dialog = adminPage.getByRole('dialog')
        await dialog.getByLabel('Nom complet').fill('Doublon Email')
        await dialog.getByLabel('Adresse électronique').fill(teacherEmail)
        await dialog.getByRole('button', { name: 'Créer le compte' }).click()
        await expect(dialog.getByRole('alert')).toBeVisible()
        await dialog.getByRole('button', { name: 'Annuler' }).click()

        // Create RESPONSABLE
        await adminPage.getByRole('button', { name: 'Nouveau compte' }).click()
        dialog = adminPage.getByRole('dialog')
        await dialog.getByLabel('Nom complet').fill(`Resp ${runId}`)
        await dialog.getByLabel('Adresse électronique').fill(respEmail)
        await dialog.getByLabel('Rôle').selectOption('RESPONSABLE')
        await dialog.getByRole('button', { name: 'Créer le compte' }).click()
        respTempPwd = (await adminPage.getByLabel('Mot de passe temporaire', { exact: true }).textContent())?.trim() ?? ''
        expect(respTempPwd.length).toBeGreaterThanOrEqual(8)
        await adminPage.getByRole('dialog').getByRole('button', { name: 'Fermer', exact: true }).filter({ hasText: /^Fermer$/ }).click()

        // Last-ADMIN self-deactivation protection via direct HTTP
        const sessionRes = await apiJson<{ id: string }>(adminCtx, 'GET', '/auth/session')
        const selfDeactivate = await apiJson(adminCtx, 'PATCH', `/users/${sessionRes.data.id}`, { active: false })
        expect(selfDeactivate.status).toBe(409)

        // Classes: create & assign teacher
        await adminPage.getByRole('link', { name: 'Classes', exact: true }).click()
        await adminPage.getByRole('button', { name: 'Nouvelle classe' }).click()
        dialog = adminPage.getByRole('dialog')
        await dialog.getByLabel('Nom de la classe').fill(`L3-${runId}`)
        await dialog.getByLabel('Niveau').fill('3e année')
        await dialog.getByLabel('Filière').fill('Informatique')
        await dialog.getByLabel('Enseignant affecté').selectOption({ label: `Prof ${runId}` })
        await dialog.getByRole('button', { name: 'Créer la classe' }).click()
        await expect(adminPage.getByRole('heading', { name: `L3-${runId}` })).toBeVisible()

        // Students: create 5 for statistics + 1 extra for duplicate/end-enrollment checks
        await adminPage.getByRole('link', { name: 'Étudiants', exact: true }).click()
        for (let i = 1; i <= 6; i++) {
          await adminPage.getByRole('button', { name: 'Nouvel étudiant' }).click()
          dialog = adminPage.getByRole('dialog')
          await dialog.getByLabel('Numéro d’inscription').fill(`MAT-${runId}-${i}`)
          await dialog.getByLabel('Prénom', { exact: true }).fill(`Etu${i}`)
          await dialog.getByLabel('Nom', { exact: true }).fill(`Test${runId}`)
          await dialog.getByRole('button', { name: 'Ajouter l’étudiant' }).click()
          await expect(adminPage.getByText('Étudiant ajouté.')).toBeVisible()
        }

        // Duplicate matricule check
        await adminPage.getByRole('button', { name: 'Nouvel étudiant' }).click()
        dialog = adminPage.getByRole('dialog')
        await dialog.getByLabel('Numéro d’inscription').fill(`MAT-${runId}-1`)
        await dialog.getByLabel('Prénom', { exact: true }).fill('Dup')
        await dialog.getByLabel('Nom', { exact: true }).fill('Test')
        await dialog.getByRole('button', { name: 'Ajouter l’étudiant' }).click()
        await expect(dialog.getByRole('alert')).toBeVisible()
        await dialog.getByRole('button', { name: 'Annuler' }).click()

        // Enroll Etu1..Etu5 + end-enrollment on Etu6
        await adminPage.getByRole('link', { name: 'Classes', exact: true }).click()
        await adminPage.getByRole('heading', { name: `L3-${runId}` }).getByRole('link').click()
        classId = adminPage.url().split('/classes/')[1].split('?')[0]

        for (let i = 1; i <= 6; i++) {
          await adminPage.getByRole('button', { name: 'Inscrire un étudiant' }).click()
          dialog = adminPage.getByRole('dialog')
          await dialog.getByLabel('Étudiant', { exact: true }).selectOption({ label: `Etu${i} Test${runId} · MAT-${runId}-${i}` })
          await dialog.getByLabel('Date d’inscription').fill(todayIso)
          await dialog.getByRole('button', { name: 'Inscrire', exact: true }).click()
          await expect(adminPage.getByText('Inscription enregistrée.')).toBeVisible()
        }

        const row6 = adminPage.getByRole('row').filter({ hasText: `MAT-${runId}-6` })
        await row6.getByRole('button', { name: /Terminer l’inscription/ }).click()
        await adminPage.getByRole('dialog').getByRole('button', { name: 'Terminer l’inscription' }).click()
        await expect(row6).toContainText('Terminée')

        // Tablet viewport check (768px <= 790px mobile breakpoint -> sidebar collapses)
        await adminPage.setViewportSize({ width: 768, height: 1024 })
        await adminPage.reload()
        await expect(adminPage.getByText('5 étudiant(s) actif(s) inscrit(s)')).toBeVisible()

        // Forbidden route for ADMIN
        await adminPage.goto('/statistiques')
        await expect(adminPage.getByText('Cette page n’est pas disponible dans votre espace.')).toBeVisible()

        // Open mobile/tablet sidebar before clicking logout
        await adminPage.getByRole('button', { name: 'Ouvrir le menu' }).click()
        await adminPage.getByRole('button', { name: 'Se déconnecter' }).click()
        await expect(adminPage.getByRole('heading', { name: 'Connexion à votre espace' })).toBeVisible()
        expect(telemetry.pageErrors).toEqual([])
        expect(telemetry.unexpected5xx).toEqual([])
      } finally {
        await adminCtx.close()
      }
    })

    // 2. ENSEIGNANT (Laptop 1280x800): password change, 2 sessions (6P, 3A, 1L), partial save, 409 conflict, close
    await test.step('ENSEIGNANT : mot de passe, 2 séances (6P/3A/1L), sauvegarde partielle, conflit 409 et clôture', async () => {
      const teacherCtx = await browser.newContext({ viewport: { width: 1280, height: 800 } })
      try {
        const teacherPage = await teacherCtx.newPage()
        const telemetry = attachTelemetry(teacherPage)
        await loginReal(teacherPage, teacherEmail, teacherTempPwd)

        await teacherPage.getByRole('button', { name: 'Mon profil' }).click()
        let dialog = teacherPage.getByRole('dialog')
        await expect(dialog.getByLabel('Mot de passe actuel')).toBeVisible()
        await dialog.getByLabel('Mot de passe actuel').fill(teacherTempPwd)
        await dialog.getByLabel('Nouveau mot de passe').fill(teacherNewPwd)
        await dialog.getByLabel('Confirmation').fill(teacherNewPwd)
        await dialog.getByRole('button', { name: 'Modifier le mot de passe' }).click()
        await expect(dialog.getByText('Le mot de passe a été modifié.')).toBeVisible()
        await dialog.locator('button[aria-label="Fermer"]').click()

        // Verify old password rejected & new password works
        await teacherPage.getByRole('button', { name: 'Se déconnecter' }).click()
        await teacherPage.getByLabel('Adresse électronique').fill(teacherEmail)
        await teacherPage.getByLabel('Mot de passe', { exact: true }).fill(teacherTempPwd)
        await teacherPage.getByRole('button', { name: 'Se connecter', exact: true }).click()
        await expect(teacherPage.getByRole('alert')).toBeVisible()
        await loginReal(teacherPage, teacherEmail, teacherNewPwd)

        await teacherPage.getByRole('link', { name: 'Mes classes', exact: true }).click()
        await teacherPage.getByRole('heading', { name: `L3-${runId}` }).getByRole('link').click()

        // Session 1: 3 PRESENT, 2 ABSENT (with partial save + reload + 409 conflict + close)
        await teacherPage.getByRole('button', { name: 'Séances', exact: true }).click()
        await teacherPage.getByRole('button', { name: 'Nouvelle séance' }).click()
        dialog = teacherPage.getByRole('dialog')
        await dialog.getByLabel('Matière').fill(`Architecture-${runId}`)
        await dialog.getByLabel('Date').fill(todayIso)
        await dialog.getByLabel('Début').fill('08:00')
        await dialog.getByLabel('Fin').fill('10:00')
        await dialog.getByRole('button', { name: 'Créer la séance' }).click()
        await expect(teacherPage.getByRole('heading', { name: `Architecture-${runId}` })).toBeVisible()
        const session1Id = teacherPage.url().split('/seances/')[1]

        await teacherPage.getByRole('button', { name: 'Ouvrir la séance' }).click()
        await teacherPage.getByRole('dialog').getByRole('button', { name: 'Ouvrir' }).click()
        await expect(teacherPage.getByText('Séance ouverte.')).toBeVisible()

        // Partial save: Etu1..Etu3 = PRESENT
        for (let i = 1; i <= 3; i++) {
          await teacherPage.getByRole('group', { name: `Statut de Etu${i} Test${runId}` })
            .getByRole('button', { name: 'Présent', exact: true }).click()
        }
        await teacherPage.getByRole('button', { name: 'Enregistrer les présences' }).click()
        await expect(teacherPage.getByText('Présences enregistrées.')).toBeVisible()

        // Incomplete close refused (button disabled + HTTP 409)
        await expect(teacherPage.getByRole('button', { name: 'Clôturer la séance' })).toBeDisabled()
        const incompleteClose = await apiJson(teacherCtx, 'POST', `/sessions/${session1Id}/transition`, { action: 'close' })
        expect(incompleteClose.status).toBe(409)

        // Reload & verify persistence
        await teacherPage.reload()
        for (let i = 1; i <= 3; i++) {
          await expect(teacherPage.getByRole('group', { name: `Statut de Etu${i} Test${runId}` })
            .getByRole('button', { name: 'Présent', exact: true })).toHaveAttribute('aria-pressed', 'true')
        }

        // Stale revision 409 conflict: bump revision via direct HTTP then save stale UI
        const sheetRes = await apiJson<{ revision: number; rows: Array<{ student: { id: string; registration: string } }> }>(
          teacherCtx, 'GET', `/sessions/${session1Id}/attendance`,
        )
        const stu4Id = sheetRes.data.rows.find((r) => r.student.registration === `MAT-${runId}-4`)!.student.id
        const concurrentWrite = await apiJson(teacherCtx, 'PUT', `/sessions/${session1Id}/attendance`, {
          revision: sheetRes.data.revision,
          rows: [{ studentId: stu4Id, status: 'ABSENT' }],
        })
        expect(concurrentWrite.status).toBe(200)

        await teacherPage.getByRole('group', { name: `Statut de Etu5 Test${runId}` })
          .getByRole('button', { name: 'Absent', exact: true }).click()
        await teacherPage.getByRole('button', { name: 'Enregistrer les présences' }).click()
        await expect(teacherPage.getByRole('button', { name: 'Recharger la feuille' })).toBeVisible()
        await teacherPage.getByRole('button', { name: 'Recharger la feuille' }).click()
        await teacherPage.getByRole('dialog').getByRole('button', { name: 'Recharger' }).click()

        // Complete remaining Etu5 = ABSENT and close Session 1
        await teacherPage.getByRole('group', { name: `Statut de Etu5 Test${runId}` })
          .getByRole('button', { name: 'Absent', exact: true }).click()
        await teacherPage.getByRole('button', { name: 'Enregistrer les présences' }).click()
        await expect(teacherPage.getByText('Présences enregistrées.')).toBeVisible()
        await teacherPage.getByRole('button', { name: 'Clôturer la séance' }).click()
        await teacherPage.getByRole('dialog').getByRole('button', { name: 'Clôturer' }).click()
        await expect(teacherPage.getByText('Séance clôturée — Lecture seule')).toBeVisible()

        // Session 2: 3 PRESENT, 1 ABSENT, 1 RETARD -> close
        await teacherPage.goto(`/classes/${classId}?vue=seances`)
        await teacherPage.getByRole('button', { name: 'Nouvelle séance' }).click()
        dialog = teacherPage.getByRole('dialog')
        await dialog.getByLabel('Matière').fill(`BDD-${runId}`)
        await dialog.getByLabel('Date').fill(todayIso)
        await dialog.getByLabel('Début').fill('10:30')
        await dialog.getByLabel('Fin').fill('12:00')
        await dialog.getByRole('button', { name: 'Créer la séance' }).click()
        await expect(teacherPage.getByRole('heading', { name: `BDD-${runId}` })).toBeVisible()

        await teacherPage.getByRole('button', { name: 'Ouvrir la séance' }).click()
        await teacherPage.getByRole('dialog').getByRole('button', { name: 'Ouvrir' }).click()
        await expect(teacherPage.getByText('Séance ouverte.')).toBeVisible()

        for (let i = 1; i <= 3; i++) {
          await teacherPage.getByRole('group', { name: `Statut de Etu${i} Test${runId}` })
            .getByRole('button', { name: 'Présent', exact: true }).click()
        }
        await teacherPage.getByRole('group', { name: `Statut de Etu4 Test${runId}` })
          .getByRole('button', { name: 'Absent', exact: true }).click()
        await teacherPage.getByRole('group', { name: `Statut de Etu5 Test${runId}` })
          .getByRole('button', { name: 'Retard', exact: true }).click()
        await teacherPage.getByRole('button', { name: 'Enregistrer les présences' }).click()
        await expect(teacherPage.getByText('Présences enregistrées.')).toBeVisible()
        await teacherPage.getByRole('button', { name: 'Clôturer la séance' }).click()
        await teacherPage.getByRole('dialog').getByRole('button', { name: 'Clôturer' }).click()
        await expect(teacherPage.getByText('Séance clôturée — Lecture seule')).toBeVisible()

        await teacherPage.getByRole('button', { name: 'Se déconnecter' }).click()
        expect(telemetry.pageErrors).toEqual([])
        expect(telemetry.unexpected5xx).toEqual([])
      } finally {
        await teacherCtx.close()
      }
    })

    // 3. RESPONSABLE (Mobile 390x844): 60% / 30% / 10% statistics, at-risk, history, forbidden routes
    await test.step('RESPONSABLE : statistiques 60%/30%/10%, historique, mobile 390x844 et accès interdit', async () => {
      const respCtx = await browser.newContext({ viewport: { width: 390, height: 844 } })
      try {
        const respPage = await respCtx.newPage()
        const telemetry = attachTelemetry(respPage)
        await loginReal(respPage, respEmail, respTempPwd)

        await respPage.getByRole('button', { name: 'Mon profil' }).click()
        const dialog = respPage.getByRole('dialog')
        await expect(dialog.getByLabel('Mot de passe actuel')).toBeVisible()
        await dialog.getByLabel('Mot de passe actuel').fill(respTempPwd)
        await dialog.getByLabel('Nouveau mot de passe').fill(respNewPwd)
        await dialog.getByLabel('Confirmation').fill(respNewPwd)
        await dialog.getByRole('button', { name: 'Modifier le mot de passe' }).click()
        await expect(dialog.getByText('Le mot de passe a été modifié.')).toBeVisible()
        await dialog.locator('button[aria-label="Fermer"]').click()

        await respPage.getByRole('button', { name: 'Ouvrir le menu' }).click()
        await respPage.getByRole('link', { name: 'Statistiques', exact: true }).click()
        await expect(respPage.getByRole('heading', { name: 'Statistiques', exact: true })).toBeVisible()

        // Filter by L3-${runId}
        await respPage.getByLabel('Classe', { exact: true }).selectOption(classId)
        await expect(respPage.getByText('Seuil d’alerte d’absentéisme : 20 %.')).toBeVisible()
        await expect(respPage.getByText('6 présences sur 10 observations')).toBeVisible()
        await expect(respPage.getByText('60 %')).toBeVisible()
        await expect(respPage.getByText(/30 %/)).toBeVisible()

        // Cross-check exact API statistics JSON (6P, 3A, 1L -> 60% / 30% / 10%)
        const statsRes = await apiJson<{
          totals: { sessions: number; observations: number; present: number; absent: number; late: number; attendanceRate: number; absenceRate: number }
          alertThreshold: number
        }>(respCtx, 'GET', `/statistics?classId=${encodeURIComponent(classId)}`)
        expect(statsRes.status).toBe(200)
        expect(statsRes.data.totals.sessions).toBe(2)
        expect(statsRes.data.totals.observations).toBe(10)
        expect(statsRes.data.totals.present).toBe(6)
        expect(statsRes.data.totals.absent).toBe(3)
        expect(statsRes.data.totals.late).toBe(1)
        expect(statsRes.data.totals.attendanceRate).toBe(60)
        expect(statsRes.data.totals.absenceRate).toBe(30)
        expect(statsRes.data.alertThreshold).toBe(20)

        // Mobile overflow check
        const overflow = await respPage.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)
        expect(overflow).toBe(false)

        // Student history check (Etu5: 1 ABSENT, 1 RETARD -> 0 présences sur 2 observations)
        await respPage.getByRole('link', { name: new RegExp(`Etu5 Test${runId}`) }).click()
        await expect(respPage.getByRole('heading', { name: `Etu5 Test${runId}` })).toBeVisible()
        await expect(respPage.getByText('0 présences sur 2 observations')).toBeVisible()

        // Forbidden route check for RESPONSABLE
        await respPage.goto('/utilisateurs')
        await expect(respPage.getByText('Cette page n’est pas disponible dans votre espace.')).toBeVisible()

        await respPage.getByRole('button', { name: 'Ouvrir le menu' }).click()
        await respPage.getByRole('button', { name: 'Se déconnecter' }).click()
        await expect(respPage.getByRole('heading', { name: 'Connexion à votre espace' })).toBeVisible()
        expect(telemetry.pageErrors).toEqual([])
        expect(telemetry.unexpected5xx).toEqual([])
      } finally {
        await respCtx.close()
      }
    })
  })
})
