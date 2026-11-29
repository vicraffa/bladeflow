package com.bladeflow.cadastro.infra;

import com.bladeflow.cadastro.dominio.Unidade;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {

    List<Unidade> findAllByOrderByNomeAsc();

    List<Unidade> findAllByAtivaTrueOrderByNomeAsc();

    /** Trava a unidade até o fim da transação; vem antes da trava de barbeiro (ADR-0018). */
    @Query(value = "SELECT id FROM unidade WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> travar(@Param("id") long id);

    /** Transição condicional (ADR-0012): 1 se mudou, 0 se já estava assim. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = "UPDATE unidade SET ativa = :ativa WHERE id = :id AND ativa <> :ativa",
            nativeQuery = true)
    int mudarAtivacao(@Param("id") long id, @Param("ativa") boolean ativa);
}
