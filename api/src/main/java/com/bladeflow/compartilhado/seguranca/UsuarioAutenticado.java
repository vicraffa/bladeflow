package com.bladeflow.compartilhado.seguranca;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Quem fez a requisição, lido do token de acesso. Rotas de dados próprios ({@code /v1/me}) usam só
 * este id, nunca um id vindo do corpo (CLAUDE.md, autorização por objeto).
 *
 * @param sessaoId família do token de renovação; usada no logout
 */
public record UsuarioAutenticado(long usuarioId, Set<Perfil> perfis, Canal canal, UUID sessaoId) {

    public static UsuarioAutenticado de(Jwt jwt) {
        Set<Perfil> perfis = EnumSet.noneOf(Perfil.class);
        List<String> nomes = jwt.getClaimAsStringList(EmissorDeToken.CLAIM_PERFIS);
        if (nomes != null) {
            nomes.forEach(nome -> perfis.add(Perfil.valueOf(nome)));
        }
        return new UsuarioAutenticado(
                Long.parseLong(jwt.getSubject()),
                Set.copyOf(perfis),
                Canal.valueOf(jwt.getClaimAsString(EmissorDeToken.CLAIM_CANAL)),
                UUID.fromString(jwt.getClaimAsString(EmissorDeToken.CLAIM_SESSAO)));
    }

    public boolean tem(Perfil perfil) {
        return perfis.contains(perfil);
    }
}
