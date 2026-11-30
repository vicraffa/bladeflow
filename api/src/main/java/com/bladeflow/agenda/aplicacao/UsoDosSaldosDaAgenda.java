package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.infra.ItensJdbc;
import com.bladeflow.assinatura.UsoDosSaldos;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Implementa a porta do {@code assinatura}: reservado e usado de cada saldo (P38, ADR-0025). */
@Component
class UsoDosSaldosDaAgenda implements UsoDosSaldos {

    private final ItensJdbc itens;

    UsoDosSaldosDaAgenda(ItensJdbc itens) {
        this.itens = itens;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Uso> porSaldo(Collection<Long> saldoIds) {
        return itens.contagemPorSaldo(saldoIds).entrySet().stream()
                .collect(
                        Collectors.toMap(
                                Map.Entry::getKey,
                                e -> new Uso(e.getValue().reservado(), e.getValue().usado())));
    }
}
