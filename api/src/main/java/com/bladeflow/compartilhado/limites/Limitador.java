package com.bladeflow.compartilhado.limites;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Limites de tentativa com estado no PostgreSQL (vale com mais de uma instância e sobrevive a
 * reinício). As chaves levam só o hash do valor (telefone, IP): nenhum dado pessoal na tabela.
 */
@Component
public class Limitador {

    private final ProxyManager<String> baldes;

    Limitador(ProxyManager<String> baldes) {
        this.baldes = baldes;
    }

    /** Gasta uma tentativa; se não houver, diz quanto esperar. */
    public Optional<Duration> consumir(
            String finalidade, String valor, BucketConfiguration limite) {
        ConsumptionProbe sonda = balde(finalidade, valor, limite).tryConsumeAndReturnRemaining(1);
        return sonda.isConsumed()
                ? Optional.empty()
                : Optional.of(Duration.ofNanos(sonda.getNanosToWaitForRefill()));
    }

    /** Sem gastar nada: se o limite já acabou, diz quanto esperar. */
    public Optional<Duration> bloqueio(
            String finalidade, String valor, BucketConfiguration limite) {
        var estimativa = balde(finalidade, valor, limite).estimateAbilityToConsume(1);
        return estimativa.canBeConsumed()
                ? Optional.empty()
                : Optional.of(Duration.ofNanos(estimativa.getNanosToWaitForRefill()));
    }

    /** Registra uma tentativa (ex.: falha de senha) sem bloquear quem chamou. */
    public void registrar(String finalidade, String valor, BucketConfiguration limite) {
        balde(finalidade, valor, limite).tryConsume(1);
    }

    private BucketProxy balde(String finalidade, String valor, BucketConfiguration limite) {
        return baldes.builder().build(finalidade + ":" + hash(valor), () -> limite);
    }

    private static String hash(String valor) {
        try {
            byte[] resumo =
                    MessageDigest.getInstance("SHA-256")
                            .digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível", erro);
        }
    }
}
