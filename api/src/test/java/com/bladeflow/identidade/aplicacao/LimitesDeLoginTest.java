package com.bladeflow.identidade.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bladeflow.compartilhado.limites.LimiteExcedidoException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Teto de verificações Argon2 simultâneas: protege CPU e memória da VPS (P31). */
class LimitesDeLoginTest {

    @Test
    void deveRecusarAQuintaVerificacaoSimultaneaDepoisDeEsperar() throws Exception {
        LimitesDeLogin limites = new LimitesDeLogin(null);
        CountDownLatch ocupadas = new CountDownLatch(LimitesDeLogin.VERIFICACOES_SIMULTANEAS);
        CountDownLatch liberar = new CountDownLatch(1);

        List<Future<Boolean>> emAndamento = new ArrayList<>();
        try (ExecutorService executor =
                Executors.newFixedThreadPool(LimitesDeLogin.VERIFICACOES_SIMULTANEAS)) {
            for (int i = 0; i < LimitesDeLogin.VERIFICACOES_SIMULTANEAS; i++) {
                emAndamento.add(
                        executor.submit(() ->
                                limites.noTetoDeArgon2(() -> {
                                    ocupadas.countDown();
                                    aguardar(liberar);
                                    return true;
                                })));
            }
            assertThat(ocupadas.await(5, TimeUnit.SECONDS)).isTrue();

            long inicio = System.nanoTime();
            assertThatThrownBy(() -> limites.noTetoDeArgon2(() -> true))
                    .isInstanceOf(LimiteExcedidoException.class);
            assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio))
                    .isGreaterThanOrEqualTo(1900);

            liberar.countDown();
            for (Future<Boolean> verificacao : emAndamento) {
                assertThat(verificacao.get(5, TimeUnit.SECONDS)).isTrue();
            }
        }
        assertThat(limites.noTetoDeArgon2(() -> true)).isTrue();
    }

    private static void aguardar(CountDownLatch trava) {
        try {
            trava.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        }
    }
}
