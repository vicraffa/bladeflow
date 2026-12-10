package com.bladeflow.identidade.api;

import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.identidade.aplicacao.GestaoDaEquipe;
import com.bladeflow.identidade.infra.EquipeJdbc.Linha;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Equipe (P27, ADR-0030): usuários, perfis, desativação e reativação. Só ADMIN. */
@RestController
@Tag(name = "Equipe")
class EquipeController {

    enum Situacao {
        ATIVO,
        AGUARDANDO_PRIMEIRO_ACESSO,
        DESATIVADO
    }

    record UsuarioDaEquipe(
            long id,
            String nome,
            String telefone,
            List<Perfil> perfis,
            Situacao situacao,
            boolean voce) {

        static UsuarioDaEquipe de(Linha l, long quem) {
            Situacao situacao =
                    !l.ativo()
                            ? Situacao.DESATIVADO
                            : l.comAcesso() ? Situacao.ATIVO : Situacao.AGUARDANDO_PRIMEIRO_ACESSO;
            return new UsuarioDaEquipe(
                    l.id(),
                    l.nome(),
                    l.telefone(),
                    l.perfis().stream().filter(p -> p != Perfil.CLIENTE).sorted().toList(),
                    situacao,
                    l.id() == quem);
        }
    }

    record NovoUsuarioRequest(String nome, String telefone, Set<Perfil> perfis) {}

    record PerfisRequest(Set<Perfil> perfis) {}

    private final GestaoDaEquipe gestao;

    EquipeController(GestaoDaEquipe gestao) {
        this.gestao = gestao;
    }

    @GetMapping("/v1/usuarios")
    @Operation(summary = "Usuários da equipe (ADMIN): ativos primeiro, por nome")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    List<UsuarioDaEquipe> listar(UsuarioAutenticado usuario) {
        return gestao.listar().stream()
                .map(l -> UsuarioDaEquipe.de(l, usuario.usuarioId()))
                .toList();
    }

    @PostMapping("/v1/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Criar usuário da equipe (ADMIN)",
            description =
                    "Sem senha: o primeiro acesso é pela recuperação de senha. Se o telefone já tem"
                            + " conta fora da equipe (cliente), ela ganha os perfis.")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "409", description = "JA_NA_EQUIPE, CONTA_DESATIVADA")
    UsuarioDaEquipe criar(@RequestBody NovoUsuarioRequest pedido, UsuarioAutenticado usuario) {
        long id =
                gestao.criar(
                        pedido.nome(), pedido.telefone(), pedido.perfis(), usuario.usuarioId());
        return UsuarioDaEquipe.de(gestao.detalhe(id), usuario.usuarioId());
    }

    @PutMapping("/v1/usuarios/{id}/perfis")
    @Operation(
            summary = "Marcar ADMIN e ATENDENTE (ADMIN)",
            description =
                    "BARBEIRO e CLIENTE não mudam aqui. Se mudar algo, as sessões da pessoa são"
                            + " encerradas.")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "409", description = "ULTIMO_ADMIN")
    @ApiResponse(responseCode = "422", description = "PROPRIO_ACESSO, SEM_PERFIL_DA_EQUIPE")
    UsuarioDaEquipe perfis(
            @PathVariable long id, @RequestBody PerfisRequest pedido, UsuarioAutenticado usuario) {
        return UsuarioDaEquipe.de(
                gestao.alterarPerfis(id, pedido.perfis(), usuario.usuarioId()),
                usuario.usuarioId());
    }

    @PostMapping("/v1/usuarios/{id}/desativacao")
    @Operation(summary = "Desativar (ADMIN): a pessoa não entra mais e as sessões terminam")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "409", description = "ULTIMO_ADMIN")
    @ApiResponse(responseCode = "422", description = "PROPRIO_ACESSO")
    UsuarioDaEquipe desativar(@PathVariable long id, UsuarioAutenticado usuario) {
        return UsuarioDaEquipe.de(gestao.desativar(id, usuario.usuarioId()), usuario.usuarioId());
    }

    @PostMapping("/v1/usuarios/{id}/reativacao")
    @Operation(summary = "Reativar (ADMIN)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    UsuarioDaEquipe reativar(@PathVariable long id, UsuarioAutenticado usuario) {
        return UsuarioDaEquipe.de(gestao.reativar(id, usuario.usuarioId()), usuario.usuarioId());
    }
}
