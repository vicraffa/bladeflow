package com.bladeflow.cadastro.infra;

import com.bladeflow.cadastro.dominio.Bloqueio;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BloqueioRepository extends JpaRepository<Bloqueio, Long> {

    /** Bloqueios que tocam o período {@code [de, ate)}. */
    List<Bloqueio> findAllByBarbeiroIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
            long barbeiroId, Instant ate, Instant de);

    List<Bloqueio> findAllByBarbeiroIdAndFimGreaterThanOrderByInicioAsc(
            long barbeiroId, Instant agora);
}
