package com.bladeflow.agenda.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Serviço do agendamento, com preço e duração gravados na reserva: mudar o serviço depois não muda
 * o agendamento (SPEC 4.1). {@code saldo_ciclo_id} nulo = avulso.
 */
@Entity
@Table(name = "agendamento_item")
public class AgendamentoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agendamento_id")
    private Agendamento agendamento;

    private Long servicoId;
    private BigDecimal precoSnapshot;
    private short duracaoSnapshot;
    private Long saldoCicloId;
    private java.time.Instant creditoDevolvidoEm;

    protected AgendamentoItem() {}

    AgendamentoItem(
            Agendamento agendamento,
            long servicoId,
            BigDecimal preco,
            int duracao,
            Long saldoCicloId) {
        this.agendamento = agendamento;
        this.servicoId = servicoId;
        this.precoSnapshot = preco;
        this.duracaoSnapshot = (short) duracao;
        this.saldoCicloId = saldoCicloId;
    }

    /** Coberto pela assinatura (consome crédito, ou ilimitado). */
    public boolean isCoberto() {
        return saldoCicloId != null;
    }

    public Long getSaldoCicloId() {
        return saldoCicloId;
    }

    public java.time.Instant getCreditoDevolvidoEm() {
        return creditoDevolvidoEm;
    }

    public long getServicoId() {
        return servicoId;
    }

    public BigDecimal getPrecoSnapshot() {
        return precoSnapshot;
    }

    public int getDuracaoSnapshot() {
        return duracaoSnapshot;
    }
}
