package com.bladeflow.cadastro.api;

import com.bladeflow.cadastro.aplicacao.ConsultasDoCadastro;
import com.bladeflow.cadastro.aplicacao.GestaoDeServicos;
import com.bladeflow.cadastro.aplicacao.GestaoDeServicos.DadosDoServico;
import com.bladeflow.cadastro.dominio.Servico;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Catálogo de serviços (SPEC 3.1). Escrita só ADMIN; leitura para autenticados. */
@RestController
@RequestMapping("/v1/servicos")
@Tag(name = "Cadastro")
class ServicoController {

    private final GestaoDeServicos gestao;
    private final ConsultasDoCadastro consultas;

    ServicoController(GestaoDeServicos gestao, ConsultasDoCadastro consultas) {
        this.gestao = gestao;
        this.consultas = consultas;
    }

    @GetMapping
    @Operation(summary = "Listar serviços (inativos só para o ADMIN, com incluirInativos)")
    List<ServicoResposta> listar(
            @RequestParam(defaultValue = "false") boolean incluirInativos,
            UsuarioAutenticado usuario) {
        return consultas.servicos(incluirInativos && usuario.tem(Perfil.ADMIN)).stream()
                .map(ServicoResposta::de)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar serviço (ADMIN)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (duração de 15 em 15 min, preço)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    ServicoResposta criar(@RequestBody ServicoRequest pedido, UsuarioAutenticado usuario) {
        return ServicoResposta.de(gestao.criar(pedido.dados(), usuario.usuarioId()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar serviço (ADMIN); não altera agendamentos existentes")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    ServicoResposta editar(
            @PathVariable long id, @RequestBody ServicoRequest pedido, UsuarioAutenticado usuario) {
        return ServicoResposta.de(gestao.editar(id, pedido.dados(), usuario.usuarioId()));
    }

    @PostMapping("/{id}/inativacao")
    @Operation(summary = "Inativar serviço (ADMIN); repetir não tem efeito")
    ServicoResposta inativar(@PathVariable long id, UsuarioAutenticado usuario) {
        return ServicoResposta.de(gestao.inativar(id, usuario.usuarioId()));
    }

    @PostMapping("/{id}/reativacao")
    @Operation(summary = "Reativar serviço (ADMIN); repetir não tem efeito")
    ServicoResposta reativar(@PathVariable long id, UsuarioAutenticado usuario) {
        return ServicoResposta.de(gestao.reativar(id, usuario.usuarioId()));
    }

    record ServicoRequest(String nome, Integer duracaoMinutos, String precoReferencia) {

        DadosDoServico dados() {
            return new DadosDoServico(
                    nome, duracaoMinutos == null ? 0 : duracaoMinutos, precoReferencia);
        }
    }

    record ServicoResposta(
            long id, String nome, int duracaoMinutos, String precoReferencia, boolean ativo) {

        static ServicoResposta de(Servico s) {
            return new ServicoResposta(
                    s.getId(),
                    s.getNome(),
                    s.getDuracaoMinutos(),
                    s.getPrecoReferencia().toPlainString(),
                    s.isAtivo());
        }
    }
}
