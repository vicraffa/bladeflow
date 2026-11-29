package com.bladeflow.cadastro.infra;

import com.bladeflow.cadastro.dominio.Servico;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicoRepository extends JpaRepository<Servico, Long> {

    List<Servico> findAllByOrderByNomeAsc();

    List<Servico> findAllByAtivoTrueOrderByNomeAsc();

    /** Transição condicional (ADR-0012): 1 se mudou, 0 se já estava assim. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = "UPDATE servico SET ativo = :ativo WHERE id = :id AND ativo <> :ativo",
            nativeQuery = true)
    int mudarAtivacao(@Param("id") long id, @Param("ativo") boolean ativo);
}
