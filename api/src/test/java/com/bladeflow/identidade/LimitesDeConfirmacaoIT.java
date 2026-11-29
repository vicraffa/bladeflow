package com.bladeflow.identidade;

import static com.bladeflow.identidade.ApoioDeCadastro.VERSAO_TERMOS;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Limites das confirmações por código (ADR-0017): iguais para número com e sem conta, para que
 * sondagens repetidas não separem os números pelo tempo de resposta.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class LimitesDeConfirmacaoIT {

    private static final String SENHA = "senha-segura-1";
    private static final String NOVA = "senha-nova-123";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired CanalDeTeste canal;

    private ApoioDeCadastro apoio;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
        canal.reiniciar();
        apoio = new ApoioDeCadastro(mvc, json, jdbc, 91);
    }

    @Test
    void numeroSemContaEBloqueadoNaSextaFalhaDaRecuperacao() throws Exception {
        String telefone = apoio.telefone();
        for (int i = 0; i < 5; i++) {
            assertThat(apoio.redefinir(telefone, "123456", NOVA, "APP").getStatus()).isEqualTo(422);
        }

        MockHttpServletResponse bloqueio = apoio.redefinir(telefone, "123456", NOVA, "APP");

        assertThat(bloqueio.getStatus()).isEqualTo(429);
        assertThat(apoio.codigoDoErro(bloqueio)).isEqualTo("LIMITE_TENTATIVAS");
        assertThat(Long.parseLong(bloqueio.getHeader(HttpHeaders.RETRY_AFTER)))
                .isBetween(1L, 15 * 60L);
    }

    @Test
    void contaAtivaEBloqueadaDoMesmoJeitoMesmoComOCodigoCerto() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, senhas.encode(SENHA), true, "CLIENTE");
        apoio.recuperar(telefone, apoio.ip());
        String certo = canal.codigo(telefone);
        String errado = certo.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            assertThat(apoio.redefinir(telefone, errado, NOVA, "APP").getStatus()).isEqualTo(422);
        }

        assertThat(apoio.redefinir(telefone, certo, NOVA, "APP").getStatus()).isEqualTo(429);
        assertThat(apoio.login(telefone, SENHA).getStatus()).isEqualTo(200);
    }

    @Test
    void numeroLiberaDepoisDe15Minutos() throws Exception {
        String telefone = apoio.telefone();
        for (int i = 0; i < 5; i++) {
            apoio.confirmarCadastro(telefone, "123456");
        }
        assertThat(apoio.confirmarCadastro(telefone, "123456").getStatus()).isEqualTo(429);

        relogio.avancar(Duration.ofMinutes(15));
        apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip());

        assertThat(apoio.confirmarCadastro(telefone, canal.codigo(telefone)).getStatus())
                .isEqualTo(200);
    }

    @Test
    void vigesimaPrimeiraConfirmacaoDoMesmoIpNoMinutoERecusada() throws Exception {
        String ip = apoio.ip();
        for (int i = 0; i < 20; i++) {
            assertThat(apoio.confirmarCadastro(apoio.telefone(), "123456", ip).getStatus())
                    .isEqualTo(422);
        }

        assertThat(apoio.redefinir(apoio.telefone(), "123456", NOVA, "APP", ip).getStatus())
                .isEqualTo(429);
        assertThat(apoio.confirmarCadastro(apoio.telefone(), "123456", apoio.ip()).getStatus())
                .isEqualTo(422);
    }
}
