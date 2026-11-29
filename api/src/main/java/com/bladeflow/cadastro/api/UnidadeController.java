package com.bladeflow.cadastro.api;

import com.bladeflow.cadastro.api.Formatos.IntervaloJson;
import com.bladeflow.cadastro.api.Formatos.IntervaloResposta;
import com.bladeflow.cadastro.aplicacao.ConsultasDoCadastro;
import com.bladeflow.cadastro.aplicacao.ConsultasDoCadastro.UnidadeVista;
import com.bladeflow.cadastro.aplicacao.GestaoDeUnidades;
import com.bladeflow.cadastro.aplicacao.GestaoDeUnidades.DadosDaUnidade;
import com.bladeflow.cadastro.dominio.Unidade;
import com.bladeflow.cadastro.infra.HorariosJdbc.Excecao;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.LocalTime;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Unidades, funcionamento e exceções (SPEC 3.1). Escrita só ADMIN; leitura para autenticados. */
@RestController
@RequestMapping("/v1/unidades")
@Tag(name = "Cadastro")
class UnidadeController {

    private final GestaoDeUnidades gestao;
    private final ConsultasDoCadastro consultas;

    UnidadeController(GestaoDeUnidades gestao, ConsultasDoCadastro consultas) {
        this.gestao = gestao;
        this.consultas = consultas;
    }

    @GetMapping
    @Operation(summary = "Listar unidades (inativas só para o ADMIN, com incluirInativos)")
    List<UnidadeResposta> listar(
            @RequestParam(defaultValue = "false") boolean incluirInativos,
            UsuarioAutenticado usuario) {
        return consultas.unidades(incluirInativos && usuario.tem(Perfil.ADMIN)).stream()
                .map(UnidadeResposta::de)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Unidade com a semana de funcionamento")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    UnidadeResposta detalhe(@PathVariable long id, UsuarioAutenticado usuario) {
        return UnidadeResposta.de(consultas.unidade(id, usuario.tem(Perfil.ADMIN)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar unidade (ADMIN)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    UnidadeResposta criar(@RequestBody UnidadeRequest pedido, UsuarioAutenticado usuario) {
        return UnidadeResposta.de(gestao.criar(pedido.dados(), usuario.usuarioId()), List.of());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar unidade (ADMIN)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    UnidadeResposta editar(
            @PathVariable long id, @RequestBody UnidadeRequest pedido, UsuarioAutenticado usuario) {
        gestao.editar(id, pedido.dados(), usuario.usuarioId());
        return UnidadeResposta.de(consultas.unidade(id, true));
    }

    @PostMapping("/{id}/inativacao")
    @Operation(summary = "Inativar unidade (ADMIN); repetir não tem efeito")
    @ApiResponse(responseCode = "409", description = "UNIDADE_COM_BARBEIROS")
    UnidadeResposta inativar(@PathVariable long id, UsuarioAutenticado usuario) {
        gestao.inativar(id, usuario.usuarioId());
        return UnidadeResposta.de(consultas.unidade(id, true));
    }

    @PostMapping("/{id}/reativacao")
    @Operation(summary = "Reativar unidade (ADMIN); repetir não tem efeito")
    UnidadeResposta reativar(@PathVariable long id, UsuarioAutenticado usuario) {
        gestao.reativar(id, usuario.usuarioId());
        return UnidadeResposta.de(consultas.unidade(id, true));
    }

    @PutMapping("/{id}/funcionamento")
    @Operation(summary = "Substituir a semana de funcionamento (ADMIN)")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDACAO (dia, grade de 15 min, fim antes do início)")
    @ApiResponse(responseCode = "422", description = "HORARIOS_SOBREPOSTOS")
    List<IntervaloResposta> funcionamento(
            @PathVariable long id,
            @RequestBody List<IntervaloJson> semana,
            UsuarioAutenticado usuario) {
        return Formatos.respostas(
                gestao.definirFuncionamento(id, Formatos.intervalos(semana), usuario.usuarioId()));
    }

    @GetMapping("/{id}/excecoes")
    @Operation(summary = "Exceções de funcionamento do período (padrão: próximos 90 dias)")
    List<ExcecaoResposta> excecoes(
            @PathVariable long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate ate,
            UsuarioAutenticado usuario) {
        return consultas.excecoes(id, de, ate, usuario.tem(Perfil.ADMIN)).stream()
                .map(ExcecaoResposta::de)
                .toList();
    }

    @PutMapping("/{id}/excecoes/{data}")
    @Operation(summary = "Criar ou trocar a exceção do dia (ADMIN); sem horários = fechado")
    ExcecaoResposta gravarExcecao(
            @PathVariable long id,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestBody ExcecaoRequest pedido,
            UsuarioAutenticado usuario) {
        return ExcecaoResposta.de(
                gestao.gravarExcecao(
                        id,
                        data,
                        pedido.abre(),
                        pedido.fecha(),
                        pedido.motivo(),
                        usuario.usuarioId()));
    }

    @DeleteMapping("/{id}/excecoes/{data}")
    @Operation(summary = "Remover a exceção do dia (ADMIN); repetir não tem efeito")
    ResponseEntity<Void> apagarExcecao(
            @PathVariable long id,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            UsuarioAutenticado usuario) {
        gestao.apagarExcecao(id, data, usuario.usuarioId());
        return ResponseEntity.noContent().build();
    }

    record UnidadeRequest(
            String nome, String endereco, String telefone, Integer antecedenciaCancelamentoHoras) {

        DadosDaUnidade dados() {
            return new DadosDaUnidade(
                    nome,
                    endereco,
                    telefone,
                    antecedenciaCancelamentoHoras == null ? -1 : antecedenciaCancelamentoHoras);
        }
    }

    record UnidadeResposta(
            long id,
            String nome,
            String endereco,
            String telefone,
            int antecedenciaCancelamentoHoras,
            boolean ativa,
            List<IntervaloResposta> funcionamento) {

        static UnidadeResposta de(UnidadeVista u) {
            return new UnidadeResposta(
                    u.id(),
                    u.nome(),
                    u.endereco(),
                    u.telefone(),
                    u.antecedenciaCancelamentoHoras(),
                    u.ativa(),
                    Formatos.respostas(u.funcionamento()));
        }

        static UnidadeResposta de(Unidade u, List<IntervaloResposta> funcionamento) {
            return new UnidadeResposta(
                    u.getId(),
                    u.getNome(),
                    u.getEndereco(),
                    u.getTelefone(),
                    u.getAntecedenciaCancelamentoHoras(),
                    u.isAtiva(),
                    funcionamento);
        }
    }

    record ExcecaoRequest(LocalTime abre, LocalTime fecha, String motivo) {}

    record ExcecaoResposta(
            LocalDate data, String abre, String fecha, boolean fechado, String motivo) {

        static ExcecaoResposta de(Excecao e) {
            return new ExcecaoResposta(
                    e.data(),
                    Formatos.hora(e.abre()),
                    Formatos.hora(e.fecha()),
                    e.abre() == null,
                    e.motivo());
        }
    }
}
