package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.DiaDaReserva.Candidato;
import com.bladeflow.agenda.aplicacao.DiaDaReserva.Dia;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.AgendamentoItem;
import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.compartilhado.Fuso;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Para onde um agendamento já marcado pode ir dentro da unidade dele (P14, P36): barbeiros que
 * fazem todos os serviços e estão livres no horário, com a duração gravada nos itens. O barbeiro
 * atual nunca é destino.
 */
@Component
class DestinoNaUnidade {

    /**
     * @param candidatos fazem todos os serviços (livres ou não)
     * @param livres os candidatos livres no horário
     */
    record Opcoes(Dia dia, List<Candidato> candidatos, List<Candidato> livres) {}

    private final DiaDaReserva dia;
    private final CatalogoDaAgenda catalogo;

    DestinoNaUnidade(DiaDaReserva dia, CatalogoDaAgenda catalogo) {
        this.dia = dia;
        this.catalogo = catalogo;
    }

    /**
     * @param minimo início mais cedo aceito (a redistribuição não pede a antecedência de 1 h)
     */
    Opcoes opcoes(Agendamento agendamento, Instant minimo) {
        LocalDate data = LocalDate.ofInstant(agendamento.getInicio(), Fuso.SAO_PAULO);
        List<Long> servicoIds =
                agendamento.getItens().stream().map(AgendamentoItem::getServicoId).toList();
        Dia doDia = dia.montar(agendamento.getUnidadeId(), data, catalogo.servicos(servicoIds));
        int duracao =
                (int) Duration.between(agendamento.getInicio(), agendamento.getFim()).toMinutes();
        List<Candidato> candidatos =
                doDia.candidatos().stream()
                        .filter(c -> !Objects.equals(c.id(), agendamento.getBarbeiroId()))
                        .toList();
        List<Candidato> livres =
                candidatos.stream()
                        .filter(c ->
                                Horarios.livre(
                                        agendamento.getInicio(),
                                        data,
                                        c.janela(),
                                        c.ocupados(),
                                        duracao,
                                        minimo))
                        .toList();
        return new Opcoes(doDia, candidatos, livres);
    }
}
