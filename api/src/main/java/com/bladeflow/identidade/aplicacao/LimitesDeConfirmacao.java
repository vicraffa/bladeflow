package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.limites.Limitador;
import com.bladeflow.compartilhado.limites.LimiteExcedidoException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Limites das confirmações por código (cadastro e recuperação), checados antes de qualquer consulta
 * e iguais para número com e sem conta (ADR-0017). Sem eles, sondagens repetidas poderiam separar
 * números com conta pelo tempo de resposta.
 *
 * <ul>
 *   <li>por IP: 20 confirmações por minuto;
 *   <li>por telefone: 5 falhas em 15 minutos bloqueiam o número; acerto não conta.
 * </ul>
 */
@Component
class LimitesDeConfirmacao {

    private static final String MENSAGEM = "Muitas tentativas. Tente de novo em alguns minutos.";

    static final BucketConfiguration POR_IP =
            BucketConfiguration.builder()
                    .addLimit(
                            Bandwidth.builder()
                                    .capacity(20)
                                    .refillGreedy(20, Duration.ofMinutes(1))
                                    .build())
                    .build();

    static final BucketConfiguration FALHAS_POR_TELEFONE =
            BucketConfiguration.builder()
                    .addLimit(
                            Bandwidth.builder()
                                    .capacity(5)
                                    .refillIntervally(5, Duration.ofMinutes(15))
                                    .build())
                    .build();

    private final Limitador limitador;

    LimitesDeConfirmacao(Limitador limitador) {
        this.limitador = limitador;
    }

    /** Gasta uma tentativa do IP e confere o bloqueio do telefone; 429 se algum acabou. */
    void conferir(String ip, String telefone) {
        limitador.consumir("confirmacao-ip", ip, POR_IP).ifPresent(LimitesDeConfirmacao::recusar);
        limitador
                .bloqueio("confirmacao-telefone", telefone, FALHAS_POR_TELEFONE)
                .ifPresent(LimitesDeConfirmacao::recusar);
    }

    void registrarFalha(String telefone) {
        limitador.registrar("confirmacao-telefone", telefone, FALHAS_POR_TELEFONE);
    }

    private static void recusar(Duration espera) {
        throw new LimiteExcedidoException(LimitesDeLogin.CODIGO, MENSAGEM, espera);
    }
}
