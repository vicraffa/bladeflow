package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.erro.IndisponivelException;
import com.bladeflow.compartilhado.limites.Limitador;
import com.bladeflow.compartilhado.limites.LimiteExcedidoException;
import com.bladeflow.identidade.dominio.Proposito;
import com.bladeflow.identidade.infra.CadastroJdbc;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Envio de SMS de verificação com os limites da P19 (ADR-0017):
 *
 * <ul>
 *   <li>por IP: 10 pedidos por hora (cadastro e recuperação somados);
 *   <li>por número: 1 a cada 60 s e 5 em 24 h;
 *   <li>teto: {@code bladeflow.sms.teto} SMS por dia de São Paulo; atingido, os envios param, cada
 *       ADMIN recebe um alerta e sai um log ERROR.
 * </ul>
 *
 * Os limites valem para todo pedido, exista ou não a conta: a resposta não revela quais números
 * estão cadastrados.
 */
@Component
class EnvioDeSms {

    private static final Logger log = LoggerFactory.getLogger(EnvioDeSms.class);
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    static final String LIMITE_ENVIO = "LIMITE_ENVIO";
    static final String ENVIO_INDISPONIVEL = "ENVIO_INDISPONIVEL";
    private static final String MENSAGEM_LIMITE = "Aguarde um pouco antes de pedir outro código.";
    private static final String MENSAGEM_INDISPONIVEL =
            "Não foi possível enviar o código agora. Tente mais tarde.";

    static final BucketConfiguration POR_IP =
            BucketConfiguration.builder()
                    .addLimit(
                            Bandwidth.builder()
                                    .capacity(10)
                                    .refillGreedy(10, Duration.ofHours(1))
                                    .build())
                    .build();

    static final BucketConfiguration POR_NUMERO =
            BucketConfiguration.builder()
                    .addLimit(
                            Bandwidth.builder()
                                    .capacity(1)
                                    .refillIntervally(1, Duration.ofSeconds(60))
                                    .build())
                    .addLimit(
                            Bandwidth.builder()
                                    .capacity(5)
                                    .refillIntervally(5, Duration.ofDays(1))
                                    .build())
                    .build();

    /** Um alerta do teto por dia. */
    private static final BucketConfiguration ALERTA_DO_TETO =
            BucketConfiguration.builder()
                    .addLimit(
                            Bandwidth.builder()
                                    .capacity(1)
                                    .refillIntervally(1, Duration.ofDays(2))
                                    .build())
                    .build();

    private final CanalVerificacao canal;
    private final CodigosDeVerificacao codigos;
    private final Limitador limitador;
    private final CadastroJdbc cadastro;
    private final Clock relogio;
    private final BucketConfiguration tetoDiario;

    EnvioDeSms(
            CanalVerificacao canal,
            CodigosDeVerificacao codigos,
            Limitador limitador,
            CadastroJdbc cadastro,
            PropriedadesSms propriedades,
            Clock relogio) {
        this.canal = canal;
        this.codigos = codigos;
        this.limitador = limitador;
        this.cadastro = cadastro;
        this.relogio = relogio;
        this.tetoDiario =
                BucketConfiguration.builder()
                        .addLimit(
                                Bandwidth.builder()
                                        .capacity(propriedades.teto())
                                        .refillIntervally(propriedades.teto(), Duration.ofDays(2))
                                        .build())
                        .build();
    }

    /**
     * Antes de qualquer trabalho: canal disponível, limites do IP e do número (gastam um pedido) e
     * teto do dia (só consulta). Canal desligado não grava nem gasta nada.
     */
    void conferirLimites(String telefone, String ip) {
        if (!canal.disponivel()) {
            throw indisponivel();
        }
        limitador.consumir("sms-ip", ip, POR_IP).ifPresent(EnvioDeSms::recusar);
        limitador.consumir("sms-numero", telefone, POR_NUMERO).ifPresent(EnvioDeSms::recusar);
        if (limitador.bloqueio("sms-teto", hoje().toString(), tetoDiario).isPresent()) {
            tetoAtingido();
        }
    }

    /** Gera o código, grava o HMAC e envia; na mesma transação de quem pediu. */
    @Transactional(propagation = Propagation.MANDATORY)
    void enviarCodigo(long usuarioId, String telefone, Proposito proposito) {
        String codigo = codigos.novo(usuarioId, telefone, proposito);
        enviar(
                telefone,
                "BladeFlow: seu código é " + codigo + ". Vale por 5 minutos. Não compartilhe.");
        log.info("código enviado usuario={} proposito={}", usuarioId, proposito);
    }

    /** SMS de orientação para quem tenta se cadastrar com um número que já tem conta (P32). */
    void enviarOrientacaoDeContaExistente(String telefone) {
        enviar(
                telefone,
                "BladeFlow: este número já tem conta. No app, toque em \"Esqueci minha senha\""
                        + " para entrar.");
        log.info("orientação de conta existente enviada");
    }

    private void enviar(String telefone, String mensagem) {
        if (limitador.consumir("sms-teto", hoje().toString(), tetoDiario).isPresent()) {
            tetoAtingido();
        }
        canal.enviar(telefone, mensagem);
    }

    /** O primeiro pedido recusado do dia avisa os ADMINs; os seguintes só recebem 503. */
    private void tetoAtingido() {
        LocalDate dia = hoje();
        Optional<Duration> jaAvisado =
                limitador.consumir("sms-teto-alerta", dia.toString(), ALERTA_DO_TETO);
        if (jaAvisado.isEmpty()) {
            int avisados =
                    cadastro.alertarAdmins(
                            "alerta-teto-sms",
                            dia,
                            "Envio de SMS suspenso hoje",
                            "O limite diário de SMS foi atingido. Cadastros e recuperações de"
                                    + " senha pelo app voltam amanhã.",
                            Instant.now(relogio));
            log.error("teto diário de SMS atingido; admins avisados={}", avisados);
        }
        throw indisponivel();
    }

    private LocalDate hoje() {
        return LocalDate.ofInstant(relogio.instant(), SAO_PAULO);
    }

    private static IndisponivelException indisponivel() {
        return new IndisponivelException(ENVIO_INDISPONIVEL, MENSAGEM_INDISPONIVEL);
    }

    private static void recusar(Duration espera) {
        throw new LimiteExcedidoException(LIMITE_ENVIO, MENSAGEM_LIMITE, espera);
    }
}
