// Estrutura do painel (telas 02 e 03 do Figma): menu lateral de 256 px no desktop, gaveta no
// celular, barra superior de 64 px com título e seletor de unidade.
import type { ReactNode } from 'react'
import { LogOut, Menu, Scissors } from 'lucide-react'
import { Link, NavLink } from 'react-router'
import { Button } from '@/components/ui/button'
import { Selecao } from '@/components/ui/selecao'
import { Sheet, SheetContent, SheetDescription, SheetTitle } from '@/components/ui/sheet'
import { cn } from '@/lib/utils'
import type { LayoutVM } from '../useLayoutVM'

const textos = {
  marca: 'BladeFlow',
  gestao: 'Gestão',
  todasAsUnidades: 'Todas as unidades',
  unidade: 'Unidade',
  abrirMenu: 'Abrir menu',
  menu: 'Menu',
  menuDescricao: 'Navegação do painel',
  sair: 'Sair',
  conta: 'Minha conta',
}

function MenuLateral({ vm, aoNavegar }: { vm: LayoutVM; aoNavegar?: () => void }) {
  const principais = vm.itens.filter((i) => i.secao === 'principal')
  const gestao = vm.itens.filter((i) => i.secao === 'gestao')
  const item = (i: (typeof vm.itens)[number]) => (
    <li key={i.caminho}>
      <NavLink
        to={vm.destino(i.caminho)}
        onClick={aoNavegar}
        className={({ isActive }) =>
          cn(
            'flex h-9 items-center gap-3 rounded-md px-3 text-sm text-foreground hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
            isActive ? 'bg-muted font-semibold' : 'font-normal',
          )
        }
      >
        {({ isActive }) => (
          <>
            <i.icone
              className={cn('size-4', isActive ? 'text-foreground' : 'text-muted-foreground')}
              aria-hidden
            />
            {i.rotulo}
            {i.contador != null && (
              <>
                <span
                  aria-hidden
                  className="ml-auto rounded-full bg-primary-subtle px-1.5 text-xs font-medium text-primary"
                >
                  {i.contador}
                </span>
                <span className="sr-only">{`, ${i.contador} ${i.contador === 1 ? 'pendente' : 'pendentes'}`}</span>
              </>
            )}
          </>
        )}
      </NavLink>
    </li>
  )
  return (
    <div className="flex h-full flex-col gap-6 bg-sidebar px-3 py-4">
      <div className="flex items-center gap-2.5 px-2">
        <span className="flex size-7 items-center justify-center rounded-md bg-primary text-primary-foreground">
          <Scissors className="size-4" aria-hidden />
        </span>
        <span className="text-base font-semibold">{textos.marca}</span>
      </div>
      <nav aria-label={textos.menu} className="flex flex-1 flex-col gap-6 overflow-y-auto">
        <ul className="flex flex-col gap-1">{principais.map(item)}</ul>
        {gestao.length > 0 && (
          <div className="flex flex-col gap-2">
            <p className="px-3 text-xs font-medium text-muted-foreground uppercase">
              {textos.gestao}
            </p>
            <ul className="flex flex-col gap-1">{gestao.map(item)}</ul>
          </div>
        )}
      </nav>
      <div className="flex items-center gap-3 border-t border-border px-2 pt-4">
        <span
          aria-hidden
          className="flex size-9 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-medium"
        >
          {vm.iniciais}
        </span>
        <Link
          to="/conta"
          onClick={aoNavegar}
          className="flex min-w-0 flex-1 flex-col rounded-sm focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
          aria-label={`${textos.conta}: ${vm.nome}`}
        >
          <span className="truncate text-sm font-medium">{vm.nome}</span>
          <span className="truncate text-xs text-muted-foreground">{vm.perfis}</span>
        </Link>
        <Button
          variant="ghost"
          size="icon-sm"
          aria-label={textos.sair}
          title={textos.sair}
          disabled={vm.saindo}
          onClick={vm.sair}
        >
          <LogOut aria-hidden />
        </Button>
      </div>
    </div>
  )
}

function SeletorDeUnidade({ vm, className }: { vm: LayoutVM; className?: string }) {
  return (
    <Selecao
      aria-label={textos.unidade}
      className={className}
      value={vm.unidadeId}
      onChange={(e) => vm.selecionarUnidade(e.target.value)}
    >
      <option value="">{textos.todasAsUnidades}</option>
      {vm.unidades.map((u) => (
        <option key={u.id} value={u.id}>
          {u.nome}
        </option>
      ))}
    </Selecao>
  )
}

export function LayoutDoPainel({ vm, children }: { vm: LayoutVM; children: ReactNode }) {
  return (
    <div
      className={cn(
        'bg-background',
        vm.telaCheia ? 'flex h-dvh overflow-hidden' : 'flex min-h-dvh',
      )}
    >
      <aside className="sticky top-0 hidden h-dvh w-64 shrink-0 border-r border-border lg:block">
        <MenuLateral vm={vm} />
      </aside>

      <Sheet open={vm.gavetaAberta} onOpenChange={vm.setGavetaAberta}>
        <SheetContent side="left" showCloseButton={false} className="lg:hidden">
          <SheetTitle className="sr-only">{textos.menu}</SheetTitle>
          <SheetDescription className="sr-only">{textos.menuDescricao}</SheetDescription>
          <MenuLateral vm={vm} aoNavegar={() => vm.setGavetaAberta(false)} />
        </SheetContent>
      </Sheet>

      <div
        className={cn(
          vm.telaCheia ? 'flex min-h-0 min-w-0 flex-1 flex-col' : 'flex min-w-0 flex-1 flex-col',
        )}
      >
        <header className="flex flex-wrap items-center gap-3 border-b border-border px-4 py-3 lg:h-16 lg:px-6 lg:py-0">
          <Button
            variant="ghost"
            size="icon-sm"
            className="lg:hidden"
            aria-label={textos.abrirMenu}
            onClick={() => vm.setGavetaAberta(true)}
          >
            <Menu className="size-5" aria-hidden />
          </Button>
          <h1 className="min-w-0 flex-1 truncate text-xl font-semibold">{vm.titulo}</h1>
          {vm.mostraUnidade && <SeletorDeUnidade vm={vm} className="w-full sm:w-52" />}
        </header>
        <main
          className={cn(
            vm.telaCheia
              ? 'flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden p-4 lg:p-6'
              : 'min-w-0 flex-1 p-4 lg:p-6',
          )}
        >
          {children}
        </main>
      </div>
    </div>
  )
}
