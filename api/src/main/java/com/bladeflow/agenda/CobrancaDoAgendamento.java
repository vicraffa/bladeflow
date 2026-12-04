package com.bladeflow.agenda;

import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API pública do {@code agenda} para o {@code pagamento} (SPEC 4.5, P39, ADR-0026): o que o
 * atendimento cobra e o desconto, que fica no agendamento. {@link #travar} trava a linha do
 * agendamento até o fim da transação; registrar pagamento, mudar desconto e mudar status passam
 * pela mesma trava, então não correm entre si.
 */
@Service
public class CobrancaDoAgendamento {

    /** Status em que o atendimento já aconteceu ou pode ter acontecido. */
    public enum Situacao {
        AGENDADO,
        NAO_ATUALIZADO,
        CONCLUIDO,
        NAO_COMPARECEU,
        CANCELADO
    }

    /**
     * @param avulsos soma dos preços gravados dos itens não cobertos pela assinatura
     */
    public record Cobranca(
            long agendamentoId,
            long unidadeId,
            Situacao situacao,
            Instant inicio,
            BigDecimal avulsos,
            BigDecimal desconto,
            String motivoDesconto) {

        /** Itens avulsos menos o desconto (SPEC 4.5). */
        public BigDecimal valorDevido() {
            return Dinheiro.normalizar(avulsos.subtract(desconto).max(BigDecimal.ZERO));
        }
    }

    private final JdbcTemplate jdbc;

    CobrancaDoAgendamento(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Trava o agendamento ({@code FOR UPDATE}) e devolve a cobrança; inexistente é 404. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Cobranca travar(long agendamentoId) {
        List<Long> travado =
                jdbc.queryForList(
                        "SELECT id FROM agendamento WHERE id = ? FOR UPDATE",
                        Long.class,
                        agendamentoId);
        if (travado.isEmpty()) {
            throw new NaoEncontradoException("Agendamento não encontrado.");
        }
        return ler(agendamentoId);
    }

    /** Leitura sem trava. */
    @Transactional(readOnly = true)
    public Optional<Cobranca> consultar(long agendamentoId) {
        return jdbc
                .queryForList("SELECT id FROM agendamento WHERE id = ?", Long.class, agendamentoId)
                .stream()
                .findFirst()
                .map(this::ler);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void alterarDesconto(long agendamentoId, BigDecimal desconto, String motivo) {
        jdbc.update(
                "UPDATE agendamento SET desconto = ?, motivo_desconto = ? WHERE id = ?",
                desconto,
                motivo,
                agendamentoId);
    }

    private Cobranca ler(long agendamentoId) {
        return jdbc.queryForObject(
                """
                SELECT a.id, a.unidade_id, a.status, a.inicio, a.desconto, a.motivo_desconto,
                       COALESCE((SELECT sum(i.preco_snapshot) FROM agendamento_item i
                                 WHERE i.agendamento_id = a.id AND i.saldo_ciclo_id IS NULL), 0)
                FROM agendamento a WHERE a.id = ?
                """,
                (linha, n) ->
                        new Cobranca(
                                linha.getLong(1),
                                linha.getLong(2),
                                Situacao.valueOf(linha.getString(3)),
                                linha.getTimestamp(4).toInstant(),
                                Dinheiro.normalizar(linha.getBigDecimal(7)),
                                Dinheiro.normalizar(linha.getBigDecimal(5)),
                                linha.getString(6)),
                agendamentoId);
    }
}
