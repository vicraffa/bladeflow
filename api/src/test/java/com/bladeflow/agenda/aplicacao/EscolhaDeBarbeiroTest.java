package com.bladeflow.agenda.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** "Qualquer um" (P04): menos atendimentos no dia; empate por sorteio reproduzível. */
class EscolhaDeBarbeiroTest {

    record Barbeiro(String nome, int ativosNoDia) {}

    @Test
    void ficaComQuemTemMenosAtendimentosNoDia() {
        List<Barbeiro> livres =
                List.of(new Barbeiro("Ana", 3), new Barbeiro("Bruno", 1), new Barbeiro("Caio", 2));

        assertThat(EscolhaDeBarbeiro.escolher(livres, Barbeiro::ativosNoDia, new Random(1)))
                .get()
                .extracting(Barbeiro::nome)
                .isEqualTo("Bruno");
    }

    @Test
    void empateESorteadoEAMesmaSementeRepete() {
        List<Barbeiro> livres =
                List.of(new Barbeiro("Ana", 1), new Barbeiro("Bruno", 1), new Barbeiro("Caio", 2));
        Set<String> sorteados = new HashSet<>();
        Random sorteio = new Random(42);
        for (int i = 0; i < 50; i++) {
            sorteados.add(
                    EscolhaDeBarbeiro.escolher(livres, Barbeiro::ativosNoDia, sorteio)
                            .orElseThrow()
                            .nome());
        }

        assertThat(sorteados).containsExactlyInAnyOrder("Ana", "Bruno");
        assertThat(EscolhaDeBarbeiro.escolher(livres, Barbeiro::ativosNoDia, new Random(7)))
                .isEqualTo(
                        EscolhaDeBarbeiro.escolher(livres, Barbeiro::ativosNoDia, new Random(7)));
    }

    @Test
    void semLivresNaoEscolheNinguem() {
        assertThat(
                        EscolhaDeBarbeiro.escolher(
                                List.<Barbeiro>of(), Barbeiro::ativosNoDia, new Random(1)))
                .isEmpty();
    }
}
