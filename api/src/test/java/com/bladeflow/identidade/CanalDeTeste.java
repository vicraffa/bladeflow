package com.bladeflow.identidade;

import com.bladeflow.identidade.aplicacao.CanalVerificacao;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Canal de verificação dos testes: guarda as mensagens e pode ser desligado. */
public class CanalDeTeste implements CanalVerificacao {

    private static final Pattern CODIGO = Pattern.compile("\\b(\\d{6})\\b");

    public record Mensagem(String telefone, String texto) {}

    private final List<Mensagem> enviadas = new CopyOnWriteArrayList<>();
    private volatile boolean disponivel = true;

    public void reiniciar() {
        disponivel = true;
    }

    public void desligar() {
        disponivel = false;
    }

    @Override
    public boolean disponivel() {
        return disponivel;
    }

    @Override
    public void enviar(String telefone, String mensagem) {
        enviadas.add(new Mensagem(telefone, mensagem));
    }

    public List<String> mensagens(String telefone) {
        return enviadas.stream()
                .filter(m -> m.telefone().equals(telefone))
                .map(Mensagem::texto)
                .toList();
    }

    /** Código da mensagem mais recente para o telefone. */
    public Optional<String> ultimoCodigo(String telefone) {
        List<String> doTelefone = mensagens(telefone);
        for (int i = doTelefone.size() - 1; i >= 0; i--) {
            Matcher achado = CODIGO.matcher(doTelefone.get(i));
            if (achado.find()) {
                return Optional.of(achado.group(1));
            }
        }
        return Optional.empty();
    }

    public String codigo(String telefone) {
        return ultimoCodigo(telefone)
                .orElseThrow(() -> new AssertionError("nenhum código enviado"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {

        @Bean
        @Primary
        CanalDeTeste canalDeTeste() {
            return new CanalDeTeste();
        }
    }
}
