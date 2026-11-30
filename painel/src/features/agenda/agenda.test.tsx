import { render, screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { colunasDeExemplo } from './exemplos'
import type { AgendamentoNaAgenda } from './tipos'
import { CartaoDeAgendamento } from './views/CartaoDeAgendamento'
import { Etiqueta } from './views/Etiqueta'
import { AgendaVazia } from './views/EstadosDaAgenda'
import { GradeDaAgenda } from './views/GradeDaAgenda'
import { StatusDoAgendamento } from './views/StatusDoAgendamento'

function ag(parcial: Partial<AgendamentoNaAgenda>): AgendamentoNaAgenda {
  return {
    id: '1',
    inicio: '10:00',
    fim: '10:30',
    cliente: 'Diego Rocha',
    servicos: 'Corte + barba',
    status: 'AGENDADO',
    etiquetas: [],
    ...parcial,
  }
}

describe('StatusDoAgendamento', () => {
  it.each([
    ['AGENDADO', 'Agendado'],
    ['CONCLUIDO', 'Concluído'],
    ['CANCELADO', 'Cancelado'],
    ['NAO_COMPARECEU', 'Não compareceu'],
    ['NAO_ATUALIZADO', 'Não atualizado'],
    ['SEM_BARBEIRO', 'Sem barbeiro'],
  ] as const)('%s sempre aparece em texto', (status, texto) => {
    render(<StatusDoAgendamento status={status} />)
    expect(screen.getByText(texto)).toBeInTheDocument()
  })
})

describe('Etiqueta', () => {
  it('mostra o texto de cada tipo', () => {
    render(
      <>
        <Etiqueta tipo="ENCAIXE" />
        <Etiqueta tipo="ASSINATURA" />
        <Etiqueta tipo="QUALQUER_UM" />
      </>,
    )
    expect(screen.getByText('Encaixe')).toBeInTheDocument()
    expect(screen.getByText('Assinatura')).toBeInTheDocument()
    expect(screen.getByText('Qualquer um')).toBeInTheDocument()
  })
})

describe('CartaoDeAgendamento: conteúdo por altura', () => {
  it('30 min: só horário e cliente, com altura de 2 × 24 px', () => {
    render(<CartaoDeAgendamento agendamento={ag({ etiquetas: ['ASSINATURA'] })} />)
    const cartao = screen.getByRole('button')
    expect(cartao).toHaveStyle({ height: '46px' })
    expect(screen.getByText('10:00–10:30')).toBeInTheDocument()
    expect(screen.getByText('Diego Rocha')).toBeInTheDocument()
    expect(screen.queryByText('Corte + barba')).not.toBeInTheDocument()
    expect(screen.queryByText('Assinatura')).not.toBeInTheDocument()
  })

  it('45 min com etiqueta: a etiqueta toma o lugar dos serviços', () => {
    render(<CartaoDeAgendamento agendamento={ag({ fim: '10:45', etiquetas: ['ENCAIXE'] })} />)
    expect(screen.getByText('Encaixe')).toBeInTheDocument()
    expect(screen.queryByText('Corte + barba')).not.toBeInTheDocument()
  })

  it('45 min sem etiqueta: mostra os serviços', () => {
    render(<CartaoDeAgendamento agendamento={ag({ fim: '10:45' })} />)
    expect(screen.getByText('Corte + barba')).toBeInTheDocument()
  })

  it('60 min: serviços e etiquetas', () => {
    render(<CartaoDeAgendamento agendamento={ag({ fim: '11:00', etiquetas: ['QUALQUER_UM'] })} />)
    expect(screen.getByText('Corte + barba')).toBeInTheDocument()
    expect(screen.getByText('Qualquer um')).toBeInTheDocument()
  })

  it('na lista do celular, tudo aparece', () => {
    render(<CartaoDeAgendamento modo="lista" agendamento={ag({ etiquetas: ['ASSINATURA'] })} />)
    expect(screen.getByText('Corte + barba')).toBeInTheDocument()
    expect(screen.getByText('Assinatura')).toBeInTheDocument()
  })

  it('status diferente de Agendado aparece em texto; Cancelado risca o nome', () => {
    render(<CartaoDeAgendamento agendamento={ag({ status: 'CANCELADO' })} />)
    expect(screen.getByText('Cancelado')).toBeInTheDocument()
    expect(screen.getByText('Diego Rocha')).toHaveClass('line-through')
  })

  it('Agendado não repete o status em texto no cartão', () => {
    render(<CartaoDeAgendamento agendamento={ag({})} />)
    expect(screen.queryByText('Agendado')).not.toBeInTheDocument()
  })
})

describe('GradeDaAgenda', () => {
  it('uma coluna por barbeiro, com jornada, bloqueio com motivo e fora da jornada', () => {
    render(<GradeDaAgenda colunas={colunasDeExemplo} inicio="08:00" fim="19:00" />)
    expect(screen.getByText('Jornada 08:00–17:00')).toBeInTheDocument()
    const marcos = screen.getByTestId('coluna-4')
    expect(within(marcos).getByTestId('bloqueio')).toHaveTextContent('Bloqueado · consulta médica')
    // 15:00 a 16:00 a partir das 08:00: 28 × 24 px de topo e 4 × 24 px de altura
    expect(within(marcos).getByTestId('bloqueio')).toHaveStyle({ top: '673px', height: '94px' })
    expect(within(screen.getByTestId('coluna-1')).getAllByTestId('fora-da-jornada')).toHaveLength(2)
    expect(screen.queryByTestId('linha-agora')).not.toBeInTheDocument()
  })

  it('mostra a linha da hora atual quando o dia é hoje', () => {
    render(<GradeDaAgenda colunas={colunasDeExemplo} inicio="08:00" fim="19:00" agora="10:40" />)
    expect(screen.getByTestId('linha-agora')).toHaveAccessibleName('Agora: 10:40')
  })
})

describe('Estados', () => {
  it('vazio mostra a data, a unidade e o botão de novo agendamento', () => {
    render(<AgendaVazia data="Sábado, 5 de dezembro" unidade="Unidade Centro" />)
    expect(screen.getByText('Nenhum agendamento neste dia')).toBeInTheDocument()
    expect(screen.getByText(/Sábado, 5 de dezembro · Unidade Centro/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Novo agendamento' })).toBeInTheDocument()
  })
})
