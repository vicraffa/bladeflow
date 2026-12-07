package com.bladeflow.assinatura.aplicacao;

import com.bladeflow.assinatura.PagamentoDoCiclo;
import com.bladeflow.assinatura.UsoDosSaldos;
import com.bladeflow.assinatura.infra.AssinaturasJdbc;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Assinatura;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Ciclo;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Saldo;
import com.bladeflow.assinatura.infra.PlanosJdbc;
import com.bladeflow.assinatura.infra.PlanosJdbc.Plano;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.ClienteDaAgenda;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leituras de assinatura (SPEC 4.4, painel-v1): a recepção vê todas (só o ADMIN altera), o cliente
 * só a própria. A situação é calculada pelas datas do ciclo, sem depender do job.
 */
@Service
@Transactional(readOnly = true)
public class ConsultasDeAssinatura {

    public enum Filtro {
        ATIVAS,
        VENCENDO
    }

    /** O que o painel mostra ao lado do status. */
    public enum Situacao {
        A_VENCER,
        VENCE_AMANHA,
        VENCE_HOJE,
        RENOVADA,
        CANCELAMENTO_AGENDADO,
        EXPIRADA,
        CANCELADA
    }

    /** {@code total} e {@code disponivel} nulos = ilimitado. */
    public record SaldoVisto(
            long servicoId,
            String nome,
            Integer total,
            int reservado,
            int usado,
            Integer disponivel) {}

    public record CicloVisto(
            long id,
            int numero,
            LocalDate inicio,
            LocalDate fim,
            LocalDate validoAte,
            BigDecimal precoPago,
            List<SaldoVisto> saldos,
            PagamentoDoCiclo.PagamentoDoCicloVisto pagamento) {}

    /** O que a lista de clientes mostra da assinatura (a ativa ou a mais recente). */
    public record ResumoDaAssinatura(
            long id, Situacao situacao, String planoNome, LocalDate validoAte) {}

    public record AssinaturaVista(
            long id,
            long clienteId,
            String clienteNome,
            long planoId,
            String planoNome,
            int maxAgendamentosFuturos,
            String status,
            Situacao situacao,
            LocalDate dataBase,
            Instant cancelamentoAgendadoEm,
            LocalDate validoAte,
            CicloVisto cicloAtual,
            CicloVisto cicloFuturo) {}

    private final AssinaturasJdbc assinaturas;
    private final PlanosJdbc planos;
    private final CatalogoDaAgenda catalogo;
    private final UsoDosSaldos uso;
    private final PagamentoDoCiclo pagamentos;
    private final Clock relogio;

    ConsultasDeAssinatura(
            AssinaturasJdbc assinaturas,
            PlanosJdbc planos,
            CatalogoDaAgenda catalogo,
            UsoDosSaldos uso,
            PagamentoDoCiclo pagamentos,
            Clock relogio) {
        this.uso = uso;
        this.pagamentos = pagamentos;
        this.assinaturas = assinaturas;
        this.planos = planos;
        this.catalogo = catalogo;
        this.relogio = relogio;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public AssinaturaVista detalhe(long id) {
        return vistas(List.of(assinaturas.porId(id).orElseThrow(Assinaturas::naoEncontrada)))
                .getFirst();
    }

    /** A ativa do cliente, ou a mais recente (a ficha mostra "Expirada em…"). */
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public AssinaturaVista doCliente(long clienteId) {
        return vistas(
                        List.of(
                                assinaturas
                                        .doCliente(clienteId)
                                        .orElseThrow(ConsultasDeAssinatura::semAssinatura)))
                .getFirst();
    }

    @PreAuthorize("hasRole('CLIENTE')")
    public AssinaturaVista minha(UsuarioAutenticado usuario) {
        long cliente =
                catalogo.clienteDoUsuario(usuario.usuarioId())
                        .orElseThrow(ConsultasDeAssinatura::semAssinatura);
        return vistas(
                        List.of(
                                assinaturas
                                        .doCliente(cliente)
                                        .orElseThrow(ConsultasDeAssinatura::semAssinatura)))
                .getFirst();
    }

    /** Ativas em vigor; "vencendo" = último dia válido nos próximos 7 dias e sem ciclo futuro. */
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public List<AssinaturaVista> lista(Filtro filtro) {
        LocalDate hoje = hoje();
        return vistas(assinaturas.ativas()).stream()
                .filter(a -> a.cicloAtual() != null || a.cicloFuturo() != null)
                .filter(a ->
                        filtro != Filtro.VENCENDO
                                || (a.cicloFuturo() == null
                                        && !a.validoAte().isAfter(hoje.plusDays(6))))
                .toList();
    }

    /** Todos os ciclos da assinatura, do mais recente ao mais antigo, com saldos e pagamento. */
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public List<CicloVisto> ciclos(long assinaturaId) {
        assinaturas.porId(assinaturaId).orElseThrow(Assinaturas::naoEncontrada);
        List<Ciclo> dela = assinaturas.ciclos(assinaturaId);
        List<Long> cicloIds = dela.stream().map(Ciclo::id).toList();
        Map<Long, List<Saldo>> saldos =
                assinaturas.saldos(cicloIds).stream()
                        .collect(Collectors.groupingBy(Saldo::cicloId));
        Set<Long> servicos = new HashSet<>();
        saldos.values().forEach(l -> l.forEach(s -> servicos.add(s.servicoId())));
        Map<Long, String> nomes = catalogo.nomesDosServicos(servicos);
        Map<Long, UsoDosSaldos.Uso> usos =
                uso.porSaldo(
                        saldos.values().stream().flatMap(List::stream).map(Saldo::id).toList());
        Map<Long, PagamentoDoCiclo.PagamentoDoCicloVisto> pagos = pagamentos.validos(cicloIds);
        return dela.reversed().stream().map(c -> ciclo(c, saldos, nomes, usos, pagos)).toList();
    }

    /** Resumo por cliente (a ativa ou a mais recente); cliente sem assinatura fica fora do mapa. */
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public Map<Long, ResumoDaAssinatura> resumos(Collection<Long> clienteIds) {
        List<Assinatura> lista =
                clienteIds.stream()
                        .map(assinaturas::doCliente)
                        .flatMap(java.util.Optional::stream)
                        .toList();
        return vistas(lista).stream()
                .collect(
                        Collectors.toMap(
                                AssinaturaVista::clienteId,
                                a ->
                                        new ResumoDaAssinatura(
                                                a.id(),
                                                a.situacao(),
                                                a.planoNome(),
                                                a.validoAte())));
    }

    private List<AssinaturaVista> vistas(List<Assinatura> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        LocalDate hoje = hoje();
        Map<Long, Plano> porPlano =
                planos.listar(true).stream()
                        .collect(Collectors.toMap(Plano::id, Function.identity()));
        Map<Long, ClienteDaAgenda> clientes =
                catalogo.clientes(lista.stream().map(Assinatura::clienteId).toList());
        Map<Long, List<Ciclo>> ciclos =
                lista.stream()
                        .collect(Collectors.toMap(Assinatura::id, a -> assinaturas.ciclos(a.id())));
        List<Long> cicloIds =
                ciclos.values().stream().flatMap(List::stream).map(Ciclo::id).toList();
        Map<Long, List<Saldo>> saldos =
                assinaturas.saldos(cicloIds).stream()
                        .collect(Collectors.groupingBy(Saldo::cicloId));
        Set<Long> servicos = new HashSet<>();
        saldos.values().forEach(l -> l.forEach(s -> servicos.add(s.servicoId())));
        Map<Long, String> nomes = catalogo.nomesDosServicos(servicos);
        Map<Long, UsoDosSaldos.Uso> usos =
                uso.porSaldo(
                        saldos.values().stream().flatMap(List::stream).map(Saldo::id).toList());
        Map<Long, PagamentoDoCiclo.PagamentoDoCicloVisto> pagos = pagamentos.validos(cicloIds);

        return lista.stream()
                .map(a -> {
                    List<Ciclo> dela = ciclos.get(a.id());
                    Ciclo atual =
                            dela.stream()
                                    .filter(c ->
                                            !hoje.isBefore(c.inicio()) && hoje.isBefore(c.fim()))
                                    .findFirst()
                                    .orElse(null);
                    Ciclo futuro =
                            dela.stream()
                                    .filter(c -> c.inicio().isAfter(hoje))
                                    .findFirst()
                                    .orElse(null);
                    Ciclo ultimo = dela.getLast();
                    Plano plano = porPlano.get(a.planoId());
                    ClienteDaAgenda cliente = clientes.get(a.clienteId());
                    LocalDate validoAte = ultimo.fim().minusDays(1);
                    return new AssinaturaVista(
                            a.id(),
                            a.clienteId(),
                            cliente == null ? "" : cliente.nome(),
                            a.planoId(),
                            plano.nome(),
                            plano.maxAgendamentosFuturos(),
                            statusEfetivo(a, ultimo, hoje),
                            situacao(a, ultimo, futuro, validoAte, hoje),
                            a.dataBase(),
                            a.cancelamentoAgendadoEm(),
                            validoAte,
                            ciclo(atual, saldos, nomes, usos, pagos),
                            ciclo(futuro, saldos, nomes, usos, pagos));
                })
                .toList();
    }

    /** ATIVA com o último ciclo terminado já é EXPIRADA (ou CANCELADA), mesmo antes do job. */
    private static String statusEfetivo(Assinatura a, Ciclo ultimo, LocalDate hoje) {
        if ("ATIVA".equals(a.status()) && !ultimo.fim().isAfter(hoje)) {
            return a.cancelamentoAgendado() ? "CANCELADA" : "EXPIRADA";
        }
        return a.status();
    }

    private static Situacao situacao(
            Assinatura a, Ciclo ultimo, Ciclo futuro, LocalDate validoAte, LocalDate hoje) {
        String status = statusEfetivo(a, ultimo, hoje);
        if ("EXPIRADA".equals(status)) {
            return Situacao.EXPIRADA;
        }
        if ("CANCELADA".equals(status)) {
            return Situacao.CANCELADA;
        }
        if (a.cancelamentoAgendado()) {
            return Situacao.CANCELAMENTO_AGENDADO;
        }
        if (futuro != null) {
            return Situacao.RENOVADA;
        }
        if (validoAte.equals(hoje)) {
            return Situacao.VENCE_HOJE;
        }
        return validoAte.equals(hoje.plusDays(1)) ? Situacao.VENCE_AMANHA : Situacao.A_VENCER;
    }

    private static CicloVisto ciclo(
            Ciclo c,
            Map<Long, List<Saldo>> saldos,
            Map<Long, String> nomes,
            Map<Long, UsoDosSaldos.Uso> usos,
            Map<Long, PagamentoDoCiclo.PagamentoDoCicloVisto> pagos) {
        if (c == null) {
            return null;
        }
        return new CicloVisto(
                c.id(),
                c.numero(),
                c.inicio(),
                c.fim(),
                c.fim().minusDays(1),
                c.precoPago(),
                saldos.getOrDefault(c.id(), List.of()).stream()
                        .map(s -> {
                            UsoDosSaldos.Uso u =
                                    usos.getOrDefault(s.id(), new UsoDosSaldos.Uso(0, 0));
                            return new SaldoVisto(
                                    s.servicoId(),
                                    nomes.getOrDefault(s.servicoId(), ""),
                                    s.total(),
                                    u.reservado(),
                                    u.usado(),
                                    s.total() == null ? null : s.total() - s.usada());
                        })
                        .toList(),
                pagos.get(c.id()));
    }

    private LocalDate hoje() {
        return LocalDate.ofInstant(relogio.instant(), Fuso.SAO_PAULO);
    }

    private static NaoEncontradoException semAssinatura() {
        return new NaoEncontradoException("Nenhuma assinatura encontrada.");
    }
}
