package com.bladeflow.compartilhado.seguranca;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.Ed25519Verifier;
import com.nimbusds.jose.jwk.OctetKeyPair;
import com.nimbusds.jwt.SignedJWT;
import java.text.ParseException;
import java.util.Collections;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;

/**
 * Valida o token de acesso EdDSA (Ed25519). O {@code NimbusJwtDecoder} padrão não seleciona chaves
 * OKP; aqui a assinatura é verificada direto com {@link Ed25519Verifier} e as regras de validade e
 * emissor são as do Spring Security, com o relógio da aplicação (ADR-0004).
 */
class DecodificadorJwt implements JwtDecoder {

    private final Ed25519Verifier verificador;
    private final OAuth2TokenValidator<Jwt> validador;
    private final Converter<Map<String, Object>, Map<String, Object>> conversorDeClaims =
            MappedJwtClaimSetConverter.withDefaults(Collections.emptyMap());

    DecodificadorJwt(OctetKeyPair chave, OAuth2TokenValidator<Jwt> validador) {
        try {
            this.verificador = new Ed25519Verifier(chave.toPublicJWK());
        } catch (JOSEException erro) {
            throw new IllegalStateException("chave pública Ed25519 inválida", erro);
        }
        this.validador = validador;
    }

    @Override
    public Jwt decode(String token) {
        SignedJWT assinado;
        Map<String, Object> claims;
        try {
            assinado = SignedJWT.parse(token);
            if (!JWSAlgorithm.EdDSA.equals(assinado.getHeader().getAlgorithm())
                    || !assinado.verify(verificador)) {
                throw new BadJwtException("assinatura do token inválida");
            }
            claims = conversorDeClaims.convert(assinado.getJWTClaimsSet().getClaims());
        } catch (ParseException | JOSEException erro) {
            throw new BadJwtException("token de acesso malformado", erro);
        }
        Jwt jwt =
                Jwt.withTokenValue(token)
                        .headers(cabecalhos ->
                                cabecalhos.putAll(assinado.getHeader().toJSONObject()))
                        .claims(valores -> valores.putAll(claims))
                        .build();
        OAuth2TokenValidatorResult resultado = validador.validate(jwt);
        if (resultado.hasErrors()) {
            throw new JwtValidationException("token de acesso recusado", resultado.getErrors());
        }
        return jwt;
    }
}
