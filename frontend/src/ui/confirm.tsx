import { useRef, useState } from 'react'
import { Button } from './button'
import { DialogShell } from './dialog'
import { Notice } from './states'

export function ConfirmAction({ title, description, action, danger, run, close }: {
  title: string; description: string; action: string; danger?: boolean
  run: () => Promise<unknown>; close: () => void
}) {
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const writing = useRef(false)

  async function confirm() {
    if (writing.current) return
    writing.current = true
    setPending(true)
    setError('')
    try {
      await run()
      close()
    } catch (error) {
      setError(error instanceof Error ? error.message : 'L’opération a échoué.')
      setPending(false)
    } finally {
      writing.current = false
    }
  }

  return <DialogShell title={title} description={description} open pending={pending}
    onOpenChange={(open) => { if (!open) close() }}>
    {error && <Notice tone="error">{error}</Notice>}
    <footer className="dialog-actions">
      <Button variant="secondary" onClick={close} disabled={pending}>Annuler</Button>
      <Button variant={danger ? 'danger' : 'default'} onClick={() => { void confirm() }} disabled={pending}>
        {pending ? 'Enregistrement…' : action}
      </Button>
    </footer>
  </DialogShell>
}
