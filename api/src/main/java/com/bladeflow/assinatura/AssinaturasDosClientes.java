package com.bladeflow.assinatura;

import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * API pública do {@code assinatura} para a lista de clientes da recepção (ADR-0027): a situação da
 * assinatura de cada cliente, calculada pelas datas do ciclo, sem depender do job.
 */
@Service
public class AssinaturasDosClientes {

    /**
     * {@code situacao}: A_VENCER, VENCE_AMANHA, VENCE_HOJE, RENOVADA, CANCELAMENTO_AGENDADO,
     * EXPIRADA ou CANCELADA.
     */
    public record AssinaturaDoCliente(
            long id, String situacao, String planoNome, LocalDate validoAte) {}

    private final ConsultasDeAssinatura consultas;

    AssinaturasDosClientes(ConsultasDeAssinatura consultas) {
        this.consultas = consultas;
    }

    /** A ativa ou a mais recente de cada cliente; quem nunca assinou fica fora do mapa. */
    public Map<Long, AssinaturaDoCliente> porCliente(Collection<Long> clienteIds) {
        return consultas.resumos(clienteIds).entrySet().stream()
                .collect(
                        Collectors.toMap(
                                Map.Entry::getKey,
                                e ->
                                        new AssinaturaDoCliente(
                                                e.getValue().id(),
                                                e.getValue().situacao().name(),
                                                e.getValue().planoNome(),
                                                e.getValue().validoAte())));
    }
}
