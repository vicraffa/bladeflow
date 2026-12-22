// Peças de apresentação comuns dos Cadastros (sem design no Figma: montadas com o catálogo do
// design.md e aprovadas por captura).
import { Plus, X } from 'lucide-react'
import { NavLink } from 'react-router'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { cn } from '@/lib/utils'
import { textos } from '../textos'
import type { EdicaoDeSemanaVM } from '../viewmodels/comum'

export function AbasDosCadastros({ unidade }: { unidade: string | null }) {
  const sufixo = unidade ? `?unidade=${unidade}` : ''
  const abas = [
    { rotulo: textos.abas.unidades, caminho: '/cadastros/unidades' },
    { rotulo: textos.abas.servicos, caminho: '/cadastros/servicos' },
    { rotulo: textos.abas.barbeiros, caminho: '/cadastros/barbeiros' },
  ]
  return (
    <nav aria-label="Cadastros" className="flex gap-6 overflow-x-auto border-b border-border">
      {abas.map((aba) => (
        <NavLink
          key={aba.caminho}
          to={aba.caminho + sufixo}
          className={({ isActive }) =>
            cn(
              '-mb-px border-b-2 py-2.5 text-sm font-medium whitespace-nowrap focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
              isActive
                ? 'border-primary text-foreground'
                : 'border-transparent text-muted-foreground hover:text-foreground',
            )
          }
        >
          {aba.rotulo}
        </NavLink>
      ))}
    </nav>
  )
}

/** Editor da semana (funcionamento ou jornada): um bloco por dia, intervalos de 15 em 15 min. */
export function EditorDeSemana({
  semana,
  rotuloVazio,
  desabilitado = false,
}: {
  semana: EdicaoDeSemanaVM
  rotuloVazio: string
  desabilitado?: boolean
}) {
  const t = textos.semana
  return (
    <div className="flex flex-col gap-3">
      <p className="text-xs text-muted-foreground">{t.ajuda}</p>
      <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
        {semana.dias.map((dia) => (
          <li key={dia.diaSemana} className="flex flex-col gap-2 px-3 py-3 sm:flex-row sm:gap-4">
            <span className="w-20 shrink-0 pt-2 text-sm font-medium">{dia.nome}</span>
            <div className="flex min-w-0 flex-1 flex-col gap-2">
              {dia.linhas.length === 0 && (
                <span className="pt-2 text-sm text-muted-foreground">{rotuloVazio}</span>
              )}
              {dia.linhas.map((linha, i) => (
                <div key={linha.chave} className="flex items-center gap-2">
                  <Input
                    type="time"
                    step={900}
                    aria-label={`${dia.nome}, ${t.inicio} ${i + 1}`}
                    value={linha.inicio}
                    disabled={desabilitado}
                    onChange={(e) => semana.mudar(linha.chave, 'inicio', e.target.value)}
                    className="min-w-0 flex-1 sm:w-36 sm:flex-none"
                  />
                  <span className="text-muted-foreground">–</span>
                  <Input
                    type="time"
                    step={900}
                    aria-label={`${dia.nome}, ${t.fim} ${i + 1}`}
                    value={linha.fim}
                    disabled={desabilitado}
                    onChange={(e) => semana.mudar(linha.chave, 'fim', e.target.value)}
                    className="min-w-0 flex-1 sm:w-36 sm:flex-none"
                  />
                  <Button
                    variant="ghost"
                    size="icon-sm"
                    disabled={desabilitado}
                    aria-label={`${t.removerIntervalo}: ${dia.nome} ${i + 1}`}
                    onClick={() => semana.remover(linha.chave)}
                  >
                    <X aria-hidden />
                  </Button>
                </div>
              ))}
              <Button
                variant="link"
                size="sm"
                className="self-start"
                disabled={desabilitado}
                aria-label={`${t.adicionarIntervalo}: ${dia.nome}`}
                onClick={() => semana.adicionar(dia.diaSemana)}
              >
                <Plus aria-hidden />
                {t.adicionarIntervalo}
              </Button>
            </div>
          </li>
        ))}
      </ul>
      {semana.erro && (
        <p role="alert" className="text-xs text-destructive">
          {semana.erro}
        </p>
      )}
    </div>
  )
}
