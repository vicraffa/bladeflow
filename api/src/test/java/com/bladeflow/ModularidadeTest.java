package com.bladeflow;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Um módulo só usa a API pública de outro, sem ciclos (ADR-0001, docs/ARQUITETURA.md seção 3). */
class ModularidadeTest {

    @Test
    void deveRespeitarAsFronteirasDosModulos() {
        ApplicationModules.of(BladeflowApplication.class).verify();
    }
}
