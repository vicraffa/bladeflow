// Moldura das telas de acesso (tela 01 do Figma): marca e destaque à esquerda em --sidebar,
// formulário à direita. No celular, só a marca no topo e o formulário.
import type { ReactNode } from 'react'
import { Scissors } from 'lucide-react'
import { textos } from '../textos'

export function Marca() {
  return (
    <div className="flex items-center gap-2.5">
      <span className="flex size-9 items-center justify-center rounded-md bg-primary text-primary-foreground">
        <Scissors className="size-5" aria-hidden />
      </span>
      <span className="text-xl font-semibold">{textos.marca}</span>
    </div>
  )
}

export function LayoutDeAcesso({ children }: { children: ReactNode }) {
  return (
    <div className="grid min-h-dvh bg-background lg:grid-cols-[minmax(0,784fr)_minmax(0,656fr)]">
      <aside className="hidden flex-col justify-between bg-sidebar p-16 lg:flex">
        <Marca />
        <div className="flex max-w-md flex-col gap-4">
          <p className="text-2xl font-semibold">{textos.login.destaque}</p>
          <p className="text-base text-muted-foreground">{textos.login.destaqueApoio}</p>
        </div>
        <p className="text-xs text-muted-foreground">{textos.login.rodapeMarca}</p>
      </aside>
      <main className="flex flex-col gap-10 px-4 py-8 lg:items-center lg:justify-center lg:py-16">
        <div className="lg:hidden">
          <Marca />
        </div>
        <div className="w-full max-w-[360px]">{children}</div>
      </main>
    </div>
  )
}
