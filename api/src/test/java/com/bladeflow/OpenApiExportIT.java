package com.bladeflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Exporta o contrato para {@code pacotes/api-client/openapi.json} (ADR-0005). O arquivo é
 * versionado; o CI roda este teste e falha se o arquivo mudou sem ser commitado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class})
class OpenApiExportIT {

    private static final Path CONTRATO = Path.of("..", "pacotes", "api-client", "openapi.json");

    @Autowired MockMvc mvc;

    @Test
    void deveExportarOContratoOpenApi() throws Exception {
        String contrato =
                mvc.perform(get("/v3/api-docs"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        assertThat(contrato).contains("\"title\" : \"BladeFlow API\"");

        Files.createDirectories(CONTRATO.getParent());
        // Sempre LF, igual no Windows e no CI (o pretty printer usa o separador do sistema).
        String normalizado = contrato.replace("\r\n", "\n").strip() + "\n";
        Files.writeString(CONTRATO, normalizado, StandardCharsets.UTF_8);
    }
}
