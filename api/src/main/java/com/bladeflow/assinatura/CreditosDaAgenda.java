package com.bladeflow.assinatura;

import com.bladeflow.assinatura.infra.AssinaturasJdbc;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Ciclo;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Saldo;
import com.bladeflow.assinatura.infra.PlanosJdbc;
import com.bladeflow.compartilhado.erro.ConflitoException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API pública do {@code assinatura} para a agenda (SPEC 4.4, P38, ADR-0025): o que a assinatura do
 * cliente cobre numa data, e a reserva e a devolução de crédito por {@code UPDATE} condicional
 * (CLAUDE.md, ARQUITETURA 5). Serviço ilimitado é coberto sem consumir saldo.
 */
@Service
public class CreditosDaAgenda {

    /** {@code disponivel} nulo = ilimitado. */
    public record SaldoDoServico(long saldoId, Integer disponivel) {}

    public record Cobertura(
            long assinaturaId,
            long cicloId,
            int maxAgendamentosFuturos,
            Map<Long, SaldoDoServico> porServico) {}

    private final AssinaturasJdbc assinaturas;
    private final PlanosJdbc planos;
    private final JdbcTemplate jdbc;

    CreditosDaAgenda(AssinaturasJdbc assinaturas, PlanosJdbc planos, JdbcTemplate jdbc) {
        this.assinaturas = assinaturas;
        this.planos = planos;
        this.jdbc = jdbc;
    }

    /**
     * Assinatura ATIVA com um ciclo que cobre a data (inclusive o futuro já pago e com cancelamento
     * agendado). Vazio = tudo avulso.
     */
    @Transactional(readOnly = true)
    public Optional<Cobertura> cobertura(long clienteId, LocalDate data) {
        return assinaturas
                .ativaDoCliente(clienteId)
                .flatMap(a -> {
                    Optional<Ciclo> ciclo =
                            assinaturas.ciclos(a.id()).stream()
                                    .filter(c ->
                                            !data.isBefore(c.inicio()) && data.isBefore(c.fim()))
                                    .findFirst();
                    return ciclo.map(c -> {
                        List<Saldo> saldos = assinaturas.saldos(List.of(c.id()));
                        int max =
                                planos.porId(a.planoId())
                                        .map(PlanosJdbc.Plano::maxAgendamentosFuturos)
                                        .orElse(0);
                        return new Cobertura(
                                a.id(),
                                c.id(),
                                max,
                                saldos.stream()
                                        .collect(
                                                Collectors.toMap(
                                                        Saldo::servicoId,
                                                        s ->
                                                                new SaldoDoServico(
                                                                        s.id(),
                                                                        s.total() == null
                                                                                ? null
                                                                                : s.total()
                                                                                        - s
                                                                                                .usada()))));
                    });
                });
    }

    /** Reserva 1 crédito; ilimitado não consome. Sem saldo → 409 {@code SALDO_INSUFICIENTE}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reservar(long saldoId) {
        int mudou =
                jdbc.update(
                        """
                        UPDATE saldo_ciclo SET quantidade_usada = quantidade_usada + 1
                        WHERE id = ? AND quantidade_total IS NOT NULL
                          AND quantidade_usada < quantidade_total
                        """,
                        saldoId);
        if (mudou == 0 && !ilimitado(saldoId)) {
            throw new ConflitoException(
                    "SALDO_INSUFICIENTE",
                    "Os créditos deste serviço acabaram no ciclo. Fale com a barbearia.");
        }
    }

    /** Devolve 1 crédito (cancelamento com devolução); ilimitado não muda. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void devolver(long saldoId) {
        jdbc.update(
                "UPDATE saldo_ciclo SET quantidade_usada = quantidade_usada - 1"
                        + " WHERE id = ? AND quantidade_total IS NOT NULL AND quantidade_usada > 0",
                saldoId);
    }

    private boolean ilimitado(long saldoId) {
        return Boolean.TRUE.equals(
                jdbc.queryForObject(
                        "SELECT quantidade_total IS NULL FROM saldo_ciclo WHERE id = ?",
                        Boolean.class,
                        saldoId));
    }
}
