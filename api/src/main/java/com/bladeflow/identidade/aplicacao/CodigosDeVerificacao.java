package com.bladeflow.identidade.aplicacao;

import com.bladeflow.identidade.dominio.CodigoVerificacao;
import com.bladeflow.identidade.dominio.Proposito;
import com.bladeflow.identidade.infra.CodigoVerificacaoRepository;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gera, grava e confere códigos de 6 dígitos (P19, ADR-0017). No banco fica só o HMAC-SHA256 com o
 * segredo do servidor; vale só o mais recente, por 5 minutos, com 5 tentativas.
 */
@Component
class CodigosDeVerificacao {

    static final Duration VALIDADE = Duration.ofMinutes(5);

    private final SecureRandom aleatorio = new SecureRandom();
    private final CodigoVerificacaoRepository codigos;
    private final Clock relogio;
    private final SecretKeySpec chave;
    private final String hmacFicticio;

    CodigosDeVerificacao(
            CodigoVerificacaoRepository codigos, PropriedadesSms propriedades, Clock relogio) {
        this.codigos = codigos;
        this.relogio = relogio;
        this.chave = new SecretKeySpec(segredo(propriedades), "HmacSHA256");
        this.hmacFicticio = hmac("000000");
    }

    /** Código novo para o usuário; os anteriores da mesma finalidade deixam de valer. */
    @Transactional(propagation = Propagation.MANDATORY)
    String novo(long usuarioId, String telefone, Proposito proposito) {
        String codigo = String.format("%06d", aleatorio.nextInt(1_000_000));
        Instant agora = Instant.now(relogio);
        codigos.invalidarAnteriores(usuarioId, proposito.name());
        codigos.save(
                CodigoVerificacao.novo(
                        usuarioId, telefone, proposito, hmac(codigo), agora, agora.plus(VALIDADE)));
        return codigo;
    }

    /**
     * Confere o código mais recente. A tentativa é gasta antes de comparar, por {@code UPDATE}
     * condicional, e o uso é único (ADR-0012). Quem chama não pode desfazer a tentativa ao recusar.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean conferir(long usuarioId, Proposito proposito, String informado) {
        Optional<CodigoVerificacao> atual =
                codigos.findFirstByUsuarioIdAndPropositoOrderByCriadoEmDescIdDesc(
                        usuarioId, proposito);
        if (atual.isEmpty()) {
            return recusarSemCodigo(informado);
        }
        long id = atual.get().getId();
        if (codigos.gastarTentativa(id, Instant.now(relogio)) == 0) {
            return false;
        }
        boolean confere =
                MessageDigest.isEqual(
                        atual.get().getCodigoHash().getBytes(StandardCharsets.US_ASCII),
                        hmac(informado).getBytes(StandardCharsets.US_ASCII));
        return confere && codigos.marcarUsado(id) == 1;
    }

    /**
     * Caminho da falha sem conta ou sem código: faz a mesma comparação de HMAC, para a CPU gasta
     * não diferenciar os casos. Sempre {@code false}.
     */
    boolean recusarSemCodigo(String informado) {
        MessageDigest.isEqual(
                hmacFicticio.getBytes(StandardCharsets.US_ASCII),
                hmac(informado).getBytes(StandardCharsets.US_ASCII));
        return false;
    }

    String hmac(String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chave);
            return HexFormat.of().formatHex(mac.doFinal(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", erro);
        }
    }

    private byte[] segredo(PropriedadesSms propriedades) {
        if (propriedades.temporario()) {
            byte[] gerado = new byte[32];
            aleatorio.nextBytes(gerado);
            return gerado;
        }
        String segredo = propriedades.segredo();
        if (segredo == null || segredo.strip().length() < PropriedadesSms.SEGREDO_MINIMO) {
            throw new IllegalStateException(
                    "BLADEFLOW_SMS_SEGREDO precisa de pelo menos "
                            + PropriedadesSms.SEGREDO_MINIMO
                            + " caracteres (gere com: openssl rand -base64 32)");
        }
        return segredo.strip().getBytes(StandardCharsets.UTF_8);
    }
}
