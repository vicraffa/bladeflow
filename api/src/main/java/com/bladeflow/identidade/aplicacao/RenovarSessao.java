package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.erro.NaoAutenticadoException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.identidade.dominio.TokenRenovacao;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.TokenRenovacaoRepository;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca um token de renovação por um par novo (ADR-0013):
 *
 * <ol>
 *   <li>{@code UPDATE} condicional marca o uso; quem chega primeiro recebe o par novo.
 *   <li>Reuso dentro de 30 s (abas ou requisições em paralelo): recebe outro par da mesma família.
 *   <li>Reuso depois de 30 s: sinal de roubo; a família inteira é revogada.
 * </ol>
 *
 * A revogação é gravada mesmo com a resposta 401 ({@code noRollbackFor}).
 */
@Service
public class RenovarSessao {

    private static final Logger log = LoggerFactory.getLogger(RenovarSessao.class);

    private final TokenRenovacaoRepository tokens;
    private final UsuarioRepository usuarios;
    private final EmissaoDeSessao emissao;
    private final Clock relogio;

    RenovarSessao(
            TokenRenovacaoRepository tokens,
            UsuarioRepository usuarios,
            EmissaoDeSessao emissao,
            Clock relogio) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.emissao = emissao;
        this.relogio = relogio;
    }

    @Transactional(noRollbackFor = NaoAutenticadoException.class)
    public Sessao executar(String tokenRenovacao, Canal canalDaRequisicao) {
        Instant agora = Instant.now(relogio);
        String hash = EmissaoDeSessao.hash(tokenRenovacao);

        if (tokens.marcarUso(hash, agora) == 1) {
            return continuar(tokens.findByTokenHash(hash).orElseThrow(), canalDaRequisicao, agora);
        }

        TokenRenovacao token = tokens.findByTokenHash(hash).orElseThrow(RenovarSessao::invalida);
        if (!token.valido(agora)) {
            throw invalida();
        }
        if (token.usadoDentroDe(EmissaoDeSessao.JANELA_DE_TOLERANCIA, agora)) {
            return continuar(token, canalDaRequisicao, agora);
        }
        tokens.revogarFamilia(token.getFamiliaId(), agora);
        log.warn(
                "token de renovação reutilizado; sessão revogada usuario={}", token.getUsuarioId());
        throw invalida();
    }

    private Sessao continuar(TokenRenovacao usado, Canal canalDaRequisicao, Instant agora) {
        if (usado.getCanal() != canalDaRequisicao) {
            throw invalida();
        }
        Usuario usuario =
                usuarios.findById(usado.getUsuarioId())
                        .filter(Usuario::podeEntrar)
                        .orElseThrow(RenovarSessao::invalida);
        Instant fim =
                usado.getCanal() == Canal.APP
                        ? agora.plus(EmissaoDeSessao.DURACAO_APP)
                        : usado.getExpiraEm();
        return emissao.emitir(usuario, usado.getCanal(), usado.getFamiliaId(), fim, agora);
    }

    private static NaoAutenticadoException invalida() {
        return new NaoAutenticadoException(
                "SESSAO_INVALIDA", "Sua sessão terminou. Entre de novo.");
    }
}
