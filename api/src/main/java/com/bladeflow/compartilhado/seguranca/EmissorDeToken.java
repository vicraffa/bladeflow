package com.bladeflow.compartilhado.seguranca;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.Ed25519Signer;
import com.nimbusds.jose.jwk.OctetKeyPair;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Emite o token de acesso: JWT EdDSA de 15 minutos (P18, ADR-0013). */
@Component
public class EmissorDeToken {

    public static final String EMISSOR = "bladeflow";
    public static final Duration VALIDADE = Duration.ofMinutes(15);
    static final String CLAIM_PERFIS = "perfis";
    static final String CLAIM_CANAL = "canal";
    static final String CLAIM_SESSAO = "sid";

    private final OctetKeyPair chave;
    private final Clock relogio;

    EmissorDeToken(OctetKeyPair chaveJwt, Clock relogio) {
        this.chave = chaveJwt;
        this.relogio = relogio;
    }

    public TokenDeAcesso emitir(long usuarioId, Set<Perfil> perfis, Canal canal, UUID sessaoId) {
        Instant agora = Instant.now(relogio);
        Instant expiraEm = agora.plus(VALIDADE);
        JWTClaimsSet claims =
                new JWTClaimsSet.Builder()
                        .issuer(EMISSOR)
                        .subject(Long.toString(usuarioId))
                        .issueTime(Date.from(agora))
                        .expirationTime(Date.from(expiraEm))
                        .claim(CLAIM_PERFIS, perfis.stream().map(Enum::name).sorted().toList())
                        .claim(CLAIM_CANAL, canal.name())
                        .claim(CLAIM_SESSAO, sessaoId.toString())
                        .build();
        SignedJWT jwt =
                new SignedJWT(
                        new JWSHeader.Builder(JWSAlgorithm.EdDSA).keyID(chave.getKeyID()).build(),
                        claims);
        try {
            jwt.sign(new Ed25519Signer(chave));
        } catch (JOSEException erro) {
            throw new IllegalStateException("não foi possível assinar o token de acesso", erro);
        }
        return new TokenDeAcesso(jwt.serialize(), expiraEm);
    }

    public record TokenDeAcesso(String valor, Instant expiraEm) {}
}
