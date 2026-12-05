// Gerado pela CLI do shadcn/ui (4.23.1) e ajustado: só tema claro na v1 (sem next-themes),
// toast de 380 px no canto inferior direito, raio 12 e sombra de toast (design.md).
import { CircleCheck, Info, Loader2, TriangleAlert } from 'lucide-react'
import { Toaster as Sonner, type ToasterProps } from 'sonner'

const Toaster = (props: ToasterProps) => {
  return (
    <Sonner
      theme="light"
      position="bottom-right"
      // No celular, acima dos botões flutuantes da agenda (44 px + 16 px de margem).
      mobileOffset={{ bottom: 76 }}
      closeButton
      className="toaster group"
      icons={{
        success: <CircleCheck className="size-4 text-status-concluido-texto" />,
        info: <Info className="size-4 text-muted-foreground" />,
        warning: <TriangleAlert className="size-4 text-status-nao-atualizado-texto" />,
        error: <TriangleAlert className="size-4 text-destructive" />,
        loading: <Loader2 className="size-4 animate-spin" />,
      }}
      toastOptions={{
        classNames: {
          toast: 'rounded-lg! shadow-toast! border-border! w-(--width-toast)!',
          title: 'text-sm font-semibold text-foreground',
          description: 'text-xs text-muted-foreground!',
        },
      }}
      style={
        {
          '--normal-bg': 'var(--card)',
          '--normal-text': 'var(--foreground)',
          '--normal-border': 'var(--border)',
          '--border-radius': '12px',
          '--width': '380px',
        } as React.CSSProperties
      }
      {...props}
    />
  )
}

export { Toaster }
