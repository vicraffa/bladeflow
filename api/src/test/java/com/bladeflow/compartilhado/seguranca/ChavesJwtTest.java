package com.bladeflow.compartilhado.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.OctetKeyPair;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** A chave da nuvem vem em PKCS#8 (gerada com openssl); a pública é derivada dela. */
class ChavesJwtTest {

    @Test
    void deveLerChavePkcs8EDerivarAPublica() throws Exception {
        KeyPair par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String pkcs8 = Base64.getEncoder().encodeToString(par.getPrivate().getEncoded());

        OctetKeyPair chave = ChavesJwt.deChavePrivada(pkcs8, "2026-12");

        byte[] x509 = par.getPublic().getEncoded();
        byte[] publicaEsperada = Arrays.copyOfRange(x509, x509.length - 32, x509.length);
        assertThat(chave.getX().decode()).isEqualTo(publicaEsperada);
        assertThat(chave.getKeyID()).isEqualTo("2026-12");
    }

    @Test
    void deveRecusarChaveInvalidaComMensagemClara() {
        assertThatThrownBy(() -> ChavesJwt.deChavePrivada("nao-e-base64!", "x"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BLADEFLOW_JWT_CHAVE");
    }
}
