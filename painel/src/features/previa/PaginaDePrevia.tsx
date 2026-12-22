// /_previa: só em desenvolvimento (fora do build de produção, ver main.tsx). Mostra os
// componentes de apresentação com dados de exemplo, para comparar com os PNGs em
// docs/design/painel-v1/.
import { useState, type ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import { colunasDeExemplo, listaDoDiaDeExemplo } from '@/features/agenda/exemplos'
import { CartaoDeAgendamento } from '@/features/agenda/views/CartaoDeAgendamento'
import { DialogoDeCorrigirStatus } from '@/features/agenda/views/DialogoDeCorrigirStatus'
import { Etiqueta } from '@/features/agenda/views/Etiqueta'
import { AgendaCarregando, AgendaVazia } from '@/features/agenda/views/EstadosDaAgenda'
import { GradeDaAgenda } from '@/features/agenda/views/GradeDaAgenda'
import { ListaDoDia } from '@/features/agenda/views/ListaDoDia'
import {
  DialogoDeCancelamento,
  PainelDeDetalhe,
  PainelDeNovoAgendamento,
} from '@/features/agenda/views/Paineis'
import { StatusDoAgendamento } from '@/features/agenda/views/StatusDoAgendamento'
import type { StatusDoAgendamento as Status } from '@/features/agenda/tipos'
import type { FormaDePagamento } from '@/features/pagamento/textos'
import { DialogoDeRegistrarPagamento } from '@/features/pagamento/views/DialogoDeRegistrarPagamento'
import {
  AbasDePendencias,
  PainelDeAtribuirBarbeiro,
  TabelaSemPagamento,
} from '@/features/pendencias/views/Pendencias'

const STATUS: Status[] = [
  'AGENDADO',
  'CONCLUIDO',
  'CANCELADO',
  'NAO_COMPARECEU',
  'NAO_ATUALIZADO',
  'SEM_BARBEIRO',
]

type Aberto = 'novo' | 'detalhe' | 'cancelar' | 'pagamento' | 'corrigir' | 'atribuir' | null

function Bloco({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-base font-semibold">{titulo}</h2>
      {children}
    </section>
  )
}

export function PaginaDePrevia() {
  const [aberto, setAberto] = useState<Aberto>(null)
  const [barbeiro, setBarbeiro] = useState('1')
  const [forma, setForma] = useState<FormaDePagamento>('PIX')
  const fechar = (a: boolean) => (a ? undefined : setAberto(null))
  const exemplo = colunasDeExemplo[0]?.agendamentos ?? []

  return (
    <div className="flex flex-col gap-10 p-4 lg:p-6">
      <h1 className="text-2xl font-semibold">Prévia dos componentes (só desenvolvimento)</h1>

      <Bloco titulo="Status">
        <div className="flex flex-wrap gap-2">
          {STATUS.map((s) => (
            <StatusDoAgendamento key={s} status={s} />
          ))}
        </div>
      </Bloco>

      <Bloco titulo="Etiquetas">
        <div className="flex flex-wrap gap-2">
          <Etiqueta tipo="ENCAIXE" />
          <Etiqueta tipo="ASSINATURA" />
          <Etiqueta tipo="QUALQUER_UM" />
        </div>
      </Bloco>

      <Bloco titulo="Cartões por altura (15, 30, 45 com etiqueta, 60 min)">
        <div className="grid max-w-3xl grid-cols-2 gap-3 md:grid-cols-4">
          <CartaoDeAgendamento agendamento={{ ...exemplo[1]!, fim: '09:15', status: 'AGENDADO' }} />
          {exemplo[1] && <CartaoDeAgendamento agendamento={exemplo[1]} />}
          {exemplo[0] && <CartaoDeAgendamento agendamento={exemplo[0]} />}
          {exemplo[3] && <CartaoDeAgendamento agendamento={exemplo[3]} />}
        </div>
      </Bloco>

      <Bloco titulo="Grade do dia (tela 02)">
        <GradeDaAgenda colunas={colunasDeExemplo} inicio="08:00" fim="19:00" agora="10:40" />
      </Bloco>

      <Bloco titulo="Lista do celular (tela 03)">
        <div className="max-w-[360px] rounded-lg border border-border p-4">
          <ListaDoDia
            data="Sex, 4 de dezembro"
            resumo="Hoje · 6 agendamentos de João"
            barbeiros={colunasDeExemplo.map((c) => ({
              id: c.barbeiroId,
              nome: c.nome.split(' ')[0] ?? '',
            }))}
            barbeiroSelecionado={barbeiro}
            aoEscolherBarbeiro={setBarbeiro}
            itens={listaDoDiaDeExemplo}
          />
        </div>
      </Bloco>

      <Bloco titulo="Estados (tela 09)">
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          <AgendaVazia data="Sábado, 5 de dezembro" unidade="Unidade Centro" />
          <AgendaCarregando />
        </div>
      </Bloco>

      <Bloco titulo="Pendências · Sem pagamento (tela 10)">
        <AbasDePendencias
          ativa="sem-pagamento"
          abas={[
            { id: 'sem-pagamento', rotulo: 'Sem pagamento', contador: 4 },
            { id: 'nao-atualizado', rotulo: 'Não atualizado', contador: 2 },
            { id: 'sem-barbeiro', rotulo: 'Sem barbeiro', contador: 1 },
          ]}
        />
        <div className="hidden md:block">
          <TabelaSemPagamento
            explicacao="Atendimentos concluídos com valor devido e sem pagamento válido."
            aReceber="R$ 195,00"
            linhas={[
              {
                id: '1',
                atendimento: 'Hoje, 09:00',
                cliente: 'Bruno Martins',
                barbeiroUnidade: 'João Lima · Centro',
                servicos: 'Corte',
                valorDevido: 'R$ 40,00',
              },
              {
                id: '2',
                atendimento: 'Ontem, 18:30',
                cliente: 'Tiago Freitas',
                barbeiroUnidade: 'Renan Costa · Norte',
                servicos: 'Corte + barba',
                valorDevido: 'R$ 70,00',
              },
            ]}
          />
        </div>
      </Bloco>

      <Bloco titulo="Painéis e diálogos">
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => setAberto('novo')}>
            Novo agendamento (04)
          </Button>
          <Button variant="outline" onClick={() => setAberto('detalhe')}>
            Detalhe (07)
          </Button>
          <Button variant="outline" onClick={() => setAberto('cancelar')}>
            Cancelar (08)
          </Button>
          <Button variant="outline" onClick={() => setAberto('corrigir')}>
            Corrigir status (11)
          </Button>
          <Button variant="outline" onClick={() => setAberto('atribuir')}>
            Atribuir barbeiro (12)
          </Button>
          <Button variant="outline" onClick={() => setAberto('pagamento')}>
            Registrar pagamento (13)
          </Button>
        </div>
      </Bloco>

      <PainelDeNovoAgendamento
        aberto={aberto === 'novo'}
        aoMudarAbertura={fechar}
        subtitulo="Unidade Centro · hoje, sexta 4 de dezembro"
        cliente={{
          nome: 'Marcelo Antunes',
          detalhe: '(11) 99876-5432 · cliente desde mar/2026',
          etiqueta: 'ASSINATURA',
        }}
        servicos={[
          { id: '1', rotulo: 'Corte · 30 min', marcado: true },
          { id: '2', rotulo: 'Barba · 15 min', marcado: true },
          { id: '3', rotulo: 'Sobrancelha · 15 min', marcado: false },
        ]}
        duracaoTotal="Duração total: 45 min"
        barbeiros={[
          {
            id: 'qualquer',
            nome: 'Qualquer um',
            descricao: 'Quem estiver livre e com menos atendimentos no dia',
            valor: 'a partir de R$ 60,00',
          },
          {
            id: '1',
            nome: 'João Lima',
            descricao: 'Faz corte e barba · 6 atendimentos hoje',
            valor: 'R$ 65,00',
          },
          {
            id: '2',
            nome: 'Pedro Alves',
            descricao: 'Faz corte e barba · 5 atendimentos hoje',
            valor: 'R$ 60,00',
          },
        ]}
        barbeiroSelecionado="1"
        quemFicouDeFora="Marcos Dias não aparece: não faz barba."
        horarios={[
          { hora: '11:45', estado: 'indisponivel' },
          { hora: '13:15', estado: 'indisponivel' },
          { hora: '14:45', estado: 'livre' },
          { hora: '15:00', estado: 'livre' },
          { hora: '15:15', estado: 'selecionado' },
          { hora: '15:30', estado: 'livre' },
        ]}
        ajudaDoHorario="Horários livres de João para 45 min, a partir de 1 h de antecedência. Fora da jornada ou bloqueado? Use Encaixe."
        resumo={{
          titulo: 'Sexta, 4 dez · 15:15–16:00 · João Lima',
          itens: [
            {
              rotulo: 'Corte · João Lima',
              detalhe: 'Coberto pela assinatura · usa 1 crédito (fica reservado)',
              coberto: true,
              valor: 'R$ 0,00',
            },
            {
              rotulo: 'Barba · João Lima',
              detalhe: 'Avulso · fora do plano',
              coberto: false,
              valor: 'R$ 25,00',
            },
          ],
          total: 'R$ 25,00',
        }}
      />
      <PainelDeDetalhe
        aberto={aberto === 'detalhe'}
        aoMudarAbertura={fechar}
        cliente="Diego Rocha"
        status="AGENDADO"
        subtitulo="Sexta, 4 de dezembro · 10:30–11:30 · João Lima · Unidade Centro"
        ajudaDoAtendimento='Começou às 10:30. Atualize o status ao terminar; sem atualização até 12:30, vira "Não atualizado".'
        iniciado
        dadosDoCliente={{
          detalhe: 'Clube Mensal · 3 de 4 cortes usados no ciclo',
          etiqueta: 'ASSINATURA',
        }}
        itens={[
          {
            rotulo: 'Corte · 30 min',
            detalhe: 'Coberto pela assinatura · crédito reservado',
            coberto: true,
            valor: 'R$ 0,00',
          },
          {
            rotulo: 'Sobrancelha · 15 min',
            detalhe: 'Avulso · fora do plano',
            coberto: false,
            valor: 'R$ 20,00',
          },
        ]}
        valorDevido="R$ 20,00"
        historico={[
          { texto: 'Criado pelo app pelo cliente · João Lima escolhido', quando: '28/11, 19:02' },
          { texto: 'Lembrete de 24 h enviado', quando: '03/12, 10:00' },
        ]}
        aoCancelar={() => setAberto('cancelar')}
        aoConcluir={() => undefined}
        aoNaoCompareceu={() => undefined}
        aoVerFicha={() => undefined}
        aoAdicionarDesconto={() => undefined}
        aoRegistrarPagamento={() => undefined}
      />
      <DialogoDeCancelamento
        aberto={aberto === 'cancelar'}
        aoMudarAbertura={fechar}
        subtitulo="Diego Rocha · hoje, 10:30 · João Lima"
        motivo="cliente"
        avisoDeCredito="Fora da antecedência de 24 h da unidade: o crédito não volta."
        foraDoPrazo
        podeDevolverMesmoAssim
      />
      <DialogoDeRegistrarPagamento
        aberto={aberto === 'pagamento'}
        fechar={() => fechar(false)}
        subtitulo="André Costa · hoje, 09:00 · Corte com Pedro Alves · Unidade Centro"
        itens={[{ rotulo: 'Corte · Pedro Alves', detalhe: 'Avulso', valor: 'R$ 45,00' }]}
        desconto=""
        valorACobrar="R$ 45,00"
        forma={forma}
        escolherForma={setForma}
        gorjeta="5,00"
        setGorjeta={() => undefined}
        ajudaDaGorjeta="Na mesma forma do pagamento. Não entra no faturamento; fica com Pedro Alves."
        totalRecebido="R$ 50,00"
        detalheDoTotal="R$ 45,00 do atendimento + R$ 5,00 de gorjeta"
        podeRegistrar
        registrar={() => undefined}
        descontoAberto={false}
        abrirDesconto={() => undefined}
        fecharDesconto={() => undefined}
        valorDoDesconto=""
        setValorDoDesconto={() => undefined}
        ajudaDoDesconto=""
        motivoDoDesconto=""
        setMotivoDoDesconto={() => undefined}
        podeAplicarDesconto={false}
        aplicarDesconto={() => undefined}
      />
      <DialogoDeCorrigirStatus
        aberto={aberto === 'corrigir'}
        aoMudarAbertura={fechar}
        subtitulo="Vinícius Prado · hoje, 08:00 · Lucas Ferreira"
        selecionada="concluido"
        opcoes={[
          {
            id: 'concluido',
            titulo: 'Concluído',
            efeito: 'O corte avulso (R$ 40,00) passa para Sem pagamento.',
          },
          {
            id: 'nao-compareceu',
            titulo: 'Não compareceu',
            efeito: 'Sem cobrança; o crédito reservado é consumido.',
          },
          { id: 'cancelado', titulo: 'Cancelado', efeito: 'Sai da agenda; o crédito volta.' },
        ]}
      />
      <PainelDeAtribuirBarbeiro
        aberto={aberto === 'atribuir'}
        aoMudarAbertura={fechar}
        subtitulo="Caio Moreira · amanhã, 17:00 · Corte"
        motivo="Era de Marcos Dias, que foi realocado para a Unidade Norte."
        barbeirosLivres={[
          { id: '1', nome: 'João Lima', descricao: 'Livre às 17:00 · faz corte' },
          { id: '2', nome: 'Pedro Alves', descricao: 'Livre às 17:00 · faz corte' },
        ]}
        quemNaoAparece="Só aparecem barbeiros livres que fazem todos os serviços."
        selecionado="1"
      />
    </div>
  )
}
