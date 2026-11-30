package com.bladeflow.cadastro;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Supplier;

/**
 * Porta das mudanças de barbeiro que afetam a agenda futura (SPEC 4.1, P12, P14, P36, ADR-0023).
 * Fica no {@code cadastro}, que recebe as rotas; quem implementa é o {@code agenda}, que trava,
 * confere a prévia, aplica a mudança do cadastro e redistribui na mesma transação. A dependência
 * continua {@code agenda → cadastro}.
 */
public interface AgendaFutura {

    /** Dia da semana ISO (1 = segunda) e o intervalo de hora de parede. */
    record FaixaDaSemana(int diaSemana, LocalTime inicio, LocalTime fim) {}

    sealed interface Alteracao {}

    record Realocacao(long unidadeDestinoId) implements Alteracao {}

    record Inativacao() implements Alteracao {}

    record Bloqueio(Instant inicio, Instant fim) implements Alteracao {}

    record Jornada(List<FaixaDaSemana> semana) implements Alteracao {}

    /** Agendamento afetado, para a prévia do painel (ADMIN). */
    record Afetado(
            long agendamentoId,
            Instant inicio,
            Instant fim,
            long clienteId,
            String clienteNome,
            List<String> servicos) {}

    List<Afetado> afetados(long barbeiroId, Alteracao alteracao);

    /**
     * Trava, confere os {@code idsPrevia}, roda a {@code mudanca} do cadastro e redistribui os
     * afetados, tudo na mesma transação.
     */
    <T> T aplicar(
            long barbeiroId,
            Alteracao alteracao,
            List<Long> idsPrevia,
            Supplier<T> mudanca,
            long quem);
}
