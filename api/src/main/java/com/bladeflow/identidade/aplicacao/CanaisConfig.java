package com.bladeflow.identidade.aplicacao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Escolhe o canal de verificação por {@code bladeflow.sms.canal} (P32). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({PropriedadesSms.class, PropriedadesTermos.class})
class CanaisConfig {

    @Bean
    CanalVerificacao canalVerificacao(PropriedadesSms propriedades) {
        return switch (propriedades.canal()) {
            case FALSO -> new CanalFalso();
            case DESLIGADO -> new CanalDesligado();
        };
    }

    /** Sem provedor: todo envio é recusado com 503 {@code ENVIO_INDISPONIVEL}. */
    static final class CanalDesligado implements CanalVerificacao {

        @Override
        public boolean disponivel() {
            return false;
        }

        @Override
        public void enviar(String telefone, String mensagem) {
            throw new IllegalStateException("canal de verificação desligado");
        }
    }

    /**
     * Só local/test: a mensagem vai para o log com o telefone mascarado. O código aparece no log
     * porque é ambiente de desenvolvimento (P19); nunca usar na nuvem.
     */
    static final class CanalFalso implements CanalVerificacao {

        private static final Logger log = LoggerFactory.getLogger(CanalFalso.class);

        @Override
        public boolean disponivel() {
            return true;
        }

        @Override
        public void enviar(String telefone, String mensagem) {
            log.info("SMS falso para {}: {}", mascarar(telefone), mensagem);
        }

        /** {@code +5511988887777} vira {@code ***-7777}. */
        static String mascarar(String telefone) {
            return "***-" + telefone.substring(Math.max(0, telefone.length() - 4));
        }
    }
}
