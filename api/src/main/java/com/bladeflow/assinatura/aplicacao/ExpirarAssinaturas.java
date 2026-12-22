package com.bladeflow.assinatura.aplicacao;

import com.bladeflow.assinatura.infra.AssinaturasJdbc;
import com.bladeflow.compartilhado.Fuso;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Job de expiração (SPEC 4.6, ARQUITETURA: a cada hora): ATIVA sem ciclo que cubra hoje nem ciclo
 * futuro vira EXPIRADA, ou CANCELADA com cancelamento agendado. Nenhuma regra depende dele.
 */
@Component
public class ExpirarAssinaturas {

    private static final Logger log = LoggerFactory.getLogger(ExpirarAssinaturas.class);

    private final AssinaturasJdbc assinaturas;
    private final EncerramentoDeAssinatura encerramento;
    private final Clock relogio;

    ExpirarAssinaturas(
            AssinaturasJdbc assinaturas, EncerramentoDeAssinatura encerramento, Clock relogio) {
        this.assinaturas = assinaturas;
        this.encerramento = encerramento;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 5 * * * *", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "assinatura-expirar", lockAtMostFor = "PT30M")
    @Transactional
    public void agendado() {
        executar();
    }

    /**
     * @return quantas foram encerradas
     */
    @Transactional
    public int executar() {
        LocalDate hoje = LocalDate.ofInstant(relogio.instant(), Fuso.SAO_PAULO);
        List<Long> vencidas = assinaturas.ativasVencidas(hoje);
        int encerradas = 0;
        for (long id : vencidas) {
            var assinatura = assinaturas.travar(id).orElseThrow();
            if ("ATIVA".equals(assinatura.status())
                    && encerramento.seVencida(assinatura, hoje, null)) {
                encerradas++;
            }
        }
        if (encerradas > 0) {
            log.info("assinaturas encerradas pelo job quantidade={}", encerradas);
        }
        return encerradas;
    }
}
