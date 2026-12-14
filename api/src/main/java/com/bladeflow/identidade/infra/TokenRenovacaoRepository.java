package com.bladeflow.identidade.infra;

import com.bladeflow.identidade.dominio.TokenRenovacao;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TokenRenovacaoRepository extends JpaRepository<TokenRenovacao, Long> {

    Optional<TokenRenovacao> findByTokenHash(String tokenHash);

    /**
     * Marca o uso só se o token ainda estiver livre, válido e não revogado (ADR-0012). Retorna 1
     * para quem usou primeiro; 0 para repetição, token vencido ou revogado.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value =
                    """
                    UPDATE token_renovacao SET usado_em = :agora
                    WHERE token_hash = :hash AND usado_em IS NULL AND revogado_em IS NULL
                      AND expira_em > :agora
                    """,
            nativeQuery = true)
    int marcarUso(@Param("hash") String hash, @Param("agora") Instant agora);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value =
                    "UPDATE token_renovacao SET revogado_em = :agora"
                            + " WHERE familia_id = :familia AND revogado_em IS NULL",
            nativeQuery = true)
    int revogarFamilia(@Param("familia") UUID familia, @Param("agora") Instant agora);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value =
                    "UPDATE token_renovacao SET revogado_em = :agora"
                            + " WHERE usuario_id = :usuario AND revogado_em IS NULL",
            nativeQuery = true)
    int revogarTodasDoUsuario(@Param("usuario") long usuario, @Param("agora") Instant agora);

    /** Troca de senha (P40): revoga as sessões do usuário, menos a família da sessão atual. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value =
                    "UPDATE token_renovacao SET revogado_em = :agora"
                            + " WHERE usuario_id = :usuario AND familia_id <> :atual"
                            + " AND revogado_em IS NULL",
            nativeQuery = true)
    int revogarOutrasDoUsuario(
            @Param("usuario") long usuario,
            @Param("atual") UUID familiaAtual,
            @Param("agora") Instant agora);

    /** Mantém tokens usados enquanto valem: são eles que revelam a reutilização (roubo). */
    @Modifying
    @Query(
            value =
                    "DELETE FROM token_renovacao WHERE expira_em < :limite OR revogado_em < :limite",
            nativeQuery = true)
    int apagarVencidos(@Param("limite") Instant limite);
}
