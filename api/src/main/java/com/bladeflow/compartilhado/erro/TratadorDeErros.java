package com.bladeflow.compartilhado.erro;

import com.bladeflow.compartilhado.limites.LimiteExcedidoException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte erros em Problem Details (RFC 9457) com o campo {@code codigo}. Nunca devolve stack
 * trace nem SQL; a mensagem técnica fica no log, só com ids.
 */
@RestControllerAdvice
class TratadorDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorDeErros.class);

    @ExceptionHandler(RegraNegocioException.class)
    ProblemDetail regraNegocio(RegraNegocioException erro) {
        ProblemDetail problema =
                problema(HttpStatus.UNPROCESSABLE_CONTENT, erro.getCodigo(), erro.getMessage());
        erro.getPropriedades().forEach(problema::setProperty);
        return problema;
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException erro) {
        return problema(HttpStatus.CONFLICT, erro.getCodigo(), erro.getMessage());
    }

    @ExceptionHandler(NaoEncontradoException.class)
    ProblemDetail naoEncontrado(NaoEncontradoException erro) {
        return problema(HttpStatus.NOT_FOUND, erro.getCodigo(), erro.getMessage());
    }

    /** Restrição do banco violada numa corrida: 409 com o código da restrição, ou 500. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail restricaoVioladaNoBanco(DataIntegrityViolationException erro) {
        return RestricoesDoBanco.traduzir(erro)
                .map(traducao ->
                        problema(HttpStatus.CONFLICT, traducao.codigo(), traducao.mensagem()))
                .orElseGet(() -> inesperado(erro));
    }

    @ExceptionHandler(IndisponivelException.class)
    ProblemDetail indisponivel(IndisponivelException erro) {
        return problema(HttpStatus.SERVICE_UNAVAILABLE, erro.getCodigo(), erro.getMessage());
    }

    @ExceptionHandler(NaoAutenticadoException.class)
    ProblemDetail naoAutenticado(NaoAutenticadoException erro) {
        return problema(HttpStatus.UNAUTHORIZED, erro.getCodigo(), erro.getMessage());
    }

    /** 429 com Retry-After em segundos (arredondado para cima, no mínimo 1). */
    @ExceptionHandler(LimiteExcedidoException.class)
    ResponseEntity<ProblemDetail> limiteExcedido(LimiteExcedidoException erro) {
        long segundos = Math.max(1, (erro.getEspera().toMillis() + 999) / 1000);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(segundos))
                .body(problema(HttpStatus.TOO_MANY_REQUESTS, erro.getCodigo(), erro.getMessage()));
    }

    @ExceptionHandler(EntradaInvalidaException.class)
    ProblemDetail entradaInvalida(EntradaInvalidaException erro) {
        ProblemDetail problema =
                problema(HttpStatus.BAD_REQUEST, "VALIDACAO", "Há campos inválidos.");
        problema.setProperty(
                "erros", List.of(Map.of("campo", erro.getCampo(), "mensagem", erro.getMessage())));
        return problema;
    }

    /** Perfil sem permissão num {@code @PreAuthorize}: 403, nunca 500. */
    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail semPermissao(AccessDeniedException erro) {
        return problema(
                HttpStatus.FORBIDDEN, "SEM_PERMISSAO", "Você não tem permissão para esta ação.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception erro) {
        log.error("erro inesperado", erro);
        return problema(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERRO_INTERNO",
                "Não foi possível concluir. Tente de novo.");
    }

    /**
     * Corpo que não é JSON válido ou com tipo errado (ex.: hora "25:00"): 400 {@code VALIDACAO}.
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException erro,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        return ResponseEntity.badRequest()
                .body(
                        problema(
                                HttpStatus.BAD_REQUEST,
                                "VALIDACAO",
                                "O corpo da requisição tem um formato inválido."));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException erro,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problema =
                problema(HttpStatus.BAD_REQUEST, "VALIDACAO", "Há campos inválidos.");
        List<Map<String, String>> erros =
                erro.getBindingResult().getFieldErrors().stream()
                        .map(campo ->
                                Map.of(
                                        "campo", campo.getField(),
                                        "mensagem", String.valueOf(campo.getDefaultMessage())))
                        .toList();
        problema.setProperty("erros", erros);
        return ResponseEntity.badRequest().body(problema);
    }

    private static ProblemDetail problema(HttpStatus status, String codigo, String mensagem) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, mensagem);
        problema.setProperty("codigo", codigo);
        return problema;
    }
}
