import { Pencil } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Input } from '@/components/ui/input'
import { Selecao } from '@/components/ui/selecao'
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
import { textos } from '../textos'
import type { EdicaoDeServicoVM, ServicosVM } from '../viewmodels/servicos'
import { BarraDaLista, ListaCarregando, ListaVazia } from '@/shared/views/Listas'
import { Secao } from '@/shared/views/Secao'
import { Situacao } from '@/shared/views/Situacao'

const t = textos.servicos

export function ListaDeServicos({ vm }: { vm: ServicosVM }) {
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
        <ListaVazia texto={textos.comum.erroAoCarregar} />
      ) : vm.linhas.length === 0 ? (
        <ListaVazia texto={t.vazio} />
      ) : (
        <>
          <div className="hidden md:block">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>{t.colunas.nome}</TableHead>
                  <TableHead>{t.colunas.duracao}</TableHead>
                  <TableHead className="text-right">{t.colunas.preco}</TableHead>
                  <TableHead>{t.colunas.situacao}</TableHead>
                  <TableHead>
                    <span className="sr-only">{textos.comum.editar}</span>
                  </TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {vm.linhas.map((s) => (
                  <TableRow key={s.id}>
                    <TableCell className="font-medium">{s.nome}</TableCell>
                    <TableCell>{s.duracao}</TableCell>
                    <TableCell className="text-right font-medium">{s.preco}</TableCell>
                    <TableCell>
                      <Situacao ativo={s.ativo} />
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        variant="secondary"
                        aria-label={`${textos.comum.editar} ${s.nome}`}
                        onClick={() => vm.abrirEdicao(s.id)}
                      >
                        <Pencil aria-hidden />
                        {textos.comum.editar}
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <ul className="flex flex-col gap-3 md:hidden">
            {vm.linhas.map((s) => (
              <li key={s.id}>
                <button
                  type="button"
                  aria-label={`${textos.comum.editar} ${s.nome}`}
                  onClick={() => vm.abrirEdicao(s.id)}
                  className="flex w-full cursor-pointer items-center justify-between gap-3 rounded-md border border-border p-4 text-left hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
                >
                  <span className="flex min-w-0 flex-col gap-1">
                    <span className="font-semibold">{s.nome}</span>
                    <span className="text-xs text-muted-foreground">
                      {s.duracao} · {s.preco}
                    </span>
                  </span>
                  <Situacao ativo={s.ativo} />
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

export function PainelDeServico({
  aberto,
  aoMudarAbertura,
  vm,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  vm: EdicaoDeServicoVM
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
            <Secao titulo={textos.unidades.secaoDados}>
              <Campo id="servico-nome" rotulo={t.nome} erro={erros.nome?.message}>
                <Input {...register('nome')} />
              </Campo>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <Campo
                  id="servico-duracao"
                  rotulo={t.duracao}
                  ajuda={t.duracaoAjuda}
                  erro={erros.duracaoMinutos?.message}
                >
                  <Selecao {...register('duracaoMinutos')}>
                    {vm.duracoes.map((d) => (
                      <option key={d.valor} value={d.valor}>
                        {d.rotulo}
                      </option>
                    ))}
                  </Selecao>
                </Campo>
                <Campo
                  id="servico-preco"
                  rotulo={t.preco}
                  ajuda={t.precoAjuda}
                  erro={erros.precoReferencia?.message}
                >
                  <Input inputMode="decimal" {...register('precoReferencia')} />
                </Campo>
              </div>
            </Secao>
            {!vm.novo && (
              <>
                <div className="h-px bg-border" />
                <Secao titulo={textos.unidades.secaoSituacao} ajuda={t.inativarAjuda}>
                  <div className="flex items-center gap-3">
                    <Situacao ativo={vm.ativo} />
                    <Button
                      variant={vm.ativo ? 'outline-destructive' : 'outline'}
                      disabled={vm.alternandoSituacao}
                      onClick={() => void vm.alternarSituacao()}
                    >
                      {vm.ativo ? t.inativar : t.reativar}
                    </Button>
                  </div>
                </Secao>
              </>
            )}
          </SheetBody>
          <SheetFooter>
            <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
              {textos.comum.cancelar}
            </Button>
            <Button type="submit" disabled={vm.salvando}>
              {vm.salvando ? textos.comum.salvando : textos.comum.salvar}
            </Button>
          </SheetFooter>
        </form>
      </SheetContent>
    </Sheet>
  )
}
