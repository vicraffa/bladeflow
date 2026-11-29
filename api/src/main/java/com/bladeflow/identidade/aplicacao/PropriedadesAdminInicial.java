package com.bladeflow.identidade.aplicacao;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Primeiro ADMIN, criado na subida se ainda não existir nenhum (ADR-0015). Variáveis {@code
 * BLADEFLOW_ADMIN_INICIAL_NOME}, {@code _TELEFONE} e {@code _SENHA}; podem ser apagadas do .env
 * depois.
 */
@ConfigurationProperties("bladeflow.admin.inicial")
public record PropriedadesAdminInicial(String nome, String telefone, String senha) {

    static final int SENHA_MINIMA = 8;

    boolean nenhumaDefinida() {
        return vazio(nome) && vazio(telefone) && vazio(senha);
    }

    /** Problemas que impedem a criação; vazio quando está tudo certo. */
    List<String> problemas() {
        List<String> problemas = new ArrayList<>();
        if (vazio(nome)) {
            problemas.add("BLADEFLOW_ADMIN_INICIAL_NOME não definida");
        }
        if (vazio(telefone)) {
            problemas.add("BLADEFLOW_ADMIN_INICIAL_TELEFONE não definida");
        }
        if (vazio(senha)) {
            problemas.add("BLADEFLOW_ADMIN_INICIAL_SENHA não definida");
        } else if (senha.length() < SENHA_MINIMA) {
            problemas.add(
                    "BLADEFLOW_ADMIN_INICIAL_SENHA precisa de pelo menos "
                            + SENHA_MINIMA
                            + " caracteres");
        }
        return problemas;
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
