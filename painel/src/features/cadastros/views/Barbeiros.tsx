import { ChevronLeft, ChevronRight, X } from 'lucide-react'
import { Link } from 'react-router'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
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
import type { BarbeirosVM, DetalheDoBarbeiroVM, NovoBarbeiroVM } from '../viewmodels/barbeiros'
import { BarraDaLista, ListaCarregando, ListaVazia } from '@/shared/views/Listas'
import { Secao } from '@/shared/views/Secao'
import { Situacao } from '@/shared/views/Situacao'
import { DialogoDaPrevia } from './DialogoDaPrevia'
import { EditorDeSemana } from './comum'

const t = textos.barbeiros

export function ListaDeBarbeiros({ vm }: { vm: BarbeirosVM }) {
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
                  <TableHead>{t.colunas.unidade}</TableHead>
                  <TableHead>{t.colunas.servicos}</TableHead>
                  <TableHead>{t.colunas.situacao}</TableHead>
                  <TableHead>
                    <span className="sr-only">{textos.comum.abrir}</span>
                  </TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {vm.linhas.map((b) => (
                  <TableRow key={b.id}>
                    <TableCell className="font-medium">{b.nome}</TableCell>
                    <TableCell className="text-muted-foreground">{b.unidade}</TableCell>
                    <TableCell className="text-muted-foreground">{b.servicos}</TableCell>
                    <TableCell>
                      <Situacao ativo={b.ativo} />
                    </TableCell>
                    <TableCell className="text-right">
                      <Button asChild variant="secondary">
                        <Link to={b.link} aria-label={`${textos.comum.abrir} ${b.nome}`}>
                          {textos.comum.abrir}
                          <ChevronRight aria-hidden />
                        </Link>
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <ul className="flex flex-col gap-3 md:hidden">
            {vm.linhas.map((b) => (
              <li key={b.id}>
                <Link
                  to={b.link}
                  aria-label={`${textos.comum.abrir} ${b.nome}`}
                  className="flex items-center justify-between gap-3 rounded-md border border-border p-4 hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
                >
                  <span className="flex min-w-0 flex-col gap-1">
                    <span className="font-semibold">{b.nome}</span>
                    <span className="text-xs text-muted-foreground">{b.unidade}</span>
                    <span className="truncate text-xs text-muted-foreground">{b.servicos}</span>
                  </span>
                  <Situacao ativo={b.ativo} />
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

export function PainelDeNovoBarbeiro({
  aberto,
  aoMudarAbertura,
  linkDoCriado,
  vm,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  linkDoCriado: string | null
  vm: NovoBarbeiroVM
}) {
  const { register, formState } = vm.form
  const erros = formState.errors
  return (
    <Sheet open={aberto} onOpenChange={aoMudarAbertura}>
      <SheetContent>
        <form onSubmit={vm.salvar} noValidate className="flex h-full min-h-0 flex-col">
          <SheetHeader>
            <SheetTitle>{t.tituloNovo}</SheetTitle>
            <SheetDescription>{t.subtituloNovo}</SheetDescription>
          </SheetHeader>
          <SheetBody className="flex flex-col gap-4">
            {vm.criado ? (
              vm.criado.contaExistente ? (
                <Aviso tipo="atencao" titulo={t.contaExistenteTitulo}>
                  {t.contaExistente}
                </Aviso>
              ) : (
                <Aviso titulo={t.contaNovaTitulo}>{t.contaNova}</Aviso>
              )
            ) : (
              <>
                <Campo id="barbeiro-nome" rotulo={t.nome} erro={erros.nome?.message}>
                  <Input {...register('nome')} />
                </Campo>
                <Campo id="barbeiro-telefone" rotulo={t.telefone} erro={erros.telefone?.message}>
                  <Input type="tel" inputMode="tel" {...register('telefone')} />
                </Campo>
                <Campo id="barbeiro-unidade" rotulo={t.unidade} erro={erros.unidadeId?.message}>
                  <Selecao {...register('unidadeId')}>
                    <option value="">{t.escolhaUnidade}</option>
                    {vm.unidades.map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.nome}
                      </option>
                    ))}
                  </Selecao>
                </Campo>
              </>
            )}
          </SheetBody>
          <SheetFooter>
            {vm.criado ? (
              <>
                <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
                  {t.fechar}
                </Button>
                {linkDoCriado && (
                  <Button asChild>
                    <Link to={linkDoCriado}>{t.abrirCadastro}</Link>
                  </Button>
                )}
              </>
            ) : (
              <>
                <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
                  {textos.comum.cancelar}
                </Button>
                <Button type="submit" disabled={vm.salvando}>
                  {vm.salvando ? textos.comum.salvando : t.criar}
                </Button>
              </>
            )}
          </SheetFooter>
        </form>
      </SheetContent>
    </Sheet>
  )
}

function Bloco({ children }: { children: React.ReactNode }) {
  return <div className="rounded-lg border border-border p-4 sm:p-6">{children}</div>
}

export function DetalheDoBarbeiro({
  vm,
  linkDaLista,
}: {
  vm: DetalheDoBarbeiroVM
  linkDaLista: string
}) {
  if (vm.carregando) return <ListaCarregando />
  if (vm.erro) return <ListaVazia texto={textos.comum.erroAoCarregar} />
  const bloqueado = !vm.ativo
  const fb = vm.formBloqueio
  const errosB = fb.formState.errors
  return (
    <div className="flex flex-col gap-4">
      <Button asChild variant="link" className="self-start">
        <Link to={linkDaLista}>
          <ChevronLeft aria-hidden />
          {t.voltar}
        </Link>
      </Button>
      <div className="flex flex-wrap items-center gap-3">
        <h2 className="text-2xl font-semibold">{vm.nome}</h2>
        <Situacao ativo={vm.ativo} />
      </div>
      {bloqueado && <Aviso tipo="atencao">{t.inativoAviso}</Aviso>}

      <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
        <Bloco>
          <Secao titulo={t.secaoServicos} ajuda={t.servicosAjuda}>
            <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
              {vm.servicos.map((s) => (
                <li key={s.servicoId} className="flex flex-wrap items-center gap-3 px-3 py-2">
                  <div className="flex min-w-0 flex-1 items-center gap-2">
                    <Checkbox
                      id={`servico-${s.servicoId}`}
                      checked={s.marcado}
                      disabled={bloqueado}
                      onCheckedChange={(v) => vm.marcarServico(s.servicoId, v === true)}
                    />
                    <Label htmlFor={`servico-${s.servicoId}`} className="font-normal">
                      {s.nome} · {s.duracao}
                    </Label>
                  </div>
                  <div className="flex flex-col gap-1">
                    <Input
                      aria-label={t.precoDoServico(s.nome)}
                      aria-invalid={s.erro ? true : undefined}
                      inputMode="decimal"
                      className="w-28"
                      value={s.preco}
                      disabled={!s.marcado || bloqueado}
                      onChange={(e) => vm.mudarPreco(s.servicoId, e.target.value)}
                    />
                    {s.erro && (
                      <span role="alert" className="text-xs text-destructive">
                        {s.erro}
                      </span>
                    )}
                  </div>
                </li>
              ))}
            </ul>
            <Button
              className="self-start"
              disabled={vm.salvandoServicos || bloqueado}
              onClick={() => void vm.salvarServicos()}
            >
              {t.salvarServicos}
            </Button>
          </Secao>
        </Bloco>

        <Bloco>
          <Secao titulo={t.secaoJornada} ajuda={t.jornadaAjuda}>
            <EditorDeSemana
              semana={vm.semana}
              rotuloVazio={textos.semana.folga}
              desabilitado={bloqueado}
            />
            <Button
              className="self-start"
              disabled={vm.salvandoJornada || bloqueado}
              onClick={() => void vm.salvarJornada()}
            >
              {t.salvarJornada}
            </Button>
          </Secao>
        </Bloco>

        <Bloco>
          <Secao titulo={t.secaoBloqueios} ajuda={t.bloqueiosAjuda}>
            {vm.bloqueios.length === 0 ? (
              <p className="text-sm text-muted-foreground">{t.semBloqueios}</p>
            ) : (
              <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
                {vm.bloqueios.map((b) => (
                  <li key={b.id} className="flex items-center gap-3 px-3 py-2">
                    <div className="flex min-w-0 flex-1 flex-col">
                      <span className="text-sm font-medium">{b.periodo}</span>
                      <span className="truncate text-xs text-muted-foreground">{b.motivo}</span>
                    </div>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      disabled={bloqueado}
                      aria-label={`${t.removerBloqueio} ${b.periodo}`}
                      onClick={() => void vm.removerBloqueio(b.id)}
                    >
                      <X aria-hidden />
                    </Button>
                  </li>
                ))}
              </ul>
            )}
            <form
              onSubmit={vm.criarBloqueio}
              noValidate
              className="flex flex-col gap-4 rounded-md border border-border p-4"
            >
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <Campo
                  id="bloqueio-inicio-data"
                  rotulo={t.inicioData}
                  erro={errosB.inicioData?.message}
                >
                  <Input type="date" disabled={bloqueado} {...fb.register('inicioData')} />
                </Campo>
                <Campo
                  id="bloqueio-inicio-hora"
                  rotulo={t.inicioHora}
                  erro={errosB.inicioHora?.message}
                >
                  <Input
                    type="time"
                    step={900}
                    disabled={bloqueado}
                    {...fb.register('inicioHora')}
                  />
                </Campo>
                <Campo id="bloqueio-fim-data" rotulo={t.fimData} erro={errosB.fimData?.message}>
                  <Input type="date" disabled={bloqueado} {...fb.register('fimData')} />
                </Campo>
                <Campo id="bloqueio-fim-hora" rotulo={t.fimHora} erro={errosB.fimHora?.message}>
                  <Input type="time" step={900} disabled={bloqueado} {...fb.register('fimHora')} />
                </Campo>
              </div>
              <Campo
                id="bloqueio-motivo"
                rotulo={t.motivo}
                ajuda={t.motivoAjuda}
                erro={errosB.motivo?.message}
              >
                <Input disabled={bloqueado} {...fb.register('motivo')} />
              </Campo>
              <Button
                type="submit"
                variant="outline"
                className="self-start"
                disabled={vm.salvandoBloqueio || bloqueado}
              >
                {t.bloquear}
              </Button>
            </form>
          </Secao>
        </Bloco>

        <div className="flex flex-col gap-4">
          <Bloco>
            <Secao
              titulo={t.secaoUnidade}
              ajuda={vm.unidade ? t.unidadeAtual(vm.unidade) : undefined}
            >
              <div className="flex flex-col gap-2 sm:flex-row sm:items-end">
                <Campo id="barbeiro-nova-unidade" rotulo={t.novaUnidade} className="flex-1">
                  <Selecao
                    value={vm.unidadeNova}
                    disabled={bloqueado}
                    onChange={(e) => vm.setUnidadeNova(e.target.value)}
                  >
                    <option value="">{t.escolhaUnidade}</option>
                    {vm.outrasUnidades.map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.nome}
                      </option>
                    ))}
                  </Selecao>
                </Campo>
                <Button
                  variant="outline"
                  disabled={!vm.unidadeNova || vm.realocando || bloqueado}
                  onClick={() => void vm.realocar()}
                >
                  {t.realocar}
                </Button>
              </div>
            </Secao>
          </Bloco>
          <Bloco>
            <Secao titulo={t.secaoSituacao} ajuda={t.inativarAjuda}>
              <Button
                className="self-start"
                variant={vm.ativo ? 'outline-destructive' : 'outline'}
                disabled={vm.alternandoSituacao}
                onClick={() => void vm.alternarSituacao()}
              >
                {vm.ativo ? t.inativar : t.reativar}
              </Button>
            </Secao>
          </Bloco>
        </div>
      </div>
      <DialogoDaPrevia vm={vm.confirmacao} />
    </div>
  )
}
