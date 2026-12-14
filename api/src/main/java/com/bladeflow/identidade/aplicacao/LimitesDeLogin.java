package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.limites.Limitador;
import com.bladeflow.compartilhado.limites.LimiteExcedidoException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Limites do login (P31, ADR-0016), checados <b>antes</b> do Argon2:
 *
 * <ul>
 *   <li>por IP: 20 tentativas por minuto;
 *   <li>por telefone: 5 falhas em 15 minutos bloqueiam esse telefone (vale também para telefone
 *       inexistente, para não revelar quais existem); login certo não conta;
 *   <li>no máximo 4 verificações Argon2 ao mesmo tempo (CPU e memória da VPS); quem passar disso
 *       espera até 2 s e depois recebe 429.
 * </ul>
 */
@Component
class LimitesDeLogin {

    static final String CODIGO = "LIMITE_TENTATIVAS";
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

    static final int VERIFICACOES_SIMULTANEAS = 4;
    private static final Duration ESPERA_MAXIMA = Duration.ofSeconds(2);

    private final Limitador limitador;
    private final Semaphore verificacoes = new Semaphore(VERIFICACOES_SIMULTANEAS, true);

    LimitesDeLogin(Limitador limitador) {
        this.limitador = limitador;
    }

    /** Gasta uma tentativa do IP; 429 se acabou. */
    void conferirIp(String ip) {
        limitador.consumir("login-ip", ip, POR_IP).ifPresent(LimitesDeLogin::recusar);
    }

    /** 429 se o telefone já está bloqueado por falhas; não gasta nada. */
    void conferirTelefone(String telefone) {
        limitador
                .bloqueio("login-telefone", telefone, FALHAS_POR_TELEFONE)
                .ifPresent(LimitesDeLogin::recusar);
    }

    void registrarFalha(String telefone) {
        limitador.registrar("login-telefone", telefone, FALHAS_POR_TELEFONE);
    }

    /**
     * Troca de senha (P40): 429 se o usuário já errou a senha atual 5 vezes em 15 minutos. Balde
     * por usuário, separado do login: quem tem uma sessão roubada não bloqueia o login do dono.
     */
    void conferirTrocaDeSenha(long usuarioId) {
        limitador
                .bloqueio("troca-senha", Long.toString(usuarioId), FALHAS_POR_TELEFONE)
                .ifPresent(LimitesDeLogin::recusar);
    }

    void registrarFalhaNaTrocaDeSenha(long usuarioId) {
        limitador.registrar("troca-senha", Long.toString(usuarioId), FALHAS_POR_TELEFONE);
    }

    /**
     * Executa o trabalho de Argon2 (conferir ou gerar hash de senha) dentro do teto de execuções
     * simultâneas; também usado no cadastro e na redefinição de senha.
     */
    <T> T noTetoDeArgon2(Supplier<T> verificacao) {
        boolean liberado;
        try {
            liberado = verificacoes.tryAcquire(ESPERA_MAXIMA.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new LimiteExcedidoException(CODIGO, MENSAGEM, ESPERA_MAXIMA);
        }
        if (!liberado) {
            throw new LimiteExcedidoException(CODIGO, MENSAGEM, ESPERA_MAXIMA);
        }
        try {
            return verificacao.get();
        } finally {
            verificacoes.release();
        }
    }

    private static void recusar(Duration espera) {
        throw new LimiteExcedidoException(CODIGO, MENSAGEM, espera);
    }
}
