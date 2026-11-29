package com.bladeflow.identidade;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Limites de envio de SMS (P19, ADR-0017). Os pedidos usam números sem conta: o limite vale do
 * mesmo jeito e a resposta não revela nada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class LimitesDeEnvioIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired RelogioDeTeste relogio;
    @Autowired CanalDeTeste canal;

    private ApoioDeCadastro apoio;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
        canal.reiniciar();
        apoio = new ApoioDeCadastro(mvc, json, jdbc, 61);
    }

    @Test
    void umPedidoPorNumeroACada60Segundos() throws Exception {
        String telefone = apoio.telefone();
        assertThat(apoio.recuperar(telefone, apoio.ip()).getStatus()).isEqualTo(202);

        MockHttpServletResponse limitado = apoio.recuperar(telefone, apoio.ip());

        assertThat(limitado.getStatus()).isEqualTo(429);
        assertThat(apoio.codigoDoErro(limitado)).isEqualTo("LIMITE_ENVIO");
        assertThat(Long.parseLong(limitado.getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1L, 60L);

        relogio.avancar(Duration.ofSeconds(60));
        assertThat(apoio.recuperar(telefone, apoio.ip()).getStatus()).isEqualTo(202);
    }

    @Test
    void cincoPedidosPorNumeroEm24Horas() throws Exception {
        String telefone = apoio.telefone();
        for (int i = 0; i < 5; i++) {
            assertThat(apoio.recuperar(telefone, apoio.ip()).getStatus()).isEqualTo(202);
            relogio.avancar(Duration.ofSeconds(61));
        }

        assertThat(apoio.recuperar(telefone, apoio.ip()).getStatus()).isEqualTo(429);

        relogio.avancar(Duration.ofDays(1));
        assertThat(apoio.recuperar(telefone, apoio.ip()).getStatus()).isEqualTo(202);
    }

    @Test
    void dezPedidosPorIpPorHora() throws Exception {
        String ip = apoio.ip();
        for (int i = 0; i < 10; i++) {
            assertThat(apoio.recuperar(apoio.telefone(), ip).getStatus()).isEqualTo(202);
        }

        assertThat(apoio.recuperar(apoio.telefone(), ip).getStatus()).isEqualTo(429);
        assertThat(apoio.recuperar(apoio.telefone(), apoio.ip()).getStatus()).isEqualTo(202);
    }

    @Test
    void contadoresNaoGuardamTelefoneNemIpEmClaro() throws Exception {
        String telefone = apoio.telefone();
        String ip = apoio.ip();
        apoio.recuperar(telefone, ip);

        assertThat(jdbc.queryForList("SELECT id FROM bucket4j WHERE id LIKE 'sms-%'", String.class))
                .isNotEmpty()
                .noneMatch(chave -> chave.contains(telefone) || chave.contains(ip))
                .allMatch(chave -> chave.matches("^sms-[a-z-]+:[0-9a-f]{64}$"));
    }
}
