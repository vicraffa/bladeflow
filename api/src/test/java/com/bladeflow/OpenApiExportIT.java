package com.bladeflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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
    @Autowired JsonMapper json;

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

    /**
     * Regressão (achado pelo subagente do painel ao gerar o cliente TypeScript): o contrato é o que
     * os fronts usam para gerar tipos, então toda operação precisa estar completa.
     */
    @Test
    void contratoCompletoParaGerarOsClientes() throws Exception {
        JsonNode raiz =
                json.readTree(
                        mvc.perform(get("/v3/api-docs"))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(StandardCharsets.UTF_8));

        List<String> semSucesso = new ArrayList<>();
        List<String> comUsuario = new ArrayList<>();
        List<String> semTipo = new ArrayList<>();
        List<String> erroSemProblemDetails = new ArrayList<>();
        for (Map.Entry<String, JsonNode> caminho : raiz.get("paths").properties()) {
            for (Map.Entry<String, JsonNode> operacao : caminho.getValue().properties()) {
                String nome = operacao.getKey().toUpperCase() + " " + caminho.getKey();
                JsonNode respostas = operacao.getValue().path("responses");
                if (operacao.getKey().equals("delete") && respostas.has("200")) {
                    semSucesso.add(nome + " (DELETE sem corpo responde 204, não 200)");
                }
                if (respostas.propertyNames().stream().noneMatch(c -> c.startsWith("2"))) {
                    semSucesso.add(nome);
                }
                for (JsonNode parametro : operacao.getValue().path("parameters")) {
                    if (parametro.path("name").asString().equals("usuario")) {
                        comUsuario.add(nome);
                    }
                }
                for (Map.Entry<String, JsonNode> resposta : respostas.properties()) {
                    JsonNode conteudo = resposta.getValue().path("content");
                    if (conteudo.has("*/*")) {
                        semTipo.add(nome + " " + resposta.getKey());
                    }
                    boolean erro =
                            resposta.getKey().startsWith("4") || resposta.getKey().startsWith("5");
                    if (erro
                            && !conteudo.path("application/problem+json")
                                    .path("schema")
                                    .path("$ref")
                                    .asString()
                                    .endsWith("/ProblemDetail")) {
                        erroSemProblemDetails.add(nome + " " + resposta.getKey());
                    }
                }
            }
        }

        assertThat(semSucesso).as("operações sem resposta 2xx").isEmpty();
        assertThat(comUsuario).as("parâmetro interno 'usuario' no contrato").isEmpty();
        assertThat(semTipo).as("respostas com media type */*").isEmpty();
        assertThat(erroSemProblemDetails).as("erros sem Problem Details").isEmpty();
    }
}
