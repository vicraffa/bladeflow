package com.bladeflow.compartilhado.documentacao;

import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.HandlerMethod;

/**
 * Metadados do contrato OpenAPI (ADR-0005). O arquivo {@code pacotes/api-client/openapi.json} é
 * gerado pelo OpenApiExportIT e versionado; o CI falha se ele não acompanhar o código.
 *
 * <p>O contrato gera os tipos dos fronts, então toda operação sai completa (regressão coberta por
 * {@code OpenApiExportIT}):
 *
 * <ul>
 *   <li>{@link UsuarioAutenticado} vem do token, não é parâmetro da requisição;
 *   <li>erros (4xx e 5xx) são {@code application/problem+json} com {@link ProblemDetail};
 *   <li>a resposta de sucesso é inferida do tipo de retorno quando a rota só declara erros.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
class DocumentacaoConfig {

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String JSON = "application/json";

    static {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(UsuarioAutenticado.class);
    }

    /** Schemas referenciados pelas respostas inferidas; entram nos components no fim. */
    private final Map<String, Schema<?>> schemasInferidos = new ConcurrentHashMap<>();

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

    @Bean
    OperationCustomizer respostasCompletas() {
        return (operacao, metodo) -> {
            ApiResponses respostas = operacao.getResponses();
            if (respostas == null) {
                respostas = new ApiResponses();
                operacao.setResponses(respostas);
            }
            respostas.forEach((codigo, resposta) -> {
                if (codigo.startsWith("4") || codigo.startsWith("5")) {
                    resposta.setContent(conteudo(PROBLEM_JSON, ref("ProblemDetail")));
                }
            });
            if (respostas.keySet().stream().noneMatch(codigo -> codigo.startsWith("2"))) {
                respostas.addApiResponse(codigoDeSucesso(metodo), sucessoInferido(metodo));
            }
            // Sem corpo (ResponseEntity<Void>), o springdoc infere 200; a rota responde 204.
            if (corpo(metodo.getReturnType().getGenericParameterType()) == null
                    && respostas.containsKey("200")
                    && !respostas.containsKey("204")) {
                ApiResponse inferida = respostas.remove("200");
                respostas.addApiResponse("204", inferida.content(null));
            }
            return operacao;
        };
    }

    @Bean
    OpenApiCustomizer componentesDasRespostas() {
        return contrato -> {
            Components componentes = contrato.getComponents();
            if (componentes == null) {
                componentes = new Components();
                contrato.setComponents(componentes);
            }
            ResolvedSchema problema =
                    ModelConverters.getInstance()
                            .resolveAsResolvedSchema(new AnnotatedType(ProblemDetail.class));
            componentes.addSchemas("ProblemDetail", problema.schema);
            for (Map.Entry<String, Schema<?>> schema : schemasInferidos.entrySet()) {
                if (componentes.getSchemas() == null
                        || !componentes.getSchemas().containsKey(schema.getKey())) {
                    componentes.addSchemas(schema.getKey(), schema.getValue());
                }
            }
        };
    }

    private ApiResponse sucessoInferido(HandlerMethod metodo) {
        Type tipo = corpo(metodo.getReturnType().getGenericParameterType());
        ApiResponse resposta = new ApiResponse().description("Sucesso");
        if (tipo == null) {
            return resposta;
        }
        ResolvedSchema resolvido =
                ModelConverters.getInstance()
                        .resolveAsResolvedSchema(new AnnotatedType(tipo).resolveAsRef(true));
        if (resolvido == null || resolvido.schema == null) {
            return resposta;
        }
        if (resolvido.referencedSchemas != null) {
            resolvido.referencedSchemas.forEach(
                    (nome, schema) -> schemasInferidos.putIfAbsent(nome, schema));
        }
        return resposta.content(conteudo(JSON, resolvido.schema));
    }

    /** Código de sucesso: o do {@code @ResponseStatus}; sem corpo, 204; senão 200. */
    private static String codigoDeSucesso(HandlerMethod metodo) {
        ResponseStatus status =
                AnnotatedElementUtils.findMergedAnnotation(
                        metodo.getMethod(), ResponseStatus.class);
        if (status != null) {
            return Integer.toString(status.code().value());
        }
        Type tipo = corpo(metodo.getReturnType().getGenericParameterType());
        return Integer.toString((tipo == null ? HttpStatus.NO_CONTENT : HttpStatus.OK).value());
    }

    /** Tipo do corpo da resposta: desembrulha {@code ResponseEntity}; {@code null} = sem corpo. */
    private static Type corpo(Type retorno) {
        if (retorno == void.class || retorno == Void.class) {
            return null;
        }
        if (retorno instanceof ParameterizedType parametrizado
                && parametrizado.getRawType() == ResponseEntity.class) {
            Type interno = parametrizado.getActualTypeArguments()[0];
            return interno == Void.class ? null : interno;
        }
        return retorno;
    }

    private static Schema<?> ref(String nome) {
        return new Schema<>().$ref("#/components/schemas/" + nome);
    }

    private static Content conteudo(String tipo, Schema<?> schema) {
        return new Content().addMediaType(tipo, new MediaType().schema(schema));
    }
}
