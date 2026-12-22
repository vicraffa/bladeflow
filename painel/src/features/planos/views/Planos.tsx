// Planos (`/planos`), só apresentação: lista (tabela no desktop, cartões no celular) e o painel de
// criar/editar com os serviços do plano.
import { Pencil } from 'lucide-react'
import { Controller } from 'react-hook-form'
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
import { BarraDaLista, ListaCarregando, ListaVazia } from '@/shared/views/Listas'
import { Secao } from '@/shared/views/Secao'
import { Situacao } from '@/shared/views/Situacao'
import { textos as t } from '../textos'
import type { EdicaoDePlanoVM, PlanosVM } from '../viewmodels/planos'

export function ListaDePlanos({ vm }: { vm: PlanosVM }) {
  const c = t.colunas
  return (
    <div className="flex flex-col gap-4">
      <BarraDaLista
        filtro={t.mostrarInativos}
        filtroMarcado={vm.mostrarInativos}
        aoFiltrar={vm.setMostrarInativos}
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
                  <TableHead className="text-right">{c.preco}</TableHead>
                  <TableHead>{c.duracao}</TableHead>
                  <TableHead>{c.servicos}</TableHead>
                  <TableHead className="text-right">{c.maxFuturos}</TableHead>
                  <TableHead>{c.situacao}</TableHead>
                  <TableHead>
                    <span className="sr-only">{t.editar}</span>
                  </TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {vm.linhas.map((p) => (
                  <TableRow key={p.id}>
                    <TableCell className="font-medium">{p.nome}</TableCell>
                    <TableCell className="text-right font-medium">{p.preco}</TableCell>
                    <TableCell>{p.duracao}</TableCell>
                    <TableCell>{p.servicos}</TableCell>
                    <TableCell className="text-right">{p.maxFuturos}</TableCell>
                    <TableCell>
                      <Situacao ativo={p.ativo} />
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        variant="secondary"
                        aria-label={`${t.editar} ${p.nome}`}
                        onClick={() => vm.abrirEdicao(p.id)}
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
            {vm.linhas.map((p) => (
              <li key={p.id}>
                <button
                  type="button"
                  aria-label={`${t.editar} ${p.nome}`}
                  onClick={() => vm.abrirEdicao(p.id)}
                  className="flex w-full cursor-pointer items-center justify-between gap-3 rounded-md border border-border p-4 text-left hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
                >
                  <span className="flex min-w-0 flex-col gap-1">
                    <span className="font-semibold">{p.nome}</span>
                    <span className="text-xs text-muted-foreground">
                      {p.preco} · {p.duracao} · {c.maxFuturos} {p.maxFuturos}
                    </span>
                    <span className="text-xs text-muted-foreground">{p.servicos}</span>
                  </span>
                  <Situacao ativo={p.ativo} />
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

function ServicosDoPlano({ vm }: { vm: EdicaoDePlanoVM }) {
  const { control, register, watch, formState } = vm.form
  const itens = watch('itens')
  const erros = formState.errors.itens
  if (vm.semServicos) return <Aviso tipo="atencao">{t.semServicos}</Aviso>
  return (
    <div className="flex flex-col gap-2">
      <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
        {itens.map((item, i) => {
          const erroDaQuantidade = erros?.[i]?.quantidade?.message
          const erroDoItem = erros?.[i]?.incluido?.message
          return (
            <li key={item.servicoId} className="flex flex-col gap-2 px-3 py-3">
              <div className="flex flex-wrap items-center gap-3">
                <div className="flex min-w-0 flex-1 items-center gap-2">
                  <Controller
                    control={control}
                    name={`itens.${i}.incluido`}
                    render={({ field }) => (
                      <Checkbox
                        id={`plano-item-${item.servicoId}`}
                        aria-label={t.incluir(item.nome)}
                        checked={field.value}
                        onCheckedChange={(v) => field.onChange(v === true)}
                      />
                    )}
                  />
                  <Label htmlFor={`plano-item-${item.servicoId}`} className="font-normal">
                    {item.nome}
                  </Label>
                </div>
                <Input
                  aria-label={t.quantidade(item.nome)}
                  aria-invalid={erroDaQuantidade ? true : undefined}
                  inputMode="numeric"
                  className="w-20"
                  disabled={!item.incluido || item.ilimitado}
                  {...register(`itens.${i}.quantidade`)}
                />
                <div className="flex items-center gap-2">
                  <Controller
                    control={control}
                    name={`itens.${i}.ilimitado`}
                    render={({ field }) => (
                      <Checkbox
                        id={`plano-ilimitado-${item.servicoId}`}
                        checked={field.value}
                        disabled={!item.incluido}
                        onCheckedChange={(v) => field.onChange(v === true)}
                      />
                    )}
                  />
                  <Label
                    htmlFor={`plano-ilimitado-${item.servicoId}`}
                    className="font-normal"
                    aria-label={`${t.ilimitado}: ${item.nome}`}
                  >
                    {t.ilimitado}
                  </Label>
                </div>
              </div>
              {(erroDaQuantidade || erroDoItem) && (
                <span role="alert" className="text-xs text-destructive">
                  {erroDoItem ?? erroDaQuantidade}
                </span>
              )}
            </li>
          )
        })}
      </ul>
      {erros?.root?.message || erros?.message ? (
        <span role="alert" className="text-xs text-destructive">
          {erros?.root?.message ?? erros?.message}
        </span>
      ) : null}
    </div>
  )
}

export function PainelDePlano({
  aberto,
  aoMudarAbertura,
  vm,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  vm: EdicaoDePlanoVM
}) {
  const { register, formState } = vm.form
  const erros = formState.errors
  return (
    <Sheet open={aberto} onOpenChange={aoMudarAbertura}>
      <SheetContent>
        <form onSubmit={vm.salvar} noValidate className="flex h-full min-h-0 flex-col">
          <SheetHeader>
            <SheetTitle>{vm.novo ? t.tituloNovo : t.tituloEdicao}</SheetTitle>
            <SheetDescription>{t.subtitulo}</SheetDescription>
          </SheetHeader>
          <SheetBody className="flex flex-col gap-6">
            {!vm.novo && <Aviso>{t.avisoEdicao}</Aviso>}
            <Secao titulo={t.secaoDados}>
              <Campo id="plano-nome" rotulo={t.nome} erro={erros.nome?.message}>
                <Input maxLength={80} {...register('nome')} />
              </Campo>
              <Campo
                id="plano-preco"
                rotulo={t.preco}
                ajuda={t.precoAjuda}
                erro={erros.preco?.message}
              >
                <Input inputMode="decimal" {...register('preco')} />
              </Campo>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <Campo
                  id="plano-duracao"
                  rotulo={t.duracao}
                  ajuda={t.duracaoAjuda}
                  erro={erros.duracaoMeses?.message}
                >
                  <Input inputMode="numeric" {...register('duracaoMeses')} />
                </Campo>
                <Campo
                  id="plano-max-futuros"
                  rotulo={t.maxFuturos}
                  ajuda={t.maxFuturosAjuda}
                  erro={erros.maxAgendamentosFuturos?.message}
                >
                  <Input inputMode="numeric" {...register('maxAgendamentosFuturos')} />
                </Campo>
              </div>
            </Secao>
            <div className="h-px bg-border" />
            <Secao titulo={t.secaoServicos} ajuda={t.servicosAjuda}>
              <ServicosDoPlano vm={vm} />
            </Secao>
            {!vm.novo && (
              <>
                <div className="h-px bg-border" />
                <Secao titulo={t.secaoSituacao} ajuda={t.inativarAjuda}>
                  <div className="flex items-center gap-3">
                    <Situacao ativo={vm.ativo} />
                    <Button
                      variant={vm.ativo ? 'outline-destructive' : 'outline'}
                      disabled={vm.alternandoSituacao}
                      onClick={() => void vm.alternarSituacao()}
                    >
                      {vm.ativo
                        ? vm.confirmaInativacao
                          ? t.confirmarInativacao
                          : t.inativar
                        : t.reativar}
                    </Button>
                  </div>
                </Secao>
              </>
            )}
          </SheetBody>
          <SheetFooter>
            <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
              {t.cancelar}
            </Button>
            <Button type="submit" disabled={vm.salvando || vm.semServicos}>
              {vm.salvando ? t.salvando : t.salvar}
            </Button>
          </SheetFooter>
        </form>
      </SheetContent>
    </Sheet>
  )
}
