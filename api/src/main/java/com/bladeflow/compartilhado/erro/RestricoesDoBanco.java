package com.bladeflow.compartilhado.erro;

import java.util.Map;
import java.util.Optional;

/**
 * Tradutor único de violação de restrição ({@code 23P01} exclusão, {@code 23505} único) para o
 * {@code codigo} 409 (docs/padroes/api.md). O caso de uso confere a regra antes de gravar; isto
 * cobre só a corrida que escapa da conferência, com a restrição do banco como garantia final.
 */
final class RestricoesDoBanco {

    record Traducao(String codigo, String mensagem) {}

    private static final Traducao SOBREPOSTOS =
            new Traducao("HORARIOS_SOBREPOSTOS", "Há intervalos sobrepostos no mesmo dia.");

    private static final Map<String, Traducao> POR_RESTRICAO =
            Map.of(
                    "ex_horario_funcionamento_intervalo",
                    SOBREPOSTOS,
                    "ex_jornada_barbeiro_intervalo",
                    SOBREPOSTOS,
                    "uk_barbeiro_usuario_id",
                    new Traducao("JA_E_BARBEIRO", "Esta conta já é de um barbeiro."),
                    "uk_usuario_telefone",
                    new Traducao(
                            "TELEFONE_EM_USO",
                            "Este telefone acabou de ser usado em outra conta. Tente de novo."),
                    "uk_excecao_funcionamento_unidade_data",
                    new Traducao(
                            "CONFLITO_DE_ALTERACAO",
                            "Outra pessoa alterou este registro. Tente de novo."),
                    "ex_agendamento_barbeiro",
                    new Traducao(
                            "HORARIO_INDISPONIVEL",
                            "Este horário acabou de ser reservado. Escolha outro."),
                    "ex_agendamento_cliente",
                    new Traducao(
                            "AGENDAMENTO_SOBREPOSTO_CONTA",
                            "O cliente já tem um horário marcado nesse período."));

    private RestricoesDoBanco() {}

    /** Procura o nome de uma restrição conhecida na cadeia de causas da exceção. */
    static Optional<Traducao> traduzir(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            String mensagem = causa.getMessage();
            if (mensagem == null) {
                continue;
            }
            for (Map.Entry<String, Traducao> restricao : POR_RESTRICAO.entrySet()) {
                if (mensagem.contains(restricao.getKey())) {
                    return Optional.of(restricao.getValue());
                }
            }
        }
        return Optional.empty();
    }
}
