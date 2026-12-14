// Conta (`/conta`), só apresentação: dados só leitura, troca de senha e sair.
import { LogOut } from 'lucide-react'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Skeleton } from '@/components/ui/skeleton'
import { textos as t } from '../textos'
import type { ContaVM, TrocaDeSenhaVM } from '../viewmodels/conta'

function Bloco({
  titulo,
  ajuda,
  children,
}: {
  titulo: string
  ajuda?: string
  children: ReactNode
}) {
  return (
    <section
      aria-label={titulo}
      className="flex flex-col gap-4 rounded-lg border border-border bg-card p-5"
    >
      <div className="flex flex-col gap-1">
        <h2 className="text-base font-semibold">{titulo}</h2>
        {ajuda && <p className="text-sm text-muted-foreground">{ajuda}</p>}
      </div>
      {children}
    </section>
  )
}

function Dado({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-1 sm:flex-row sm:gap-4">
      <dt className="text-sm text-muted-foreground sm:w-28 sm:shrink-0">{rotulo}</dt>
      <dd className="min-w-0 text-sm font-medium break-words">{children}</dd>
    </div>
  )
}

export function DadosDaConta({ vm }: { vm: ContaVM }) {
  return (
    <Bloco titulo={t.secaoDados} ajuda={t.dadosAjuda}>
      {vm.carregando ? (
        <div className="flex flex-col gap-2" aria-busy="true">
          <Skeleton className="h-5 w-64 max-w-full" />
          <Skeleton className="h-5 w-48 max-w-full" />
        </div>
      ) : vm.erro || !vm.dados ? (
        <div className="flex flex-col items-start gap-3">
          <p className="text-sm text-muted-foreground">{t.erroAoCarregar}</p>
          <Button variant="outline" onClick={vm.tentarDeNovo}>
            {t.tentarDeNovo}
          </Button>
        </div>
      ) : (
        <dl className="flex flex-col gap-3">
          <Dado rotulo={t.nome}>{vm.dados.nome}</Dado>
          <Dado rotulo={t.telefone}>{vm.dados.telefone}</Dado>
          <Dado rotulo={t.perfis}>
            <span className="flex flex-wrap gap-1">
              {vm.dados.perfis.map((p) => (
                <span key={p} className="rounded-md bg-muted px-2 py-0.5 text-xs font-medium">
                  {p}
                </span>
              ))}
            </span>
          </Dado>
        </dl>
      )}
    </Bloco>
  )
}

export function TrocaDeSenha({ vm }: { vm: TrocaDeSenhaVM }) {
  const erros = vm.form.formState.errors
  const tipo = vm.mostrarSenhas ? 'text' : 'password'
  return (
    <Bloco titulo={t.secaoSenha} ajuda={t.senhaAjuda}>
      <form onSubmit={vm.salvar} noValidate className="flex flex-col gap-5">
        <Campo id="senhaAtual" rotulo={t.senhaAtual} erro={erros.senhaAtual?.message}>
          <Input type={tipo} autoComplete="current-password" {...vm.form.register('senhaAtual')} />
        </Campo>
        <Campo
          id="novaSenha"
          rotulo={t.novaSenha}
          ajuda={t.novaSenhaAjuda}
          erro={erros.novaSenha?.message}
        >
          <Input type={tipo} autoComplete="new-password" {...vm.form.register('novaSenha')} />
        </Campo>
        <Campo id="confirmacao" rotulo={t.confirmacao} erro={erros.confirmacao?.message}>
          <Input type={tipo} autoComplete="new-password" {...vm.form.register('confirmacao')} />
        </Campo>
        <div className="flex items-center gap-2">
          <Checkbox
            id="mostrarSenhas"
            checked={vm.mostrarSenhas}
            onCheckedChange={(v) => vm.setMostrarSenhas(v === true)}
          />
          <Label htmlFor="mostrarSenhas">{t.mostrarSenhas}</Label>
        </div>
        <Button type="submit" disabled={vm.salvando} className="self-start max-sm:w-full">
          {vm.salvando ? t.trocando : t.trocar}
        </Button>
      </form>
    </Bloco>
  )
}

export function SairDaConta({ vm }: { vm: ContaVM }) {
  return (
    <Bloco titulo={t.secaoSair} ajuda={t.sairAjuda}>
      <Button
        variant="outline"
        onClick={vm.sair}
        disabled={vm.saindo}
        className="self-start max-sm:w-full"
      >
        <LogOut aria-hidden />
        {vm.saindo ? t.saindo : t.sair}
      </Button>
    </Bloco>
  )
}
