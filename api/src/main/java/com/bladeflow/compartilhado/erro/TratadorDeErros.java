package com.bladeflow.compartilhado.erro;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, erro.getCodigo(), erro.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException erro) {
        return problema(HttpStatus.CONFLICT, erro.getCodigo(), erro.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception erro) {
        log.error("erro inesperado", erro);
        return problema(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERRO_INTERNO",
                "Não foi possível concluir. Tente de novo.");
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
