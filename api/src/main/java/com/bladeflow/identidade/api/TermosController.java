package com.bladeflow.identidade.api;

import com.bladeflow.identidade.aplicacao.PropriedadesTermos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Versão atual dos termos, que o app mostra e envia no cadastro (LGPD, P32). Pública. */
@RestController
@Tag(name = "Configuração")
class TermosController {

    private final PropriedadesTermos termos;

    TermosController(PropriedadesTermos termos) {
        this.termos = termos;
    }

    @GetMapping("/v1/config/termos")
    @Operation(summary = "Versão atual dos termos de uso e da política de privacidade")
    TermosResponse termos() {
        return new TermosResponse(termos.versao());
    }

    record TermosResponse(String versao) {}
}
