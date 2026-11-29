package com.bladeflow.identidade;

import static com.bladeflow.identidade.ApoioDeCadastro.VERSAO_TERMOS;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Teto diário de SMS (P19, P32): atingido, os envios param com 503 e cada ADMIN recebe um alerta,
 * uma vez só; no dia seguinte volta sozinho. Contexto próprio, com teto 2 e banco só dele.
 */
@SpringBootTest(properties = "bladeflow.sms.teto=2")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class TetoDeSmsIT {

    private static final String SENHA = "senha-segura-1";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired RelogioDeTeste relogio;
    @Autowired CanalDeTeste canal;

    @Test
    void deveSuspenderOsEnviosEAvisarCadaAdminUmaVez() throws Exception {
        relogio.reiniciar();
        ApoioDeCadastro apoio = new ApoioDeCadastro(mvc, json, jdbc, 71);
        long ana = apoio.usuario(apoio.telefone(), "hash", true, "ADMIN");
        long bia = apoio.usuario(apoio.telefone(), "hash", true, "ADMIN", "ATENDENTE");

        for (int i = 0; i < 2; i++) {
            assertThat(
                            apoio.cadastrar(apoio.telefone(), SENHA, VERSAO_TERMOS, apoio.ip())
                                    .getStatus())
                    .isEqualTo(202);
        }
        for (int i = 0; i < 2; i++) {
            String telefone = apoio.telefone();
            MockHttpServletResponse suspenso =
                    apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip());
            assertThat(suspenso.getStatus()).isEqualTo(503);
            assertThat(apoio.codigoDoErro(suspenso)).isEqualTo("ENVIO_INDISPONIVEL");
            assertThat(canal.mensagens(telefone)).isEmpty();
        }

        String alertas =
                "SELECT count(*) FROM notificacao WHERE usuario_id = ? AND tipo = 'ALERTA_SISTEMA'"
                        + " AND chave = 'alerta-teto-sms:2026-12-04:' || usuario_id";
        assertThat(apoio.contar(alertas, ana)).isEqualTo(1);
        assertThat(apoio.contar(alertas, bia)).isEqualTo(1);

        relogio.avancar(Duration.ofDays(1));
        assertThat(apoio.cadastrar(apoio.telefone(), SENHA, VERSAO_TERMOS, apoio.ip()).getStatus())
                .isEqualTo(202);
    }
}
