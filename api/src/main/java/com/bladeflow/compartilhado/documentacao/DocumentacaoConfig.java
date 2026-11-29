package com.bladeflow.compartilhado.documentacao;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadados do contrato OpenAPI (ADR-0005). O arquivo {@code pacotes/api-client/openapi.json} é
 * gerado pelo OpenApiExportIT e versionado; o CI falha se ele não acompanhar o código.
 */
@Configuration(proxyBeanMethods = false)
class DocumentacaoConfig {

    @Bean
    OpenAPI contrato() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("BladeFlow API")
                                .version("v1")
                                .description(
                                        "API do painel e do app da barbearia. Erros em Problem"
                                                + " Details com o campo codigo."));
    }
}
