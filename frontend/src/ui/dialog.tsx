import { useRef, type ReactNode } from 'react'
import * as Dialog from '@radix-ui/react-dialog'
import { X } from 'lucide-react'
import { Button } from './button'

interface DialogShellProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  title: string
  description: string
  children: ReactNode
  pending?: boolean
}

export function DialogShell({ open, onOpenChange, title, description, children, pending }: DialogShellProps) {
  const opener = useRef<HTMLElement>(null)
  return <Dialog.Root open={open} onOpenChange={(next) => { if (next || !pending) onOpenChange(next) }}>
    <Dialog.Portal>
      <Dialog.Overlay className="dialog-overlay" />
      <Dialog.Content className="dialog-content" onEscapeKeyDown={(event) => { if (pending) event.preventDefault() }}
        onOpenAutoFocus={() => { opener.current = document.activeElement instanceof HTMLElement ? document.activeElement : null }}
        onCloseAutoFocus={(event) => {
          const target = opener.current?.isConnected ? opener.current : document.getElementById('contenu')
          if (target) {
            event.preventDefault()
            target.focus({ preventScroll: true })
          }
        }}>
        <header className="dialog-header">
          <div>
            <Dialog.Title className="dialog-title">{title}</Dialog.Title>
            <Dialog.Description className="dialog-description">{description}</Dialog.Description>
          </div>
          <Dialog.Close asChild>
            <Button aria-label="Fermer" variant="ghost" size="icon" disabled={pending}><X size={19} /></Button>
          </Dialog.Close>
        </header>
        {children}
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>
}
