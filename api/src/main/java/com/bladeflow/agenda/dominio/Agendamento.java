package com.bladeflow.agenda.dominio;

import com.bladeflow.compartilhado.Dinheiro;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

/**
 * Agendamento com seus itens, em sequência e com o mesmo barbeiro (SPEC 4.1). Preço e duração de
 * cada serviço ficam gravados no item na hora da reserva. Os campos de assinatura entram com o
 * módulo {@code assinatura}.
 */
@Entity
@Table(name = "agendamento")
public class Agendamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long unidadeId;
    private Long clienteId;
    private Long barbeiroId;
    private boolean semPreferencia;
    private boolean encaixe;
    private Instant inicio;
    private Instant fim;

    @Enumerated(EnumType.STRING)
    private Status status;

    private Long assinaturaId;
    private BigDecimal desconto;
    private Long criadoPor;

    @Enumerated(EnumType.STRING)
    private Origem origem;

    private Instant criadoEm;

    private Long canceladoPor;
    private Instant canceladoEm;

    @Enumerated(EnumType.STRING)
    private Origem origemCancelamento;

    @Enumerated(EnumType.STRING)
    private MotivoCancelamento motivoCancelamento;

    @OneToMany(mappedBy = "agendamento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<AgendamentoItem> itens = new ArrayList<>();

    protected Agendamento() {}

    /** {@code saldoCicloId} nulo = avulso. */
    public record ItemReservado(
            long servicoId, BigDecimal preco, int duracaoMinutos, Long saldoCicloId) {}

    /** Reserva avulsa: {@code fim} é o início mais a soma das durações. Encaixe só pelo painel. */
    public static Agendamento reservar(
            boolean encaixe,
            long unidadeId,
            long clienteId,
            long barbeiroId,
            boolean semPreferencia,
            Instant inicio,
            List<ItemReservado> itens,
            Origem origem,
            long criadoPor,
            Instant agora,
            Long assinaturaId) {
        Agendamento agendamento = new Agendamento();
        agendamento.assinaturaId = assinaturaId;
        agendamento.unidadeId = unidadeId;
        agendamento.clienteId = clienteId;
        agendamento.barbeiroId = barbeiroId;
        agendamento.semPreferencia = semPreferencia;
        agendamento.encaixe = encaixe;
        agendamento.inicio = inicio;
        long minutos = itens.stream().mapToLong(ItemReservado::duracaoMinutos).sum();
        agendamento.fim = inicio.plusSeconds(minutos * 60);
        agendamento.status = Status.AGENDADO;
        agendamento.desconto = Dinheiro.de("0");
        agendamento.origem = origem;
        agendamento.criadoPor = criadoPor;
        agendamento.criadoEm = agora;
        itens.forEach(i ->
                agendamento.itens.add(
                        new AgendamentoItem(
                                agendamento,
                                i.servicoId(),
                                i.preco(),
                                i.duracaoMinutos(),
                                i.saldoCicloId())));
        return agendamento;
    }

    public BigDecimal total() {
        return Dinheiro.normalizar(
                itens.stream()
                        .map(AgendamentoItem::getPrecoSnapshot)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .subtract(desconto));
    }

    /** O que o cliente paga no balcão: itens avulsos menos o desconto (SPEC 4.5). */
    public BigDecimal valorDevido() {
        BigDecimal avulsos =
                itens.stream()
                        .filter(i -> !i.isCoberto())
                        .map(AgendamentoItem::getPrecoSnapshot)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        return Dinheiro.normalizar(avulsos.subtract(desconto).max(BigDecimal.ZERO));
    }

    public BigDecimal getDesconto() {
        return Dinheiro.normalizar(desconto);
    }

    public Long getAssinaturaId() {
        return assinaturaId;
    }

    public Long getId() {
        return id;
    }

    public long getUnidadeId() {
        return unidadeId;
    }

    public long getClienteId() {
        return clienteId;
    }

    public Long getBarbeiroId() {
        return barbeiroId;
    }

    public boolean isSemPreferencia() {
        return semPreferencia;
    }

    public boolean isEncaixe() {
        return encaixe;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public Status getStatus() {
        return status;
    }

    public Origem getOrigem() {
        return origem;
    }

    public long getCriadoPor() {
        return criadoPor;
    }

    public Long getCanceladoPor() {
        return canceladoPor;
    }

    public Instant getCanceladoEm() {
        return canceladoEm;
    }

    public Origem getOrigemCancelamento() {
        return origemCancelamento;
    }

    public MotivoCancelamento getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public List<AgendamentoItem> getItens() {
        return List.copyOf(itens);
    }
}
