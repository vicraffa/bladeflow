import { Pencil, X } from 'lucide-react'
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
import { textos } from '../textos'
import type { EdicaoDeUnidadeVM, UnidadesVM } from '../viewmodels/unidades'
import { BarraDaLista, ListaCarregando, ListaVazia } from '@/shared/views/Listas'
import { Secao } from '@/shared/views/Secao'
import { Situacao } from '@/shared/views/Situacao'
import { EditorDeSemana } from './comum'

const t = textos.unidades

export function ListaDeUnidades({ vm }: { vm: UnidadesVM }) {
  return (
    <div className="flex flex-col gap-4">
      <BarraDaLista
        filtro={t.mostrarInativas}
        filtroMarcado={vm.mostrarInativas}
        aoFiltrar={vm.setMostrarInativas}
        acao={t.nova}
        aoAgir={vm.abrirNova}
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
                  <TableHead>{t.colunas.endereco}</TableHead>
                  <TableHead>{t.colunas.telefone}</TableHead>
                  <TableHead>{t.colunas.funcionamento}</TableHead>
                  <TableHead>{t.colunas.situacao}</TableHead>
                  <TableHead>
                    <span className="sr-only">{textos.comum.editar}</span>
                  </TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {vm.linhas.map((u) => (
                  <TableRow key={u.id}>
                    <TableCell className="font-medium">{u.nome}</TableCell>
                    <TableCell className="text-muted-foreground">{u.endereco}</TableCell>
                    <TableCell className="whitespace-nowrap">{u.telefone}</TableCell>
                    <TableCell className="text-muted-foreground">{u.funcionamento}</TableCell>
                    <TableCell>
                      <Situacao ativo={u.ativa} feminino />
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        variant="secondary"
                        aria-label={`${textos.comum.editar} ${u.nome}`}
                        onClick={() => vm.abrirEdicao(u.id)}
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
            {vm.linhas.map((u) => (
              <li key={u.id}>
                <button
                  type="button"
                  aria-label={`${textos.comum.editar} ${u.nome}`}
                  onClick={() => vm.abrirEdicao(u.id)}
                  className="flex w-full cursor-pointer flex-col gap-1 rounded-md border border-border p-4 text-left hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
                >
                  <span className="flex items-center justify-between gap-2">
                    <span className="font-semibold">{u.nome}</span>
                    <Situacao ativo={u.ativa} feminino />
                  </span>
                  <span className="text-xs text-muted-foreground">{u.endereco}</span>
                  <span className="text-xs text-muted-foreground">{u.funcionamento}</span>
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

export function PainelDeUnidade({
  aberto,
  aoMudarAbertura,
  vm,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  vm: EdicaoDeUnidadeVM
}) {
  const { register, formState } = vm.form
  const erros = formState.errors
  const fechado = vm.formExcecao.watch('fechado')
  return (
    <Sheet open={aberto} onOpenChange={aoMudarAbertura}>
      <SheetContent>
        <form onSubmit={vm.salvar} noValidate className="flex h-full min-h-0 flex-col">
          <SheetHeader>
            <SheetTitle>{vm.novo ? t.tituloNova : t.tituloEdicao}</SheetTitle>
            <SheetDescription>{t.subtitulo}</SheetDescription>
          </SheetHeader>
          <SheetBody className="flex flex-col gap-6">
            <Secao titulo={t.secaoDados}>
              <Campo id="unidade-nome" rotulo={t.nome} erro={erros.nome?.message}>
                <Input {...register('nome')} />
              </Campo>
              <Campo id="unidade-endereco" rotulo={t.endereco} erro={erros.endereco?.message}>
                <Input {...register('endereco')} />
              </Campo>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <Campo id="unidade-telefone" rotulo={t.telefone} erro={erros.telefone?.message}>
                  <Input type="tel" inputMode="tel" {...register('telefone')} />
                </Campo>
                <Campo
                  id="unidade-antecedencia"
                  rotulo={t.antecedencia}
                  erro={erros.antecedenciaCancelamentoHoras?.message}
                >
                  <Input inputMode="numeric" {...register('antecedenciaCancelamentoHoras')} />
                </Campo>
              </div>
              <p className="-mt-2 text-xs text-muted-foreground">{t.antecedenciaAjuda}</p>
            </Secao>

            <div className="h-px bg-border" />
            <Secao titulo={t.secaoFuncionamento}>
              <EditorDeSemana semana={vm.semana} rotuloVazio={textos.semana.fechado} />
            </Secao>

            <div className="h-px bg-border" />
            <Secao titulo={t.secaoExcecoes} ajuda={t.excecoesAjuda}>
              {vm.novo ? (
                <Aviso>{t.excecoesSoDepois}</Aviso>
              ) : (
                <div className="flex flex-col gap-4">
                  {vm.excecoes.length === 0 && !vm.carregandoExcecoes ? (
                    <p className="text-sm text-muted-foreground">{t.semExcecoes}</p>
                  ) : (
                    <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
                      {vm.excecoes.map((e) => (
                        <li key={e.data} className="flex items-center gap-3 px-3 py-2">
                          <div className="flex min-w-0 flex-1 flex-col">
                            <span className="text-sm font-medium">
                              {e.dataFormatada} · {e.horario}
                            </span>
                            <span className="truncate text-xs text-muted-foreground">
                              {e.motivo}
                            </span>
                          </div>
                          <Button
                            variant="ghost"
                            size="icon-sm"
                            aria-label={`${t.removerExcecao} ${e.dataFormatada}`}
                            onClick={() => vm.removerExcecao(e.data)}
                          >
                            <X aria-hidden />
                          </Button>
                        </li>
                      ))}
                    </ul>
                  )}
                  <fieldset className="flex flex-col gap-4 rounded-md border border-border p-4">
                    <legend className="px-1 text-sm font-medium">{t.adicionarExcecao}</legend>
                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                      <Campo
                        id="excecao-data"
                        rotulo={t.data}
                        erro={vm.formExcecao.formState.errors.data?.message}
                      >
                        <Input type="date" {...vm.formExcecao.register('data')} />
                      </Campo>
                      <div className="flex items-center gap-2 sm:pt-7">
                        <Checkbox
                          id="excecao-fechado"
                          checked={fechado}
                          onCheckedChange={(v) => vm.formExcecao.setValue('fechado', v === true)}
                        />
                        <Label htmlFor="excecao-fechado" className="font-normal">
                          {t.fechadoNoDia}
                        </Label>
                      </div>
                    </div>
                    {!fechado && (
                      <div className="grid grid-cols-2 gap-4">
                        <Campo id="excecao-abre" rotulo={t.abre}>
                          <Input type="time" step={900} {...vm.formExcecao.register('abre')} />
                        </Campo>
                        <Campo
                          id="excecao-fecha"
                          rotulo={t.fecha}
                          erro={vm.formExcecao.formState.errors.fecha?.message}
                        >
                          <Input type="time" step={900} {...vm.formExcecao.register('fecha')} />
                        </Campo>
                      </div>
                    )}
                    <Campo
                      id="excecao-motivo"
                      rotulo={t.motivo}
                      ajuda={t.motivoAjuda}
                      erro={vm.formExcecao.formState.errors.motivo?.message}
                    >
                      <Input {...vm.formExcecao.register('motivo')} />
                    </Campo>
                    <Button
                      variant="outline"
                      className="self-start"
                      disabled={vm.salvandoExcecao}
                      onClick={() => void vm.salvarExcecao()}
                    >
                      {t.adicionarExcecao}
                    </Button>
                  </fieldset>
                </div>
              )}
            </Secao>

            {!vm.novo && (
              <>
                <div className="h-px bg-border" />
                <Secao titulo={t.secaoSituacao} ajuda={t.inativarAjuda}>
                  <div className="flex items-center gap-3">
                    <Situacao ativo={vm.ativa} feminino />
                    <Button
                      variant={vm.ativa ? 'outline-destructive' : 'outline'}
                      disabled={vm.alternandoSituacao}
                      onClick={() => void vm.alternarSituacao()}
                    >
                      {vm.ativa ? t.inativar : t.reativar}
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
            <Button type="submit" disabled={vm.salvando || vm.carregando}>
              {vm.salvando ? textos.comum.salvando : textos.comum.salvar}
            </Button>
          </SheetFooter>
        </form>
      </SheetContent>
    </Sheet>
  )
}
