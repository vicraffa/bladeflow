package com.bladeflow.cadastro.infra;

import com.bladeflow.cadastro.dominio.Barbeiro;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BarbeiroRepository extends JpaRepository<Barbeiro, Long> {

    boolean existsByUsuarioId(long usuarioId);

    Optional<Barbeiro> findByUsuarioId(long usuarioId);

    boolean existsByUnidadeIdAndAtivoTrue(long unidadeId);

    List<Barbeiro> findAllByOrderByIdAsc();

    List<Barbeiro> findAllByUnidadeIdOrderByIdAsc(long unidadeId);

    /** Trava o barbeiro até o fim da transação, como a agenda faz ao reservar (SPEC 6.2). */
    @Query(value = "SELECT id FROM barbeiro WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> travar(@Param("id") long id);

    /** Transição condicional (ADR-0012): 1 se mudou, 0 se já estava assim. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = "UPDATE barbeiro SET ativo = :ativo WHERE id = :id AND ativo <> :ativo",
            nativeQuery = true)
    int mudarAtivacao(@Param("id") long id, @Param("ativo") boolean ativo);
}
