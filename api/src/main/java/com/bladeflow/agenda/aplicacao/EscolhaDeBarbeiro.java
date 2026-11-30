package com.bladeflow.agenda.aplicacao;

import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/**
 * "Qualquer um" (P04): entre os barbeiros livres, fica o que tem menos atendimentos ativos no dia;
 * empate por sorteio. Os livres chegam em ordem de id, e o sorteio é injetado: com a mesma semente,
 * o resultado se repete nos testes.
 */
public final class EscolhaDeBarbeiro {

    private EscolhaDeBarbeiro() {}

    public static <T> Optional<T> escolher(
            List<T> livres, ToIntFunction<T> ativosNoDia, RandomGenerator sorteio) {
        if (livres.isEmpty()) {
            return Optional.empty();
        }
        int menor = livres.stream().mapToInt(ativosNoDia).min().orElseThrow();
        List<T> empatados =
                livres.stream().filter(b -> ativosNoDia.applyAsInt(b) == menor).toList();
        return Optional.of(empatados.get(sorteio.nextInt(empatados.size())));
    }
}
