package com.bladeflow.cadastro;

import com.bladeflow.cadastro.dominio.Barbeiro;
import com.bladeflow.cadastro.dominio.Intervalo;
import com.bladeflow.cadastro.dominio.Servico;
import com.bladeflow.cadastro.dominio.Unidade;
import com.bladeflow.cadastro.infra.BarbeiroRepository;
import com.bladeflow.cadastro.infra.BloqueioRepository;
import com.bladeflow.cadastro.infra.ClientesJdbc;
import com.bladeflow.cadastro.infra.HorariosJdbc;
import com.bladeflow.cadastro.infra.HorariosJdbc.Excecao;
import com.bladeflow.cadastro.infra.HorariosJdbc.ServicoDoBarbeiro;
import com.bladeflow.cadastro.infra.ServicoRepository;
import com.bladeflow.cadastro.infra.UnidadeRepository;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.identidade.ContasDaEquipe;
import com.bladeflow.identidade.ContasDaEquipe.Contato;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API pública do cadastro para a agenda (ADR-0021): unidade, funcionamento do dia, serviços,
 * barbeiros com jornada, bloqueios e preços, clientes e as travas. A agenda não lê as tabelas do
 * cadastro diretamente.
 */
@Service
@Transactional(readOnly = true)
public class CatalogoDaAgenda {

    public record UnidadeDaAgenda(
            long id, String nome, boolean ativa, int antecedenciaCancelamentoHoras) {}

    /** Intervalo do dia em hora de parede de São Paulo, {@code [inicio, fim)}. */
    public record IntervaloDoDia(LocalTime inicio, LocalTime fim) {}

    /** Período em instantes, {@code [inicio, fim)}. */
    public record Periodo(Instant inicio, Instant fim) {}

    public record ServicoDaAgenda(long id, String nome, int duracaoMinutos, boolean ativo) {}

    /**
     * Barbeiro ativo alocado na unidade, com a jornada do dia, os bloqueios que tocam o dia e o
     * preço de cada serviço ativo que ele faz.
     */
    public record BarbeiroDoDia(
            long id,
            long usuarioId,
            String nome,
            List<IntervaloDoDia> jornada,
            List<Periodo> bloqueios,
            Map<Long, BigDecimal> precos) {

        public boolean fazTodos(Collection<Long> servicoIds) {
            return precos.keySet().containsAll(servicoIds);
        }
    }

    public record ClienteDaAgenda(long id, long usuarioId, String nome, String telefone) {}

    private final UnidadeRepository unidades;
    private final ServicoRepository servicos;
    private final BarbeiroRepository barbeiros;
    private final BloqueioRepository bloqueios;
    private final HorariosJdbc horarios;
    private final ClientesJdbc clientes;
    private final ContasDaEquipe contas;

    CatalogoDaAgenda(
            UnidadeRepository unidades,
            ServicoRepository servicos,
            BarbeiroRepository barbeiros,
            BloqueioRepository bloqueios,
            HorariosJdbc horarios,
            ClientesJdbc clientes,
            ContasDaEquipe contas) {
        this.unidades = unidades;
        this.servicos = servicos;
        this.barbeiros = barbeiros;
        this.bloqueios = bloqueios;
        this.horarios = horarios;
        this.clientes = clientes;
        this.contas = contas;
    }

    public Optional<UnidadeDaAgenda> unidade(long id) {
        return unidades.findById(id)
                .map(u ->
                        new UnidadeDaAgenda(
                                u.getId(),
                                u.getNome(),
                                u.isAtiva(),
                                u.getAntecedenciaCancelamentoHoras()));
    }

    public Map<Long, String> nomesDasUnidades(Collection<Long> ids) {
        return unidades.findAllById(ids).stream()
                .collect(Collectors.toMap(Unidade::getId, Unidade::getNome));
    }

    /**
     * Funcionamento da unidade na data: a exceção da data substitui a semana; exceção sem horários
     * = fechado (P33, P34).
     */
    public List<IntervaloDoDia> funcionamento(long unidadeId, LocalDate data) {
        Optional<Excecao> excecao = horarios.excecao(unidadeId, data);
        if (excecao.isPresent()) {
            Excecao e = excecao.get();
            return e.abre() == null ? List.of() : List.of(new IntervaloDoDia(e.abre(), e.fecha()));
        }
        int dia = data.getDayOfWeek().getValue();
        return horarios.funcionamento(unidadeId).stream()
                .filter(i -> i.diaSemana() == dia)
                .map(i -> new IntervaloDoDia(i.inicio(), i.fim()))
                .toList();
    }

    /** Serviços pedidos, na ordem dos ids; ausentes ficam de fora. */
    public List<ServicoDaAgenda> servicos(List<Long> ids) {
        Map<Long, Servico> porId =
                servicos.findAllById(ids).stream()
                        .collect(Collectors.toMap(Servico::getId, s -> s));
        return ids.stream()
                .filter(porId::containsKey)
                .map(porId::get)
                .map(s ->
                        new ServicoDaAgenda(
                                s.getId(), s.getNome(), s.getDuracaoMinutos(), s.isAtivo()))
                .toList();
    }

    public Map<Long, String> nomesDosServicos(Collection<Long> ids) {
        return servicos.findAllById(ids).stream()
                .collect(Collectors.toMap(Servico::getId, Servico::getNome));
    }

    /**
     * Barbeiros ativos da unidade (ordem crescente de id) com jornada, bloqueios e preços do dia.
     */
    public List<BarbeiroDoDia> barbeirosDoDia(long unidadeId, LocalDate data) {
        List<Barbeiro> lista =
                barbeiros.findAllByUnidadeIdOrderByIdAsc(unidadeId).stream()
                        .filter(Barbeiro::isAtivo)
                        .toList();
        if (lista.isEmpty()) {
            return List.of();
        }
        List<Long> ids = lista.stream().map(Barbeiro::getId).toList();
        int dia = data.getDayOfWeek().getValue();
        Instant inicioDoDia = data.atStartOfDay(Fuso.SAO_PAULO).toInstant();
        Instant fimDoDia = data.plusDays(1).atStartOfDay(Fuso.SAO_PAULO).toInstant();
        Map<Long, Map<Long, BigDecimal>> precos = new HashMap<>();
        for (ServicoDoBarbeiro s : horarios.servicosDosBarbeiros(ids)) {
            if (s.servicoAtivo()) {
                precos.computeIfAbsent(s.barbeiroId(), k -> new HashMap<>())
                        .put(s.servicoId(), s.preco());
            }
        }
        Map<Long, String> nomes = contas.nomes(lista.stream().map(Barbeiro::getUsuarioId).toList());
        return lista.stream()
                .map(b -> {
                    List<IntervaloDoDia> jornada =
                            horarios.jornada(b.getId()).stream()
                                    .filter((Intervalo i) -> i.diaSemana() == dia)
                                    .map(i -> new IntervaloDoDia(i.inicio(), i.fim()))
                                    .toList();
                    List<Periodo> bloqueiosDoDia =
                            bloqueios
                                    .findAllByBarbeiroIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
                                            b.getId(), fimDoDia, inicioDoDia)
                                    .stream()
                                    .map(x -> new Periodo(x.getInicio(), x.getFim()))
                                    .toList();
                    return new BarbeiroDoDia(
                            b.getId(),
                            b.getUsuarioId(),
                            nomes.getOrDefault(b.getUsuarioId(), ""),
                            jornada,
                            bloqueiosDoDia,
                            Map.copyOf(precos.getOrDefault(b.getId(), Map.of())));
                })
                .toList();
    }

    /** Bloqueio com o motivo, para a grade do painel (o motivo aparece escrito no bloqueio). */
    public record BloqueioDoDia(Instant inicio, Instant fim, String motivo) {}

    /** Bloqueios do barbeiro que tocam a data, por início. */
    public List<BloqueioDoDia> bloqueiosDoDia(long barbeiroId, LocalDate data) {
        return bloqueios
                .findAllByBarbeiroIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
                        barbeiroId,
                        data.plusDays(1).atStartOfDay(Fuso.SAO_PAULO).toInstant(),
                        data.atStartOfDay(Fuso.SAO_PAULO).toInstant())
                .stream()
                .map(b -> new BloqueioDoDia(b.getInicio(), b.getFim(), b.getMotivo()))
                .toList();
    }

    /** Barbeiro do usuário (perfil BARBEIRO), para filtrar a agenda dele. */
    public Optional<Long> barbeiroDoUsuario(long usuarioId) {
        return barbeiros.findByUsuarioId(usuarioId).map(Barbeiro::getId);
    }

    public Map<Long, String> nomesDosBarbeiros(Collection<Long> barbeiroIds) {
        List<Barbeiro> lista = barbeiros.findAllById(barbeiroIds);
        Map<Long, String> porUsuario =
                contas.nomes(lista.stream().map(Barbeiro::getUsuarioId).toList());
        Map<Long, String> nomes = new HashMap<>();
        lista.forEach(b -> nomes.put(b.getId(), porUsuario.getOrDefault(b.getUsuarioId(), "")));
        return nomes;
    }

    public Optional<Long> clienteDoUsuario(long usuarioId) {
        return clientes.porUsuario(usuarioId);
    }

    /** Clientes por id, com nome e telefone da conta. */
    public Map<Long, ClienteDaAgenda> clientes(Collection<Long> clienteIds) {
        Map<Long, Long> usuarios = clientes.usuarios(clienteIds);
        Map<Long, Contato> contatos = contas.contatos(usuarios.values());
        Map<Long, ClienteDaAgenda> mapa = new HashMap<>();
        usuarios.forEach((clienteId, usuarioId) -> {
            Contato c = contatos.get(usuarioId);
            mapa.put(
                    clienteId,
                    new ClienteDaAgenda(
                            clienteId,
                            usuarioId,
                            c == null ? "" : c.nome(),
                            c == null ? null : c.telefone()));
        });
        return mapa;
    }

    /** Trava o cliente; {@code false} se não existe. Sempre antes dos barbeiros (SPEC 6.2). */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean travarCliente(long clienteId) {
        return clientes.travar(clienteId);
    }

    /** Trava os barbeiros em ordem crescente de id (SPEC 6.2, sem deadlock). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void travarBarbeiros(Collection<Long> barbeiroIds) {
        barbeiroIds.stream().sorted().distinct().forEach(barbeiros::travar);
    }

    /** Barbeiro com a unidade atual, para as mudanças com agenda futura (P12, P14). */
    public record BarbeiroDoCadastro(long id, long unidadeId, boolean ativo) {}

    public Optional<BarbeiroDoCadastro> barbeiro(long id) {
        return barbeiros
                .findById(id)
                .map(b -> new BarbeiroDoCadastro(b.getId(), b.getUnidadeId(), b.isAtivo()));
    }

    /** Ids dos barbeiros ativos da unidade, em ordem crescente. */
    public List<Long> idsDosBarbeirosAtivos(long unidadeId) {
        return barbeiros.findAllByUnidadeIdOrderByIdAsc(unidadeId).stream()
                .filter(Barbeiro::isAtivo)
                .map(Barbeiro::getId)
                .toList();
    }

    /** Trava a unidade (ordem do cadastro: unidade antes dos barbeiros). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void travarUnidade(long unidadeId) {
        unidades.travar(unidadeId);
    }
}
