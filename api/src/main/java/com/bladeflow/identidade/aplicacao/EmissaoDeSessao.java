package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.compartilhado.seguranca.EmissorDeToken;
import com.bladeflow.compartilhado.seguranca.EmissorDeToken.TokenDeAcesso;
import com.bladeflow.identidade.dominio.TokenRenovacao;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.TokenRenovacaoRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Emite o par de tokens de uma sessão: o JWT de acesso e um token de renovação novo na família
 * informada (P18, ADR-0013).
 */
@Component
class EmissaoDeSessao {

    /** App: 30 dias contados de cada renovação (deslizante). */
    static final Duration DURACAO_APP = Duration.ofDays(30);

    /** Painel: 12 horas contadas do login (fixa); a renovação não estende. */
    static final Duration DURACAO_PAINEL = Duration.ofHours(12);

    /** Reuso de um token já trocado dentro desta janela não é tratado como roubo. */
    static final Duration JANELA_DE_TOLERANCIA = Duration.ofSeconds(30);

    private final SecureRandom aleatorio = new SecureRandom();
    private final EmissorDeToken emissor;
    private final TokenRenovacaoRepository tokens;

    EmissaoDeSessao(EmissorDeToken emissor, TokenRenovacaoRepository tokens) {
        this.emissor = emissor;
        this.tokens = tokens;
    }

    @Transactional
    Sessao emitir(
            Usuario usuario, Canal canal, UUID familia, Instant renovacaoExpiraEm, Instant agora) {
        String tokenRenovacao = gerarToken();
        tokens.save(
                TokenRenovacao.novo(
                        usuario.getId(),
                        familia,
                        hash(tokenRenovacao),
                        canal,
                        agora,
                        renovacaoExpiraEm));
        TokenDeAcesso acesso = emissor.emitir(usuario.getId(), usuario.getPerfis(), canal, familia);
        return new Sessao(
                canal,
                acesso.valor(),
                acesso.expiraEm(),
                Duration.between(agora, acesso.expiraEm()),
                tokenRenovacao,
                renovacaoExpiraEm,
                Duration.between(agora, renovacaoExpiraEm));
    }

    static Instant fimDaSessaoNova(Canal canal, Instant agora) {
        return agora.plus(canal == Canal.APP ? DURACAO_APP : DURACAO_PAINEL);
    }

    private String gerarToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] resumo =
                    MessageDigest.getInstance("SHA-256")
                            .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível", erro);
        }
    }
}
