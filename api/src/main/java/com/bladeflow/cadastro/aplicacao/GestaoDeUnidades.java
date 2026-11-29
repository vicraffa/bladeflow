package com.bladeflow.cadastro.aplicacao;

import com.bladeflow.cadastro.dominio.Grade;
import com.bladeflow.cadastro.dominio.Intervalo;
import com.bladeflow.cadastro.dominio.Unidade;
import com.bladeflow.cadastro.infra.BarbeiroRepository;
import com.bladeflow.cadastro.infra.HorariosJdbc;
import com.bladeflow.cadastro.infra.HorariosJdbc.Excecao;
import com.bladeflow.cadastro.infra.UnidadeRepository;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Telefone;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Unidades, funcionamento semanal e exceções por data (SPEC 3.1). Escrita só do ADMIN; toda
 * alteração é auditada na mesma transação, com quem fez.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class GestaoDeUnidades {

    static final int ANTECEDENCIA_MAXIMA_HORAS = 720;

    private final UnidadeRepository unidades;
    private final BarbeiroRepository barbeiros;
    private final HorariosJdbc horarios;
    private final Auditoria auditoria;

    GestaoDeUnidades(
            UnidadeRepository unidades,
            BarbeiroRepository barbeiros,
            HorariosJdbc horarios,
            Auditoria auditoria) {
        this.unidades = unidades;
        this.barbeiros = barbeiros;
        this.horarios = horarios;
        this.auditoria = auditoria;
    }

    public record DadosDaUnidade(
            String nome, String endereco, String telefone, int antecedenciaCancelamentoHoras) {}

    @Transactional
    public Unidade criar(DadosDaUnidade dados, long quem) {
        Unidade unidade =
                unidades.save(
                        Unidade.nova(
                                nome(dados),
                                endereco(dados),
                                telefone(dados),
                                antecedencia(dados)));
        auditoria.registrar(
                "unidade", unidade.getId(), "UNIDADE_CRIADA", null, retrato(unidade), null, quem);
        return unidade;
    }

    @Transactional
    public Unidade editar(long id, DadosDaUnidade dados, long quem) {
        unidades.travar(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        Unidade unidade = unidades.findById(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        Map<String, Object> antes = retrato(unidade);
        unidade.editar(nome(dados), endereco(dados), telefone(dados), antecedencia(dados));
        auditoria.registrar("unidade", id, "UNIDADE_EDITADA", antes, retrato(unidade), null, quem);
        return unidade;
    }

    /** Recusada com barbeiro ativo alocado: realoque ou inative os barbeiros antes. */
    @Transactional
    public Unidade inativar(long id, long quem) {
        unidades.travar(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        if (barbeiros.existsByUnidadeIdAndAtivoTrue(id)) {
            throw new ConflitoException(
                    "UNIDADE_COM_BARBEIROS",
                    "Há barbeiros ativos nesta unidade. Realoque ou inative os barbeiros antes.");
        }
        return mudarAtivacao(id, false, quem);
    }

    @Transactional
    public Unidade reativar(long id, long quem) {
        unidades.travar(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        return mudarAtivacao(id, true, quem);
    }

    /** Substitui a semana inteira; vários intervalos por dia, sem sobreposição. */
    @Transactional
    public List<Intervalo> definirFuncionamento(long id, List<Intervalo> semana, long quem) {
        unidades.travar(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        List<Intervalo> validada = Intervalo.validarSemana(semana);
        List<Intervalo> antes = horarios.funcionamento(id);
        horarios.substituirFuncionamento(id, validada);
        auditoria.registrar(
                "unidade",
                id,
                "FUNCIONAMENTO_DEFINIDO",
                Map.of("funcionamento", antes),
                Map.of("funcionamento", validada),
                null,
                quem);
        return validada;
    }

    /** Cria ou troca a exceção do dia; sem horários = fechado. */
    @Transactional
    public Excecao gravarExcecao(
            long id, LocalDate data, LocalTime abre, LocalTime fecha, String motivo, long quem) {
        unidades.travar(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        if ((abre == null) != (fecha == null)) {
            throw new EntradaInvalidaException(
                    "fecha", "Informe abertura e fechamento, ou nenhum dos dois para fechado.");
        }
        if (abre != null) {
            Grade.exigir("abre", abre);
            Grade.exigir("fecha", fecha);
            if (!fecha.isAfter(abre)) {
                throw new EntradaInvalidaException(
                        "fecha", "O fechamento precisa ser depois da abertura.");
            }
        }
        if (motivo == null || motivo.isBlank() || motivo.strip().length() > 120) {
            throw new EntradaInvalidaException("motivo", "Informe o motivo (até 120 caracteres).");
        }
        Excecao excecao = new Excecao(data, abre, fecha, motivo.strip());
        Object antes = horarios.excecao(id, data).orElse(null);
        horarios.gravarExcecao(id, excecao);
        auditoria.registrar("unidade", id, "EXCECAO_GRAVADA", antes, excecao, null, quem);
        return excecao;
    }

    /** Repetir não tem efeito. */
    @Transactional
    public void apagarExcecao(long id, LocalDate data, long quem) {
        unidades.travar(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
        horarios.excecao(id, data)
                .ifPresent(antes -> {
                    horarios.apagarExcecao(id, data);
                    auditoria.registrar("unidade", id, "EXCECAO_APAGADA", antes, null, null, quem);
                });
    }

    private Unidade mudarAtivacao(long id, boolean ativa, long quem) {
        if (unidades.mudarAtivacao(id, ativa) == 1) {
            auditoria.registrar(
                    "unidade",
                    id,
                    ativa ? "UNIDADE_REATIVADA" : "UNIDADE_INATIVADA",
                    Map.of("ativa", !ativa),
                    Map.of("ativa", ativa),
                    null,
                    quem);
        }
        return unidades.findById(id).orElseThrow(GestaoDeUnidades::naoEncontrada);
    }

    private static Map<String, Object> retrato(Unidade unidade) {
        return Map.of(
                "nome", unidade.getNome(),
                "endereco", unidade.getEndereco(),
                "telefone", unidade.getTelefone(),
                "antecedenciaCancelamentoHoras", unidade.getAntecedenciaCancelamentoHoras(),
                "ativa", unidade.isAtiva());
    }

    private static String nome(DadosDaUnidade dados) {
        return texto("nome", dados.nome(), 80);
    }

    private static String endereco(DadosDaUnidade dados) {
        return texto("endereco", dados.endereco(), 200);
    }

    private static String telefone(DadosDaUnidade dados) {
        return Telefone.normalizar(dados.telefone());
    }

    private static int antecedencia(DadosDaUnidade dados) {
        int horas = dados.antecedenciaCancelamentoHoras();
        if (horas < 0 || horas > ANTECEDENCIA_MAXIMA_HORAS) {
            throw new EntradaInvalidaException(
                    "antecedenciaCancelamentoHoras",
                    "Informe de 0 a " + ANTECEDENCIA_MAXIMA_HORAS + " horas.");
        }
        return horas;
    }

    static String texto(String campo, String valor, int maximo) {
        if (valor == null || valor.isBlank() || valor.strip().length() > maximo) {
            throw new EntradaInvalidaException(
                    campo, "Preencha este campo (até " + maximo + " caracteres).");
        }
        return valor.strip();
    }

    static NaoEncontradoException naoEncontrada() {
        return new NaoEncontradoException("Unidade não encontrada.");
    }
}
