package com.bladeflow.cadastro.aplicacao;

import com.bladeflow.cadastro.dominio.Barbeiro;
import com.bladeflow.cadastro.dominio.Bloqueio;
import com.bladeflow.cadastro.dominio.Intervalo;
import com.bladeflow.cadastro.dominio.Servico;
import com.bladeflow.cadastro.dominio.Unidade;
import com.bladeflow.cadastro.infra.BarbeiroRepository;
import com.bladeflow.cadastro.infra.BloqueioRepository;
import com.bladeflow.cadastro.infra.HorariosJdbc;
import com.bladeflow.cadastro.infra.HorariosJdbc.Excecao;
import com.bladeflow.cadastro.infra.HorariosJdbc.ServicoDoBarbeiro;
import com.bladeflow.cadastro.infra.ServicoRepository;
import com.bladeflow.cadastro.infra.UnidadeRepository;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.identidade.ContasDaEquipe;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leituras do cadastro. Listas para qualquer usuário autenticado (o app agenda a partir delas);
 * inativos, jornada e bloqueios só para o ADMIN.
 */
@Service
@Transactional(readOnly = true)
public class ConsultasDoCadastro {

    static final int PERIODO_MAXIMO_DIAS = 366;

    public record UnidadeVista(
            long id,
            String nome,
            String endereco,
            String telefone,
            int antecedenciaCancelamentoHoras,
            boolean ativa,
            List<Intervalo> funcionamento) {}

    public record ServicoDoBarbeiroVisto(
            long servicoId, String nome, int duracaoMinutos, BigDecimal preco) {}

    public record BarbeiroVisto(
            long id,
            long usuarioId,
            String nome,
            long unidadeId,
            boolean ativo,
            List<ServicoDoBarbeiroVisto> servicos) {}

    public record BarbeiroDetalhado(
            BarbeiroVisto barbeiro, List<Intervalo> jornada, List<Bloqueio> bloqueiosFuturos) {}

    private final UnidadeRepository unidades;
    private final ServicoRepository servicos;
    private final BarbeiroRepository barbeiros;
    private final BloqueioRepository bloqueios;
    private final HorariosJdbc horarios;
    private final ContasDaEquipe contas;
    private final Clock relogio;

    ConsultasDoCadastro(
            UnidadeRepository unidades,
            ServicoRepository servicos,
            BarbeiroRepository barbeiros,
            BloqueioRepository bloqueios,
            HorariosJdbc horarios,
            ContasDaEquipe contas,
            Clock relogio) {
        this.unidades = unidades;
        this.servicos = servicos;
        this.barbeiros = barbeiros;
        this.bloqueios = bloqueios;
        this.horarios = horarios;
        this.contas = contas;
        this.relogio = relogio;
    }

    /**
     * @param comInativos só vale para o ADMIN; quem chama decide pelo perfil
     */
    public List<UnidadeVista> unidades(boolean comInativos) {
        List<Unidade> lista =
                comInativos
                        ? unidades.findAllByOrderByNomeAsc()
                        : unidades.findAllByAtivaTrueOrderByNomeAsc();
        Map<Long, List<Intervalo>> funcionamentos =
                horarios.funcionamentos(lista.stream().map(Unidade::getId).toList());
        return lista.stream()
                .map(u -> vista(u, funcionamentos.getOrDefault(u.getId(), List.of())))
                .toList();
    }

    /** Unidade inativa só aparece para o ADMIN; para os outros é 404. */
    public UnidadeVista unidade(long id, boolean comInativos) {
        Unidade unidade =
                unidades.findById(id)
                        .filter(u -> comInativos || u.isAtiva())
                        .orElseThrow(GestaoDeUnidades::naoEncontrada);
        return vista(unidade, horarios.funcionamento(id));
    }

    public List<Excecao> excecoes(long id, LocalDate de, LocalDate ate, boolean comInativos) {
        unidade(id, comInativos);
        LocalDate inicio = de == null ? hoje() : de;
        LocalDate fim = ate == null ? inicio.plusDays(90) : ate;
        if (fim.isBefore(inicio) || fim.isAfter(inicio.plusDays(PERIODO_MAXIMO_DIAS))) {
            throw new EntradaInvalidaException(
                    "ate", "Informe um período de até " + PERIODO_MAXIMO_DIAS + " dias.");
        }
        return horarios.excecoes(id, inicio, fim);
    }

    public List<Servico> servicos(boolean comInativos) {
        return comInativos
                ? servicos.findAllByOrderByNomeAsc()
                : servicos.findAllByAtivoTrueOrderByNomeAsc();
    }

    /**
     * Barbeiros com os serviços e preços. Para quem não é ADMIN: só barbeiros ativos de unidade
     * ativa, só serviços ativos.
     */
    public List<BarbeiroVisto> barbeiros(Long unidadeId, boolean comInativos) {
        List<Barbeiro> lista =
                unidadeId == null
                        ? barbeiros.findAllByOrderByIdAsc()
                        : barbeiros.findAllByUnidadeIdOrderByIdAsc(unidadeId);
        if (!comInativos) {
            Set<Long> ativas =
                    unidades.findAllByAtivaTrueOrderByNomeAsc().stream()
                            .map(Unidade::getId)
                            .collect(Collectors.toSet());
            lista =
                    lista.stream()
                            .filter(b -> b.isAtivo() && ativas.contains(b.getUnidadeId()))
                            .toList();
        }
        return vistas(lista, comInativos);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public BarbeiroDetalhado barbeiro(long id) {
        Barbeiro barbeiro = barbeiros.findById(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
        return new BarbeiroDetalhado(
                vistas(List.of(barbeiro), true).getFirst(),
                horarios.jornada(id),
                bloqueios.findAllByBarbeiroIdAndFimGreaterThanOrderByInicioAsc(
                        id, Instant.now(relogio)));
    }

    /** Bloqueios que tocam o período (datas de São Paulo, inclusive). */
    @PreAuthorize("hasRole('ADMIN')")
    public List<Bloqueio> bloqueios(long id, LocalDate de, LocalDate ate) {
        barbeiros.findById(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
        LocalDate inicio = de == null ? hoje() : de;
        LocalDate fim = ate == null ? inicio.plusDays(30) : ate;
        if (fim.isBefore(inicio) || fim.isAfter(inicio.plusDays(PERIODO_MAXIMO_DIAS))) {
            throw new EntradaInvalidaException(
                    "ate", "Informe um período de até " + PERIODO_MAXIMO_DIAS + " dias.");
        }
        return bloqueios.findAllByBarbeiroIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
                id,
                fim.plusDays(1).atStartOfDay(Fuso.SAO_PAULO).toInstant(),
                inicio.atStartOfDay(Fuso.SAO_PAULO).toInstant());
    }

    private List<BarbeiroVisto> vistas(List<Barbeiro> lista, boolean comInativos) {
        List<Long> ids = lista.stream().map(Barbeiro::getId).toList();
        Map<Long, List<ServicoDoBarbeiro>> porBarbeiro =
                horarios.servicosDosBarbeiros(ids).stream()
                        .filter(s -> comInativos || s.servicoAtivo())
                        .collect(Collectors.groupingBy(ServicoDoBarbeiro::barbeiroId));
        Map<Long, String> nomes = contas.nomes(lista.stream().map(Barbeiro::getUsuarioId).toList());
        return lista.stream()
                .map(b ->
                        new BarbeiroVisto(
                                b.getId(),
                                b.getUsuarioId(),
                                nomes.getOrDefault(b.getUsuarioId(), ""),
                                b.getUnidadeId(),
                                b.isAtivo(),
                                porBarbeiro.getOrDefault(b.getId(), List.of()).stream()
                                        .map(s ->
                                                new ServicoDoBarbeiroVisto(
                                                        s.servicoId(),
                                                        s.nome(),
                                                        s.duracaoMinutos(),
                                                        s.preco()))
                                        .toList()))
                .toList();
    }

    private static UnidadeVista vista(Unidade u, List<Intervalo> funcionamento) {
        return new UnidadeVista(
                u.getId(),
                u.getNome(),
                u.getEndereco(),
                u.getTelefone(),
                u.getAntecedenciaCancelamentoHoras(),
                u.isAtiva(),
                funcionamento);
    }

    private LocalDate hoje() {
        return LocalDate.ofInstant(relogio.instant(), Fuso.SAO_PAULO);
    }
}
