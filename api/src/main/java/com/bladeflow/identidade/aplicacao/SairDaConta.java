package com.bladeflow.identidade.aplicacao;

import com.bladeflow.identidade.infra.TokenRenovacaoRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logout: revoga a família de tokens da sessão (P18). Repetir não tem efeito (ADR-0012). O token de
 * acesso já emitido vale até expirar (no máximo 15 min); o painel apaga o cookie.
 */
@Service
public class SairDaConta {

    private final TokenRenovacaoRepository tokens;
    private final Clock relogio;

    SairDaConta(TokenRenovacaoRepository tokens, Clock relogio) {
        this.tokens = tokens;
        this.relogio = relogio;
    }

    @Transactional
    public void executar(UUID sessao) {
        tokens.revogarFamilia(sessao, Instant.now(relogio));
    }

    /** Encerra todas as sessões do usuário; usado ao desativar alguém (P18, tela Equipe). */
    @Transactional
    public void encerrarTodas(long usuarioId) {
        tokens.revogarTodasDoUsuario(usuarioId, Instant.now(relogio));
    }

    /** Encerra as sessões do usuário menos a atual; usado na troca de senha (P40). */
    @Transactional
    public void encerrarOutras(long usuarioId, UUID sessaoAtual) {
        tokens.revogarOutrasDoUsuario(usuarioId, sessaoAtual, Instant.now(relogio));
    }
}
