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

    private static final Traducao CICLO =
            new Traducao(
                    "CICLO_DIVERGENTE", "A assinatura acabou de ser renovada. Atualize e confira.");

    private static final Map<String, Traducao> POR_RESTRICAO =
            Map.ofEntries(
                    Map.entry("ex_horario_funcionamento_intervalo", SOBREPOSTOS),
                    Map.entry("ex_jornada_barbeiro_intervalo", SOBREPOSTOS),
                    Map.entry(
                            "uk_barbeiro_usuario_id",
                            new Traducao("JA_E_BARBEIRO", "Esta conta já é de um barbeiro.")),
                    Map.entry(
                            "uk_usuario_telefone",
                            new Traducao(
                                    "TELEFONE_EM_USO",
                                    "Este telefone acabou de ser usado em outra conta. Tente de novo.")),
                    Map.entry(
                            "uk_excecao_funcionamento_unidade_data",
                            new Traducao(
                                    "CONFLITO_DE_ALTERACAO",
                                    "Outra pessoa alterou este registro. Tente de novo.")),
                    Map.entry(
                            "ex_agendamento_barbeiro",
                            new Traducao(
                                    "HORARIO_INDISPONIVEL",
                                    "Este horário acabou de ser reservado. Escolha outro.")),
                    Map.entry(
                            "ex_agendamento_cliente",
                            new Traducao(
                                    "AGENDAMENTO_SOBREPOSTO_CONTA",
                                    "O cliente já tem um horário marcado nesse período.")),
                    Map.entry(
                            "uk_assinatura_cliente_ativo",
                            new Traducao(
                                    "ASSINATURA_ATIVA_EXISTENTE",
                                    "O cliente já tem uma assinatura ativa.")),
                    Map.entry("uk_ciclo_assinatura_assinatura_numero", CICLO),
                    Map.entry("ex_ciclo_assinatura_intervalo", CICLO),
                    Map.entry(
                            "uk_pagamento_agendamento_valido",
                            new Traducao(
                                    "PAGAMENTO_JA_REGISTRADO",
                                    "Este atendimento já tem um pagamento registrado.")),
                    Map.entry(
                            "uk_pagamento_ciclo_valido",
                            new Traducao(
                                    "PAGAMENTO_JA_REGISTRADO",
                                    "Este ciclo já tem um pagamento registrado.")));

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
