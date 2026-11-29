package com.bladeflow.cadastro.aplicacao;

import com.bladeflow.cadastro.dominio.Barbeiro;
import com.bladeflow.cadastro.dominio.Bloqueio;
import com.bladeflow.cadastro.dominio.Grade;
import com.bladeflow.cadastro.dominio.Intervalo;
import com.bladeflow.cadastro.dominio.Servico;
import com.bladeflow.cadastro.dominio.Unidade;
import com.bladeflow.cadastro.infra.BarbeiroRepository;
import com.bladeflow.cadastro.infra.BloqueioRepository;
import com.bladeflow.cadastro.infra.HorariosJdbc;
import com.bladeflow.cadastro.infra.HorariosJdbc.Preco;
import com.bladeflow.cadastro.infra.ServicoRepository;
import com.bladeflow.cadastro.infra.UnidadeRepository;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.ContasDaEquipe;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Barbeiros: conta, serviços e preços, jornada, alocação (P14), inativação e bloqueios (SPEC 3.1).
 *
 * <p>Realocação, jornada, bloqueio e inativação mudam o cadastro direto enquanto não existe
 * agendamento. O PR da agenda acrescenta a prévia dos afetados e a redistribuição (P12, P14,
 * ADR-0018). Travas: unidade antes do barbeiro.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class GestaoDeBarbeiros {

    private final BarbeiroRepository barbeiros;
    private final UnidadeRepository unidades;
    private final ServicoRepository servicos;
    private final BloqueioRepository bloqueios;
    private final HorariosJdbc horarios;
    private final ContasDaEquipe contas;
    private final Auditoria auditoria;
    private final Clock relogio;

    GestaoDeBarbeiros(
            BarbeiroRepository barbeiros,
            UnidadeRepository unidades,
            ServicoRepository servicos,
            BloqueioRepository bloqueios,
            HorariosJdbc horarios,
            ContasDaEquipe contas,
            Auditoria auditoria,
            Clock relogio) {
        this.barbeiros = barbeiros;
        this.unidades = unidades;
        this.servicos = servicos;
        this.bloqueios = bloqueios;
        this.horarios = horarios;
        this.contas = contas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public record BarbeiroCriado(long id, long usuarioId, boolean contaExistente) {}

    public record PrecoInformado(long servicoId, String preco) {}

    /**
     * A conta do telefone é reaproveitada e ganha o perfil BARBEIRO; sem conta, nasce uma sem
     * senha, com primeiro acesso pela recuperação (P27, P33).
     */
    @Transactional
    public BarbeiroCriado criar(String nome, String telefone, long unidadeId, long quem) {
        unidadeAtiva(unidadeId);
        ContasDaEquipe.Conta conta =
                contas.garantirPerfil(
                        GestaoDeUnidades.texto("nome", nome, 120), telefone, Perfil.BARBEIRO);
        if (barbeiros.existsByUsuarioId(conta.usuarioId())) {
            throw new ConflitoException(
                    "JA_E_BARBEIRO",
                    "Este telefone já é de um barbeiro. Se estiver inativo, reative-o.");
        }
        Barbeiro barbeiro = barbeiros.save(Barbeiro.novo(conta.usuarioId(), unidadeId));
        auditoria.registrar(
                "barbeiro",
                barbeiro.getId(),
                "BARBEIRO_CRIADO",
                null,
                Map.of(
                        "usuarioId", conta.usuarioId(),
                        "unidadeId", unidadeId,
                        "contaExistente", conta.contaExistente()),
                null,
                quem);
        return new BarbeiroCriado(barbeiro.getId(), conta.usuarioId(), conta.contaExistente());
    }

    /** Substitui a lista de serviços que o barbeiro faz, com o preço dele em cada um. */
    @Transactional
    public void definirServicos(long id, List<PrecoInformado> informados, long quem) {
        barbeiroAtivo(id);
        Set<Long> vistos = new HashSet<>();
        List<Preco> precos =
                informados.stream()
                        .map(informado -> {
                            if (!vistos.add(informado.servicoId())) {
                                throw new EntradaInvalidaException(
                                        "servicoId", "Serviço repetido na lista.");
                            }
                            Servico servico =
                                    servicos.findById(informado.servicoId())
                                            .orElseThrow(GestaoDeServicos::naoEncontrado);
                            if (!servico.isAtivo()) {
                                throw new RegraNegocioException(
                                        "SERVICO_INATIVO",
                                        "O serviço " + servico.getNome() + " está inativo.");
                            }
                            return new Preco(
                                    servico.getId(),
                                    GestaoDeServicos.dinheiro("preco", informado.preco()));
                        })
                        .toList();
        List<Map<String, Object>> antes =
                horarios.servicosDosBarbeiros(List.of(id)).stream()
                        .map(s -> retratoPreco(s.servicoId(), s.preco().toPlainString()))
                        .toList();
        horarios.substituirServicos(id, precos);
        auditoria.registrar(
                "barbeiro",
                id,
                "SERVICOS_DEFINIDOS",
                Map.of("servicos", antes),
                Map.of(
                        "servicos",
                        precos.stream()
                                .map(p -> retratoPreco(p.servicoId(), p.preco().toPlainString()))
                                .toList()),
                null,
                quem);
    }

    /** Substitui a jornada da semana; vários intervalos por dia (ex.: almoço), sem sobreposição. */
    @Transactional
    public List<Intervalo> definirJornada(long id, List<Intervalo> semana, long quem) {
        barbeiroAtivo(id);
        List<Intervalo> validada = Intervalo.validarSemana(semana);
        List<Intervalo> antes = horarios.jornada(id);
        horarios.substituirJornada(id, validada);
        auditoria.registrar(
                "barbeiro",
                id,
                "JORNADA_DEFINIDA",
                Map.of("jornada", antes),
                Map.of("jornada", validada),
                null,
                quem);
        return validada;
    }

    /** Muda a unidade na hora; para a unidade atual não tem efeito. A auditoria é o histórico. */
    @Transactional
    public Barbeiro realocar(long id, long unidadeId, long quem) {
        unidadeAtiva(unidadeId);
        Barbeiro barbeiro = barbeiroAtivo(id);
        long origem = barbeiro.getUnidadeId();
        if (barbeiro.realocar(unidadeId)) {
            auditoria.registrar(
                    "barbeiro",
                    id,
                    "BARBEIRO_REALOCADO",
                    Map.of("unidadeId", origem),
                    Map.of("unidadeId", unidadeId),
                    null,
                    quem);
        }
        return barbeiro;
    }

    @Transactional
    public Barbeiro inativar(long id, long quem) {
        return mudarAtivacao(id, false, quem);
    }

    /** A unidade atual precisa estar ativa para o barbeiro voltar a atender. */
    @Transactional
    public Barbeiro reativar(long id, long quem) {
        Barbeiro barbeiro = barbeiros.findById(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
        unidadeAtiva(barbeiro.getUnidadeId());
        return mudarAtivacao(id, true, quem);
    }

    @Transactional
    public Bloqueio criarBloqueio(long id, Instant inicio, Instant fim, String motivo, long quem) {
        barbeiroAtivo(id);
        if (inicio == null || fim == null) {
            throw new EntradaInvalidaException("inicio", "Informe o início e o fim.");
        }
        Grade.exigir("inicio", inicio);
        Grade.exigir("fim", fim);
        if (!fim.isAfter(inicio)) {
            throw new EntradaInvalidaException("fim", "O fim precisa ser depois do início.");
        }
        Instant agora = Instant.now(relogio);
        if (!fim.isAfter(agora)) {
            throw bloqueioEncerrado();
        }
        Bloqueio bloqueio =
                bloqueios.save(
                        Bloqueio.novo(
                                id,
                                inicio,
                                fim,
                                GestaoDeUnidades.texto("motivo", motivo, 120),
                                quem,
                                agora));
        auditoria.registrar("barbeiro", id, "BLOQUEIO_CRIADO", null, retrato(bloqueio), null, quem);
        return bloqueio;
    }

    /** Só bloqueio que ainda não terminou; o histórico fica. */
    @Transactional
    public void apagarBloqueio(long bloqueioId, long quem) {
        Bloqueio bloqueio =
                bloqueios
                        .findById(bloqueioId)
                        .orElseThrow(() -> new NaoEncontradoException("Bloqueio não encontrado."));
        barbeiros.travar(bloqueio.getBarbeiroId());
        if (bloqueio.encerrado(Instant.now(relogio))) {
            throw bloqueioEncerrado();
        }
        bloqueios.delete(bloqueio);
        auditoria.registrar(
                "barbeiro",
                bloqueio.getBarbeiroId(),
                "BLOQUEIO_APAGADO",
                retrato(bloqueio),
                null,
                null,
                quem);
    }

    private Barbeiro mudarAtivacao(long id, boolean ativo, long quem) {
        barbeiros.travar(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
        if (barbeiros.mudarAtivacao(id, ativo) == 1) {
            auditoria.registrar(
                    "barbeiro",
                    id,
                    ativo ? "BARBEIRO_REATIVADO" : "BARBEIRO_INATIVADO",
                    Map.of("ativo", !ativo),
                    Map.of("ativo", ativo),
                    null,
                    quem);
        }
        return barbeiros.findById(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
    }

    /** Trava a unidade e exige que esteja ativa. */
    private Unidade unidadeAtiva(long unidadeId) {
        unidades.travar(unidadeId).orElseThrow(GestaoDeUnidades::naoEncontrada);
        Unidade unidade = unidades.findById(unidadeId).orElseThrow(GestaoDeUnidades::naoEncontrada);
        if (!unidade.isAtiva()) {
            throw new RegraNegocioException(
                    "UNIDADE_INATIVA", "A unidade está inativa. Reative-a antes.");
        }
        return unidade;
    }

    /** Trava o barbeiro e exige que esteja ativo. */
    private Barbeiro barbeiroAtivo(long id) {
        barbeiros.travar(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
        Barbeiro barbeiro = barbeiros.findById(id).orElseThrow(GestaoDeBarbeiros::naoEncontrado);
        if (!barbeiro.isAtivo()) {
            throw new RegraNegocioException(
                    "BARBEIRO_INATIVO", "O barbeiro está inativo. Reative-o antes de alterar.");
        }
        return barbeiro;
    }

    private static Map<String, Object> retratoPreco(long servicoId, String preco) {
        return Map.of("servicoId", servicoId, "preco", preco);
    }

    /** Sem o motivo: texto livre, que pode conter dado pessoal (ex.: saúde). */
    private static Map<String, Object> retrato(Bloqueio bloqueio) {
        return Map.of(
                "bloqueioId", bloqueio.getId(),
                "inicio", bloqueio.getInicio().toString(),
                "fim", bloqueio.getFim().toString());
    }

    private static RegraNegocioException bloqueioEncerrado() {
        return new RegraNegocioException(
                "BLOQUEIO_ENCERRADO", "Este bloqueio já terminou e não pode ser alterado.");
    }

    static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Barbeiro não encontrado.");
    }
}
