package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.dominio.Horarios.Faixa;
import com.bladeflow.agenda.dominio.Horarios.Ocupado;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.BarbeiroDoDia;
import com.bladeflow.cadastro.CatalogoDaAgenda.IntervaloDoDia;
import com.bladeflow.cadastro.CatalogoDaAgenda.ServicoDaAgenda;
import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Monta o dia de uma reserva: serviços, barbeiros que fazem todos eles, a janela de cada um
 * (funcionamento ∩ jornada) e o que já está ocupado (bloqueios e agendamentos ativos). Usado pela
 * disponibilidade e, de novo depois das travas, pela criação.
 */
@Component
class DiaDaReserva {

    static final Duration ANTECEDENCIA = Duration.ofHours(1);

    /** Um barbeiro que faz todos os serviços, com o que ele precisa para a conta do dia. */
    record Candidato(
            BarbeiroDoDia barbeiro,
            List<Faixa> janela,
            List<Ocupado> ocupados,
            List<Ocupado> bloqueios,
            List<Ocupado> agendados,
            int ativosNoDia) {

        long id() {
            return barbeiro.id();
        }

        BigDecimal preco(List<ServicoDaAgenda> servicos) {
            return Dinheiro.normalizar(
                    servicos.stream()
                            .map(s -> barbeiro.precos().get(s.id()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add));
        }
    }

    /** Barbeiro ativo da unidade que não faz algum dos serviços pedidos. */
    record DeFora(long id, String nome, List<String> servicosQueNaoFaz) {}

    record Dia(
            LocalDate data,
            List<ServicoDaAgenda> servicos,
            int duracaoMinutos,
            List<Candidato> candidatos,
            List<DeFora> deFora,
            Instant minimo,
            List<Faixa> funcionamento) {}

    private final CatalogoDaAgenda catalogo;
    private final AgendamentoRepository agendamentos;
    private final Clock relogio;

    DiaDaReserva(CatalogoDaAgenda catalogo, AgendamentoRepository agendamentos, Clock relogio) {
        this.catalogo = catalogo;
        this.agendamentos = agendamentos;
        this.relogio = relogio;
    }

    /** Unidade ativa; inexistente ou inativa = 404 para quem agenda. */
    void exigirUnidade(long unidadeId) {
        catalogo.unidade(unidadeId)
                .filter(CatalogoDaAgenda.UnidadeDaAgenda::ativa)
                .orElseThrow(() -> new NaoEncontradoException("Unidade não encontrada."));
    }

    /** Serviços ativos, sem repetição, na ordem pedida. */
    List<ServicoDaAgenda> servicos(List<Long> servicoIds) {
        if (servicoIds == null || servicoIds.isEmpty()) {
            throw new EntradaInvalidaException("servicoIds", "Escolha pelo menos um serviço.");
        }
        if (new HashSet<>(servicoIds).size() != servicoIds.size()) {
            throw new EntradaInvalidaException("servicoIds", "Serviço repetido na lista.");
        }
        List<ServicoDaAgenda> servicos = catalogo.servicos(servicoIds);
        if (servicos.size() != servicoIds.size()) {
            throw new NaoEncontradoException("Serviço não encontrado.");
        }
        for (ServicoDaAgenda servico : servicos) {
            if (!servico.ativo()) {
                throw new RegraNegocioException(
                        "SERVICO_INATIVO", "O serviço " + servico.nome() + " não está disponível.");
            }
        }
        return servicos;
    }

    /** A data vai de hoje até hoje + 1 mês, em São Paulo (SPEC 4.1). */
    void exigirHorizonte(LocalDate data) {
        LocalDate hoje = hoje();
        if (data.isBefore(hoje) || data.isAfter(hoje.plusMonths(1))) {
            throw new RegraNegocioException(
                    "FORA_DO_HORIZONTE", "Escolha uma data de hoje até um mês para a frente.");
        }
    }

    Dia montar(long unidadeId, LocalDate data, List<ServicoDaAgenda> servicos) {
        int duracao = servicos.stream().mapToInt(ServicoDaAgenda::duracaoMinutos).sum();
        List<Long> servicoIds = servicos.stream().map(ServicoDaAgenda::id).toList();
        List<Faixa> funcionamento = faixas(catalogo.funcionamento(unidadeId, data));
        List<BarbeiroDoDia> barbeiros = catalogo.barbeirosDoDia(unidadeId, data);
        List<BarbeiroDoDia> fazem = barbeiros.stream().filter(b -> b.fazTodos(servicoIds)).toList();
        List<DeFora> deFora =
                barbeiros.stream()
                        .filter(b -> !b.fazTodos(servicoIds))
                        .map(b ->
                                new DeFora(
                                        b.id(),
                                        b.nome(),
                                        servicos.stream()
                                                .filter(s -> !b.precos().containsKey(s.id()))
                                                .map(ServicoDaAgenda::nome)
                                                .toList()))
                        .toList();

        Instant inicioDoDia = data.atStartOfDay(Fuso.SAO_PAULO).toInstant();
        Instant fimDoDia = data.plusDays(1).atStartOfDay(Fuso.SAO_PAULO).toInstant();
        Map<Long, List<Agendamento>> ativos =
                fazem.isEmpty()
                        ? Map.of()
                        : agendamentos
                                .ativosDosBarbeiros(
                                        fazem.stream().map(BarbeiroDoDia::id).toList(),
                                        inicioDoDia,
                                        fimDoDia)
                                .stream()
                                .collect(Collectors.groupingBy(Agendamento::getBarbeiroId));

        List<Candidato> candidatos =
                fazem.stream()
                        .map(b -> {
                            List<Agendamento> doBarbeiro = ativos.getOrDefault(b.id(), List.of());
                            List<Ocupado> bloqueios =
                                    b.bloqueios().stream()
                                            .map(x -> new Ocupado(x.inicio(), x.fim()))
                                            .toList();
                            List<Ocupado> agendados =
                                    doBarbeiro.stream()
                                            .map(a -> new Ocupado(a.getInicio(), a.getFim()))
                                            .toList();
                            List<Ocupado> ocupados = new java.util.ArrayList<>(bloqueios);
                            ocupados.addAll(agendados);
                            return new Candidato(
                                    b,
                                    Horarios.intersecao(funcionamento, faixas(b.jornada())),
                                    List.copyOf(ocupados),
                                    bloqueios,
                                    agendados,
                                    doBarbeiro.size());
                        })
                        .toList();
        return new Dia(
                data,
                servicos,
                duracao,
                candidatos,
                deFora,
                Instant.now(relogio).plus(ANTECEDENCIA),
                funcionamento);
    }

    Set<Long> idsDosCandidatos(Dia dia) {
        return dia.candidatos().stream().map(Candidato::id).collect(Collectors.toSet());
    }

    LocalDate hoje() {
        return LocalDate.ofInstant(relogio.instant(), Fuso.SAO_PAULO);
    }

    private static List<Faixa> faixas(List<IntervaloDoDia> intervalos) {
        return intervalos.stream().map(i -> new Faixa(i.inicio(), i.fim())).toList();
    }
}
