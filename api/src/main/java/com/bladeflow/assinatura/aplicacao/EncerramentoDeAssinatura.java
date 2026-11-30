package com.bladeflow.assinatura.aplicacao;

import com.bladeflow.assinatura.infra.AssinaturasJdbc;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Assinatura;
import com.bladeflow.compartilhado.Auditoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Encerra a assinatura ativa cujo último ciclo já terminou: EXPIRADA, ou CANCELADA quando havia
 * cancelamento agendado (SPEC 4.4, 4.6). Usado pela contratação, que não depende do job, e pelo job
 * de expiração. {@code UPDATE} condicional (ADR-0012).
 */
@Component
class EncerramentoDeAssinatura {

    private final AssinaturasJdbc assinaturas;
    private final Auditoria auditoria;
    private final Clock relogio;

    EncerramentoDeAssinatura(AssinaturasJdbc assinaturas, Auditoria auditoria, Clock relogio) {
        this.assinaturas = assinaturas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /**
     * @param quem nulo quando é o job
     * @return true se estava vencida (encerrada agora ou já antes)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean seVencida(Assinatura assinatura, LocalDate hoje, Long quem) {
        if (assinaturas.ciclos(assinatura.id()).getLast().fim().isAfter(hoje)) {
            return false;
        }
        if (assinaturas.encerrar(assinatura.id(), Instant.now(relogio)) == 1) {
            String status = assinatura.cancelamentoAgendado() ? "CANCELADA" : "EXPIRADA";
            auditoria.registrar(
                    "assinatura",
                    assinatura.id(),
                    "ASSINATURA_ENCERRADA",
                    Map.of("status", "ATIVA"),
                    Map.of("status", status),
                    null,
                    quem);
        }
        return true;
    }
}
