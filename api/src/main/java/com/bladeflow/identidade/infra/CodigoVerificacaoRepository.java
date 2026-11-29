package com.bladeflow.identidade.infra;

import com.bladeflow.identidade.dominio.CodigoVerificacao;
import com.bladeflow.identidade.dominio.Proposito;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * As atualizações não limpam o contexto de persistência: o caso de uso continua usando o {@code
 * Usuario} já carregado na mesma transação.
 */
public interface CodigoVerificacaoRepository extends JpaRepository<CodigoVerificacao, Long> {

    /** Vale só o código mais recente do usuário para a finalidade. */
    Optional<CodigoVerificacao> findFirstByUsuarioIdAndPropositoOrderByCriadoEmDescIdDesc(
            long usuarioId, Proposito proposito);

    /** Um código novo invalida os anteriores ainda livres. */
    @Modifying(flushAutomatically = true)
    @Query(
            value =
                    "UPDATE codigo_verificacao SET usado = true"
                            + " WHERE usuario_id = :usuario AND proposito = :proposito AND NOT usado",
            nativeQuery = true)
    int invalidarAnteriores(@Param("usuario") long usuario, @Param("proposito") String proposito);

    /**
     * Gasta uma tentativa só se o código ainda vale (ADR-0012). Retorna 0 quando as tentativas
     * acabaram, o código venceu ou já foi usado: aí nem se compara o código.
     */
    @Modifying(flushAutomatically = true)
    @Query(
            value =
                    """
                    UPDATE codigo_verificacao SET tentativas = tentativas + 1
                    WHERE id = :id AND tentativas < 5 AND NOT usado AND expira_em > :agora
                    """,
            nativeQuery = true)
    int gastarTentativa(@Param("id") long id, @Param("agora") Instant agora);

    /** Uso único: 1 para quem usou primeiro, 0 para a repetição. */
    @Modifying(flushAutomatically = true)
    @Query(
            value = "UPDATE codigo_verificacao SET usado = true WHERE id = :id AND NOT usado",
            nativeQuery = true)
    int marcarUsado(@Param("id") long id);
}
