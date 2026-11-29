package com.bladeflow.identidade.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bladeflow.identidade.aplicacao.PropriedadesSms.Canal;
import java.time.Clock;
import org.junit.jupiter.api.Test;

/** HMAC do código (P19) e máscara do telefone no canal falso. */
class CodigosDeVerificacaoTest {

    private static final String SEGREDO = "um-segredo-de-teste-com-32-caracteres!";

    @Test
    void hmacDependeDoSegredoENaoGuardaOCodigo() {
        CodigosDeVerificacao comSegredo = codigos(SEGREDO);
        CodigosDeVerificacao outroSegredo = codigos(SEGREDO + "x");

        String hash = comSegredo.hmac("123456");

        assertThat(hash).matches("[0-9a-f]{64}").doesNotContain("123456");
        assertThat(comSegredo.hmac("123456")).isEqualTo(hash);
        assertThat(comSegredo.hmac("123457")).isNotEqualTo(hash);
        assertThat(outroSegredo.hmac("123456")).isNotEqualTo(hash);
    }

    @Test
    void segredoCurtoImpedeASubidaComMensagemClara() {
        assertThatThrownBy(() -> codigos("curto"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BLADEFLOW_SMS_SEGREDO");
    }

    @Test
    void canalFalsoMascaraOTelefone() {
        assertThat(CanaisConfig.CanalFalso.mascarar("+5511988887777")).isEqualTo("***-7777");
    }

    private static CodigosDeVerificacao codigos(String segredo) {
        return new CodigosDeVerificacao(
                null, new PropriedadesSms(Canal.FALSO, segredo, false, null), Clock.systemUTC());
    }
}
