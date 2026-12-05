package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.dominio.MotivoCancelamento;
import com.bladeflow.agenda.dominio.Origem;
import com.bladeflow.agenda.dominio.Status;
import com.bladeflow.compartilhado.Fuso;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Agendamento na API: instantes com o deslocamento de São Paulo e dinheiro como string (ARQUITETURA
 * 4). {@code clienteTelefone} só vem para ATENDENTE e ADMIN.
 */
record AgendamentoResposta(
        long id,
        long unidadeId,
        String unidadeNome,
        Long barbeiroId,
        String barbeiroNome,
        long clienteId,
        String clienteNome,
        String clienteTelefone,
        OffsetDateTime inicio,
        OffsetDateTime fim,
        Status status,
        boolean semPreferencia,
        boolean encaixe,
        Origem origem,
        List<ItemDoAgendamento> itens,
        String total,
        String valorDevido,
        String desconto,
        PagamentoDoAgendamento pagamento,
        boolean quitado,
        MotivoCancelamento motivoCancelamento,
        Origem origemCancelamento,
        OffsetDateTime canceladoEm) {

    /** {@code coberto} = pela assinatura (sem cobrança no balcão). */
    record ItemDoAgendamento(
            long servicoId, String nome, String preco, int duracaoMinutos, boolean coberto) {}

    /** O pagamento válido (não anulado); o histórico fica em GET .../pagamentos. */
    record PagamentoDoAgendamento(
            long id,
            String forma,
            String valor,
            String gorjeta,
            OffsetDateTime registradoEm,
            long registradoPor) {}

    static AgendamentoResposta de(AgendamentoVisto a) {
        return new AgendamentoResposta(
                a.id(),
                a.unidadeId(),
                a.unidadeNome(),
                a.barbeiroId(),
                a.barbeiroNome(),
                a.clienteId(),
                a.clienteNome(),
                a.clienteTelefone(),
                instante(a.inicio()),
                instante(a.fim()),
                a.status(),
                a.semPreferencia(),
                a.encaixe(),
                a.origem(),
                a.itens().stream()
                        .map(i ->
                                new ItemDoAgendamento(
                                        i.servicoId(),
                                        i.nome(),
                                        i.preco().toPlainString(),
                                        i.duracaoMinutos(),
                                        i.coberto()))
                        .toList(),
                a.total().toPlainString(),
                a.valorDevido().toPlainString(),
                a.desconto().toPlainString(),
                a.pagamento() == null
                        ? null
                        : new PagamentoDoAgendamento(
                                a.pagamento().id(),
                                a.pagamento().forma(),
                                a.pagamento().valor().toPlainString(),
                                a.pagamento().gorjeta().toPlainString(),
                                instante(a.pagamento().registradoEm()),
                                a.pagamento().registradoPor()),
                a.quitado(),
                a.motivoCancelamento(),
                a.origemCancelamento(),
                a.canceladoEm() == null ? null : instante(a.canceladoEm()));
    }

    static OffsetDateTime instante(Instant instante) {
        return instante.atZone(Fuso.SAO_PAULO).toOffsetDateTime();
    }
}
