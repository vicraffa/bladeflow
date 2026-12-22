// Equipe (`/equipe`), só apresentação: lista (tabela no desktop, cartões no celular) e os painéis
// de novo usuário e de edição (perfis e situação).
import { Pencil } from 'lucide-react'
import { Controller, type Control, type FieldPath, type FieldValues } from 'react-hook-form'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  Sheet,
  SheetBody,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { cn } from '@/lib/utils'
import { BarraDaLista, ListaCarregando, ListaVazia } from '@/shared/views/Listas'
import { Secao } from '@/shared/views/Secao'
import type { PerfilMarcavel } from '../model/equipe'
import { textos as t } from '../textos'
import type { EdicaoDeUsuarioVM, EquipeVM, NovoUsuarioVM, Situacao } from '../viewmodels/equipe'

const CORES: Record<Situacao, string> = {
  ATIVO: 'border-status-concluido-borda bg-status-concluido-bg text-status-concluido-texto',
  AGUARDANDO_PRIMEIRO_ACESSO:
    'border-status-nao-atualizado-borda bg-status-nao-atualizado-bg text-status-nao-atualizado-texto',
  DESATIVADO: 'border-status-cancelado-borda bg-status-cancelado-bg text-status-cancelado-texto',
}

function SituacaoDoUsuario({ situacao }: { situacao: Situacao }) {
  return (
    <span
      className={cn(
        'inline-flex shrink-0 items-center rounded-full border px-2 py-0.5 text-xs font-medium whitespace-nowrap',
        CORES[situacao],
      )}
    >
      {t.situacao[situacao]}
    </span>
  )
}

function Perfis({ perfis }: { perfis: string[] }) {
  return (
    <span className="flex flex-wrap gap-1">
      {perfis.map((p) => (
        <span key={p} className="rounded-md bg-muted px-2 py-0.5 text-xs font-medium">
          {p}
        </span>
      ))}
    </span>
  )
}

function Nome({ nome, voce }: { nome: string; voce: boolean }) {
  return (
    <span className="font-medium">
      {nome}
      {voce && <span className="ml-1 font-normal text-muted-foreground">({t.voce})</span>}
    </span>
  )
}

export function ListaDaEquipe({ vm }: { vm: EquipeVM }) {
  const c = t.colunas
  return (
    <div className="flex flex-col gap-4">
      <BarraDaLista
        filtro={t.mostrarDesativados}
        filtroMarcado={vm.mostrarDesativados}
        aoFiltrar={vm.setMostrarDesativados}
        acao={t.novo}
        aoAgir={vm.abrirNovo}
      />
      {vm.carregando ? (
        <ListaCarregando />
      ) : vm.erro ? (
        <ListaVazia texto={t.erroAoCarregar} />
      ) : vm.linhas.length === 0 ? (
        <ListaVazia texto={t.vazio} />
      ) : (
        <>
          <div className="hidden md:block">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>{c.nome}</TableHead>
                  <TableHead>{c.telefone}</TableHead>
                  <TableHead>{c.perfis}</TableHead>
                  <TableHead>{c.situacao}</TableHead>
                  <TableHead>
                    <span className="sr-only">{t.editar}</span>
                  </TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {vm.linhas.map((u) => (
                  <TableRow key={u.id}>
                    <TableCell>
                      <Nome nome={u.nome} voce={u.voce} />
                    </TableCell>
                    <TableCell>{u.telefone}</TableCell>
                    <TableCell>
                      <Perfis perfis={u.perfis} />
                    </TableCell>
                    <TableCell>
                      <SituacaoDoUsuario situacao={u.situacao} />
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        variant="secondary"
                        aria-label={`${t.editar} ${u.nome}`}
                        onClick={() => vm.abrirEdicao(u.id)}
                      >
                        <Pencil aria-hidden />
                        {t.editar}
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <ul className="flex flex-col gap-3 md:hidden">
            {vm.linhas.map((u) => (
              <li key={u.id}>
                <button
                  type="button"
                  aria-label={`${t.editar} ${u.nome}`}
                  onClick={() => vm.abrirEdicao(u.id)}
                  className="flex w-full cursor-pointer items-start justify-between gap-3 rounded-md border border-border p-4 text-left hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
                >
                  <span className="flex min-w-0 flex-col gap-1.5">
                    <Nome nome={u.nome} voce={u.voce} />
                    <span className="text-xs text-muted-foreground">{u.telefone}</span>
                    <Perfis perfis={u.perfis} />
                  </span>
                  <SituacaoDoUsuario situacao={u.situacao} />
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

function CaixaDePerfil<T extends FieldValues>({
  control,
  nome,
  perfil,
  desabilitado,
}: {
  control: Control<T>
  nome: FieldPath<T>
  perfil: PerfilMarcavel
  desabilitado?: boolean
}) {
  const id = `perfil-${perfil}`
  return (
    <div className="flex items-start gap-3">
      <Controller
        control={control}
        name={nome}
        render={({ field }) => (
          <Checkbox
            id={id}
            className="mt-0.5"
            checked={field.value === true}
            disabled={desabilitado}
            onCheckedChange={(v) => field.onChange(v === true)}
          />
        )}
      />
      <div className="flex flex-col gap-0.5">
        <Label htmlFor={id}>{t.perfis[perfil]}</Label>
        <span className="text-xs text-muted-foreground">{t.descricaoDoPerfil[perfil]}</span>
      </div>
    </div>
  )
}

function ErroDosPerfis({ mensagem }: { mensagem?: string }) {
  return mensagem ? (
    <span role="alert" className="text-xs text-destructive">
      {mensagem}
    </span>
  ) : null
}

export function PainelDeNovoUsuario({
  aberto,
  aoMudarAbertura,
  vm,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  vm: NovoUsuarioVM
}) {
  const { register, control, formState } = vm.form
  const erros = formState.errors
  return (
    <Sheet open={aberto} onOpenChange={aoMudarAbertura}>
      <SheetContent>
        <form onSubmit={vm.salvar} noValidate className="flex h-full min-h-0 flex-col">
          <SheetHeader>
            <SheetTitle>{t.tituloNovo}</SheetTitle>
            <SheetDescription>{t.subtituloNovo}</SheetDescription>
          </SheetHeader>
          <SheetBody className="flex flex-col gap-6">
            <Secao titulo={t.secaoDados}>
              <Campo id="usuario-nome" rotulo={t.nome} erro={erros.nome?.message}>
                <Input maxLength={120} autoComplete="off" {...register('nome')} />
              </Campo>
              <Campo
                id="usuario-telefone"
                rotulo={t.telefone}
                ajuda={t.telefoneAjuda}
                erro={erros.telefone?.message}
              >
                <Input inputMode="tel" autoComplete="off" {...register('telefone')} />
              </Campo>
            </Secao>
            <div className="h-px bg-border" />
            <Secao titulo={t.secaoPerfis}>
              <CaixaDePerfil control={control} nome="perfis.ADMIN" perfil="ADMIN" />
              <CaixaDePerfil control={control} nome="perfis.ATENDENTE" perfil="ATENDENTE" />
              <ErroDosPerfis mensagem={erros.perfis?.root?.message ?? erros.perfis?.message} />
            </Secao>
          </SheetBody>
          <SheetFooter>
            <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
              {t.cancelar}
            </Button>
            <Button type="submit" disabled={vm.salvando}>
              {vm.salvando ? t.salvando : t.salvar}
            </Button>
          </SheetFooter>
        </form>
      </SheetContent>
    </Sheet>
  )
}

export function PainelDeUsuario({
  aberto,
  aoMudarAbertura,
  vm,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  vm: EdicaoDeUsuarioVM
}) {
  const { control, formState } = vm.form
  const erros = formState.errors
  return (
    <Sheet open={aberto} onOpenChange={aoMudarAbertura}>
      <SheetContent>
        <form onSubmit={vm.salvar} noValidate className="flex h-full min-h-0 flex-col">
          <SheetHeader>
            <SheetTitle>{vm.linha.nome}</SheetTitle>
            <SheetDescription>{vm.linha.telefone}</SheetDescription>
          </SheetHeader>
          <SheetBody className="flex flex-col gap-6">
            {vm.aguardando && <Aviso>{t.aguardandoAjuda}</Aviso>}
            <Secao titulo={t.secaoPerfis} ajuda={t.perfisAjuda}>
              <CaixaDePerfil
                control={control}
                nome="perfis.ADMIN"
                perfil="ADMIN"
                desabilitado={vm.adminTravado}
              />
              {vm.adminTravado && (
                <span className="-mt-2 text-xs text-muted-foreground">{t.proprioAdmin}</span>
              )}
              <CaixaDePerfil control={control} nome="perfis.ATENDENTE" perfil="ATENDENTE" />
              {vm.barbeiro && (
                <div className="flex items-start gap-3">
                  <Checkbox id="perfil-BARBEIRO" className="mt-0.5" checked disabled />
                  <div className="flex flex-col gap-0.5">
                    <Label htmlFor="perfil-BARBEIRO">{t.perfis.BARBEIRO}</Label>
                    <span className="text-xs text-muted-foreground">{t.barbeiroNosCadastros}</span>
                  </div>
                </div>
              )}
              <ErroDosPerfis mensagem={erros.perfis?.root?.message ?? erros.perfis?.message} />
            </Secao>
            <div className="h-px bg-border" />
            <Secao
              titulo={t.secaoSituacao}
              ajuda={vm.podeDesativar ? t.desativarAjuda : t.propriaConta}
            >
              <div className="flex items-center gap-3">
                <SituacaoDoUsuario situacao={vm.linha.situacao} />
                {vm.podeDesativar && (
                  <Button
                    variant={vm.ativo ? 'outline-destructive' : 'outline'}
                    disabled={vm.alternandoSituacao}
                    onClick={() => void vm.alternarSituacao()}
                  >
                    {vm.ativo
                      ? vm.confirmaDesativacao
                        ? t.confirmarDesativacao
                        : t.desativar
                      : t.reativar}
                  </Button>
                )}
              </div>
            </Secao>
          </SheetBody>
          <SheetFooter>
            <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
              {t.cancelar}
            </Button>
            <Button type="submit" disabled={vm.salvando}>
              {vm.salvando ? t.salvando : t.salvar}
            </Button>
          </SheetFooter>
        </form>
      </SheetContent>
    </Sheet>
  )
}
