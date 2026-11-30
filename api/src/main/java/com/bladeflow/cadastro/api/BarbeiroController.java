package com.bladeflow.cadastro.api;

import com.bladeflow.cadastro.AgendaFutura;
import com.bladeflow.cadastro.api.Formatos.IntervaloJson;
import com.bladeflow.cadastro.api.Formatos.IntervaloResposta;
import com.bladeflow.cadastro.aplicacao.ConsultasDoCadastro;
import com.bladeflow.cadastro.aplicacao.ConsultasDoCadastro.BarbeiroDetalhado;
import com.bladeflow.cadastro.aplicacao.ConsultasDoCadastro.BarbeiroVisto;
import com.bladeflow.cadastro.aplicacao.GestaoDeBarbeiros;
import com.bladeflow.cadastro.aplicacao.GestaoDeBarbeiros.BarbeiroCriado;
import com.bladeflow.cadastro.aplicacao.GestaoDeBarbeiros.PrecoInformado;
import com.bladeflow.cadastro.dominio.Barbeiro;
import com.bladeflow.cadastro.dominio.Bloqueio;
import com.bladeflow.cadastro.dominio.Intervalo;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Barbeiros: conta, serviços e preços, jornada, alocação, inativação e bloqueios (SPEC 3.1, P14,
 * P33). Escrita só ADMIN; a lista com serviços e preços é para qualquer autenticado (o app).
 */
@RestController
@Tag(name = "Cadastro")
class BarbeiroController {

    private static final String IDS_PREVIA =
            "Ids da prévia confirmados pelo admin; obrigatório quando há agendamentos afetados"
                    + " (lista diferente → 422 CONFIRMACAO_NECESSARIA com afetados)";

    private final GestaoDeBarbeiros gestao;
    private final ConsultasDoCadastro consultas;
    private final AgendaFutura agendaFutura;

    BarbeiroController(
            GestaoDeBarbeiros gestao, ConsultasDoCadastro consultas, AgendaFutura agendaFutura) {
        this.gestao = gestao;
        this.consultas = consultas;
        this.agendaFutura = agendaFutura;
    }

    @GetMapping("/v1/barbeiros")
    @Operation(summary = "Barbeiros com serviços e preços (inativos só para o ADMIN)")
    List<BarbeiroResposta> listar(
            @RequestParam(required = false) Long unidadeId,
            @RequestParam(defaultValue = "false") boolean incluirInativos,
            UsuarioAutenticado usuario) {
        return consultas.barbeiros(unidadeId, incluirInativos && usuario.tem(Perfil.ADMIN)).stream()
                .map(BarbeiroResposta::de)
                .toList();
    }

    @GetMapping("/v1/barbeiros/{id}")
    @Operation(summary = "Detalhe do barbeiro com jornada e bloqueios futuros (ADMIN)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    BarbeiroDetalheResposta detalhe(@PathVariable long id) {
        return BarbeiroDetalheResposta.de(consultas.barbeiro(id));
    }

    @PostMapping("/v1/barbeiros")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Criar barbeiro (ADMIN)",
            description =
                    "Telefone com conta: a conta ganha o perfil BARBEIRO (contaExistente). Sem"
                            + " conta: nasce uma sem senha, com primeiro acesso pela recuperação.")
    @ApiResponse(responseCode = "409", description = "CONTA_DESATIVADA ou JA_E_BARBEIRO")
    @ApiResponse(responseCode = "422", description = "UNIDADE_INATIVA")
    BarbeiroCriado criar(@RequestBody BarbeiroRequest pedido, UsuarioAutenticado usuario) {
        if (pedido.unidadeId() == null) {
            throw new EntradaInvalidaException("unidadeId", "Escolha a unidade.");
        }
        return gestao.criar(
                pedido.nome(), pedido.telefone(), pedido.unidadeId(), usuario.usuarioId());
    }

    @PutMapping("/v1/barbeiros/{id}/servicos")
    @Operation(summary = "Substituir os serviços que o barbeiro faz, com o preço dele (ADMIN)")
    @ApiResponse(responseCode = "422", description = "SERVICO_INATIVO ou BARBEIRO_INATIVO")
    BarbeiroResposta servicos(
            @PathVariable long id,
            @RequestBody List<PrecoRequest> precos,
            UsuarioAutenticado usuario) {
        if (precos == null || precos.stream().anyMatch(p -> p == null || p.servicoId() == null)) {
            throw new EntradaInvalidaException("servicoId", "Informe o serviço de cada item.");
        }
        gestao.definirServicos(
                id,
                precos.stream().map(p -> new PrecoInformado(p.servicoId(), p.preco())).toList(),
                usuario.usuarioId());
        return BarbeiroResposta.de(consultas.barbeiro(id).barbeiro());
    }

    @PutMapping("/v1/barbeiros/{id}/jornada")
    @Operation(summary = "Substituir a jornada da semana (ADMIN)")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDACAO (dia, grade de 15 min, fim antes do início)")
    @ApiResponse(responseCode = "422", description = "HORARIOS_SOBREPOSTOS ou BARBEIRO_INATIVO")
    List<IntervaloResposta> jornada(
            @PathVariable long id,
            @RequestBody List<IntervaloJson> semana,
            @Parameter(description = IDS_PREVIA) @RequestParam(required = false)
                    List<Long> idsPrevia,
            UsuarioAutenticado usuario) {
        List<Intervalo> validada = Intervalo.validarSemana(Formatos.intervalos(semana));
        return Formatos.respostas(
                agendaFutura.aplicar(
                        id,
                        new AgendaFutura.Jornada(faixas(validada)),
                        idsPrevia,
                        () -> gestao.definirJornada(id, validada, usuario.usuarioId()),
                        usuario.usuarioId()));
    }

    @PostMapping("/v1/barbeiros/{id}/jornada/previa")
    @Operation(summary = "Agendamentos que saem da janela com a jornada nova (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Afetados (vazio = salva direto)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    List<AfetadoResposta> previaDaJornada(
            @PathVariable long id, @RequestBody List<IntervaloJson> semana) {
        List<Intervalo> validada = Intervalo.validarSemana(Formatos.intervalos(semana));
        return previa(id, new AgendaFutura.Jornada(faixas(validada)));
    }

    @PostMapping("/v1/barbeiros/{id}/realocacao")
    @Operation(summary = "Realocar o barbeiro em outra unidade (ADMIN); vale na hora")
    @ApiResponse(responseCode = "422", description = "UNIDADE_INATIVA ou BARBEIRO_INATIVO")
    BarbeiroResposta realocar(
            @PathVariable long id,
            @RequestBody RealocacaoRequest pedido,
            @Parameter(description = IDS_PREVIA) @RequestParam(required = false)
                    List<Long> idsPrevia,
            UsuarioAutenticado usuario) {
        if (pedido.unidadeId() == null) {
            throw new EntradaInvalidaException("unidadeId", "Escolha a unidade.");
        }
        agendaFutura.aplicar(
                id,
                new AgendaFutura.Realocacao(pedido.unidadeId()),
                idsPrevia,
                () -> gestao.realocar(id, pedido.unidadeId(), usuario.usuarioId()),
                usuario.usuarioId());
        return BarbeiroResposta.de(consultas.barbeiro(id).barbeiro());
    }

    @GetMapping("/v1/barbeiros/{id}/realocacao/previa")
    @Operation(summary = "Agendamentos futuros que a realocação redistribui (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Afetados (vazio = realoca direto)")
    List<AfetadoResposta> previaDaRealocacao(@PathVariable long id, @RequestParam long unidadeId) {
        return previa(id, new AgendaFutura.Realocacao(unidadeId));
    }

    @PostMapping("/v1/barbeiros/{id}/inativacao")
    @Operation(summary = "Inativar barbeiro (ADMIN); repetir não tem efeito")
    @ApiResponse(responseCode = "422", description = "CONFIRMACAO_NECESSARIA")
    BarbeiroResposta inativar(
            @PathVariable long id,
            @Parameter(description = IDS_PREVIA) @RequestParam(required = false)
                    List<Long> idsPrevia,
            UsuarioAutenticado usuario) {
        Barbeiro barbeiro =
                agendaFutura.aplicar(
                        id,
                        new AgendaFutura.Inativacao(),
                        idsPrevia,
                        () -> gestao.inativar(id, usuario.usuarioId()),
                        usuario.usuarioId());
        return BarbeiroResposta.de(consultas.barbeiro(barbeiro.getId()).barbeiro());
    }

    @GetMapping("/v1/barbeiros/{id}/inativacao/previa")
    @Operation(summary = "Agendamentos futuros que a inativação redistribui (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Afetados (vazio = inativa direto)")
    List<AfetadoResposta> previaDaInativacao(@PathVariable long id) {
        return previa(id, new AgendaFutura.Inativacao());
    }

    @PostMapping("/v1/barbeiros/{id}/reativacao")
    @Operation(summary = "Reativar barbeiro (ADMIN); repetir não tem efeito")
    @ApiResponse(responseCode = "422", description = "UNIDADE_INATIVA")
    BarbeiroResposta reativar(@PathVariable long id, UsuarioAutenticado usuario) {
        Barbeiro barbeiro = gestao.reativar(id, usuario.usuarioId());
        return BarbeiroResposta.de(consultas.barbeiro(barbeiro.getId()).barbeiro());
    }

    @GetMapping("/v1/barbeiros/{id}/bloqueios")
    @Operation(summary = "Bloqueios que tocam o período (ADMIN; padrão: próximos 30 dias)")
    List<BloqueioResposta> bloqueios(
            @PathVariable long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate ate) {
        return consultas.bloqueios(id, de, ate).stream().map(BloqueioResposta::de).toList();
    }

    @PostMapping("/v1/barbeiros/{id}/bloqueios")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Bloquear um período do barbeiro (ADMIN)")
    @ApiResponse(responseCode = "422", description = "BLOQUEIO_ENCERRADO ou BARBEIRO_INATIVO")
    BloqueioResposta bloquear(
            @PathVariable long id,
            @RequestBody BloqueioRequest pedido,
            @Parameter(description = IDS_PREVIA) @RequestParam(required = false)
                    List<Long> idsPrevia,
            UsuarioAutenticado usuario) {
        if (pedido.inicio() == null || pedido.fim() == null) {
            throw new EntradaInvalidaException("inicio", "Informe o início e o fim.");
        }
        Instant inicio = pedido.inicio().toInstant();
        Instant fim = pedido.fim().toInstant();
        return BloqueioResposta.de(
                agendaFutura.aplicar(
                        id,
                        new AgendaFutura.Bloqueio(inicio, fim),
                        idsPrevia,
                        () ->
                                gestao.criarBloqueio(
                                        id, inicio, fim, pedido.motivo(), usuario.usuarioId()),
                        usuario.usuarioId()));
    }

    @GetMapping("/v1/barbeiros/{id}/bloqueios/previa")
    @Operation(summary = "Agendamentos que o bloqueio redistribui (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Afetados (vazio = bloqueia direto)")
    List<AfetadoResposta> previaDoBloqueio(
            @PathVariable long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime fim) {
        return previa(id, new AgendaFutura.Bloqueio(inicio.toInstant(), fim.toInstant()));
    }

    private List<AfetadoResposta> previa(long id, AgendaFutura.Alteracao alteracao) {
        return agendaFutura.afetados(id, alteracao).stream().map(AfetadoResposta::de).toList();
    }

    private static List<AgendaFutura.FaixaDaSemana> faixas(List<Intervalo> semana) {
        return semana.stream()
                .map(i -> new AgendaFutura.FaixaDaSemana(i.diaSemana(), i.inicio(), i.fim()))
                .toList();
    }

    @DeleteMapping("/v1/bloqueios/{id}")
    @Operation(summary = "Apagar bloqueio que ainda não terminou (ADMIN)")
    @ApiResponse(responseCode = "422", description = "BLOQUEIO_ENCERRADO")
    ResponseEntity<Void> apagarBloqueio(@PathVariable long id, UsuarioAutenticado usuario) {
        gestao.apagarBloqueio(id, usuario.usuarioId());
        return ResponseEntity.noContent().build();
    }

    record BarbeiroRequest(String nome, String telefone, Long unidadeId) {}

    record PrecoRequest(Long servicoId, String preco) {}

    record RealocacaoRequest(Long unidadeId) {}

    /** Agendamento afetado na prévia; o painel mostra e o admin confirma com os ids. */
    record AfetadoResposta(
            long agendamentoId,
            OffsetDateTime inicio,
            OffsetDateTime fim,
            long clienteId,
            String clienteNome,
            List<String> servicos) {

        static AfetadoResposta de(AgendaFutura.Afetado a) {
            return new AfetadoResposta(
                    a.agendamentoId(),
                    Formatos.instante(a.inicio()),
                    Formatos.instante(a.fim()),
                    a.clienteId(),
                    a.clienteNome(),
                    a.servicos());
        }
    }

    record BloqueioRequest(OffsetDateTime inicio, OffsetDateTime fim, String motivo) {}

    record ServicoDoBarbeiroResposta(
            long servicoId, String nome, int duracaoMinutos, String preco) {}

    record BarbeiroResposta(
            long id,
            String nome,
            long unidadeId,
            boolean ativo,
            List<ServicoDoBarbeiroResposta> servicos) {

        static BarbeiroResposta de(BarbeiroVisto b) {
            return new BarbeiroResposta(
                    b.id(),
                    b.nome(),
                    b.unidadeId(),
                    b.ativo(),
                    b.servicos().stream()
                            .map(s ->
                                    new ServicoDoBarbeiroResposta(
                                            s.servicoId(),
                                            s.nome(),
                                            s.duracaoMinutos(),
                                            s.preco().toPlainString()))
                            .toList());
        }
    }

    record BarbeiroDetalheResposta(
            BarbeiroResposta barbeiro,
            List<IntervaloResposta> jornada,
            List<BloqueioResposta> bloqueiosFuturos) {

        static BarbeiroDetalheResposta de(BarbeiroDetalhado d) {
            return new BarbeiroDetalheResposta(
                    BarbeiroResposta.de(d.barbeiro()),
                    Formatos.respostas(d.jornada()),
                    d.bloqueiosFuturos().stream().map(BloqueioResposta::de).toList());
        }
    }

    record BloqueioResposta(long id, OffsetDateTime inicio, OffsetDateTime fim, String motivo) {

        static BloqueioResposta de(Bloqueio b) {
            return new BloqueioResposta(
                    b.getId(),
                    Formatos.instante(b.getInicio()),
                    Formatos.instante(b.getFim()),
                    b.getMotivo());
        }
    }
}
