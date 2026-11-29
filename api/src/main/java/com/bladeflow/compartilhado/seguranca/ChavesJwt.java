package com.bladeflow.compartilhado.seguranca;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.OctetKeyPair;
import com.nimbusds.jose.jwk.gen.OctetKeyPairGenerator;
import com.nimbusds.jose.util.Base64URL;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.EdECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chave Ed25519 que assina e valida os tokens de acesso (ADR-0013, ADR-0015). Em local e test é
 * gerada em memória; na nuvem vem do .env e a API não sobe sem ela.
 */
@Configuration(proxyBeanMethods = false)
class ChavesJwt {

    private static final Logger log = LoggerFactory.getLogger(ChavesJwt.class);

    @Bean
    OctetKeyPair chaveJwt(PropriedadesJwt propriedades) {
        if (propriedades.temporaria()) {
            log.info("chave JWT temporária gerada em memória (sessões caem ao reiniciar)");
            return gerar();
        }
        if (vazio(propriedades.chave()) || vazio(propriedades.kid())) {
            throw new IllegalStateException(
                    "Defina BLADEFLOW_JWT_CHAVE (Ed25519 PKCS#8 em Base64) e"
                            + " BLADEFLOW_JWT_KID: sem elas a API não emite tokens.");
        }
        return deChavePrivada(propriedades.chave(), propriedades.kid());
    }

    private static OctetKeyPair gerar() {
        try {
            return new OctetKeyPairGenerator(Curve.Ed25519).keyID("temporaria").generate();
        } catch (JOSEException erro) {
            throw new IllegalStateException("não foi possível gerar a chave Ed25519", erro);
        }
    }

    static OctetKeyPair deChavePrivada(String pkcs8Base64, String kid) {
        try {
            byte[] der = Base64.getDecoder().decode(pkcs8Base64.strip());
            EdECPrivateKey chave =
                    (EdECPrivateKey)
                            KeyFactory.getInstance("Ed25519")
                                    .generatePrivate(new PKCS8EncodedKeySpec(der));
            byte[] semente =
                    chave.getBytes()
                            .orElseThrow(
                                    () -> new IllegalStateException("chave Ed25519 sem bytes"));
            byte[] publica =
                    new Ed25519PrivateKeyParameters(semente, 0).generatePublicKey().getEncoded();
            return new OctetKeyPair.Builder(Curve.Ed25519, Base64URL.encode(publica))
                    .d(Base64URL.encode(semente))
                    .keyID(kid)
                    .build();
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException erro) {
            throw new IllegalStateException(
                    "BLADEFLOW_JWT_CHAVE inválida: esperado Ed25519 PKCS#8 em Base64", erro);
        }
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
