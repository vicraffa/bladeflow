package com.bladeflow.cadastro.aplicacao;

import com.bladeflow.cadastro.dominio.Grade;
import com.bladeflow.cadastro.dominio.Servico;
import com.bladeflow.cadastro.infra.ServicoRepository;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catálogo de serviços (SPEC 3.1). Mudar a duração não altera agendamentos existentes (SPEC 4.1).
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class GestaoDeServicos {

    static final int DURACAO_MAXIMA_MINUTOS = 480;

    private final ServicoRepository servicos;
    private final Auditoria auditoria;

    GestaoDeServicos(ServicoRepository servicos, Auditoria auditoria) {
        this.servicos = servicos;
        this.auditoria = auditoria;
    }

    public record DadosDoServico(String nome, int duracaoMinutos, String precoReferencia) {}

    @Transactional
    public Servico criar(DadosDoServico dados, long quem) {
        Servico servico =
                servicos.save(
                        Servico.novo(
                                GestaoDeUnidades.texto("nome", dados.nome(), 80),
                                duracao(dados.duracaoMinutos()),
                                dinheiro("precoReferencia", dados.precoReferencia())));
        auditoria.registrar(
                "servico", servico.getId(), "SERVICO_CRIADO", null, retrato(servico), null, quem);
        return servico;
    }

    @Transactional
    public Servico editar(long id, DadosDoServico dados, long quem) {
        Servico servico = servicos.findById(id).orElseThrow(GestaoDeServicos::naoEncontrado);
        Map<String, Object> antes = retrato(servico);
        servico.editar(
                GestaoDeUnidades.texto("nome", dados.nome(), 80),
                duracao(dados.duracaoMinutos()),
                dinheiro("precoReferencia", dados.precoReferencia()));
        auditoria.registrar("servico", id, "SERVICO_EDITADO", antes, retrato(servico), null, quem);
        return servico;
    }

    @Transactional
    public Servico inativar(long id, long quem) {
        return mudarAtivacao(id, false, quem);
    }

    @Transactional
    public Servico reativar(long id, long quem) {
        return mudarAtivacao(id, true, quem);
    }

    private Servico mudarAtivacao(long id, boolean ativo, long quem) {
        servicos.findById(id).orElseThrow(GestaoDeServicos::naoEncontrado);
        if (servicos.mudarAtivacao(id, ativo) == 1) {
            auditoria.registrar(
                    "servico",
                    id,
                    ativo ? "SERVICO_REATIVADO" : "SERVICO_INATIVADO",
                    Map.of("ativo", !ativo),
                    Map.of("ativo", ativo),
                    null,
                    quem);
        }
        return servicos.findById(id).orElseThrow(GestaoDeServicos::naoEncontrado);
    }

    private static int duracao(int minutos) {
        if (minutos <= 0 || minutos > DURACAO_MAXIMA_MINUTOS || minutos % Grade.MINUTOS != 0) {
            throw new EntradaInvalidaException(
                    "duracaoMinutos",
                    "Use uma duração de 15 em 15 minutos, até " + DURACAO_MAXIMA_MINUTOS + ".");
        }
        return minutos;
    }

    /** Valor em reais como string ({@code "59.90"}), não negativo, com até 2 casas. */
    static BigDecimal dinheiro(String campo, String valor) {
        BigDecimal convertido;
        try {
            convertido = new BigDecimal(valor == null ? "" : valor.strip());
        } catch (NumberFormatException erro) {
            throw new EntradaInvalidaException(campo, "Informe um valor como 59.90.");
        }
        if (convertido.signum() < 0 || convertido.scale() > Dinheiro.ESCALA) {
            throw new EntradaInvalidaException(
                    campo, "Informe um valor não negativo, com até 2 casas decimais.");
        }
        if (convertido.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new EntradaInvalidaException(campo, "Valor alto demais.");
        }
        return Dinheiro.normalizar(convertido);
    }

    private static Map<String, Object> retrato(Servico servico) {
        return Map.of(
                "nome", servico.getNome(),
                "duracaoMinutos", servico.getDuracaoMinutos(),
                "precoReferencia", servico.getPrecoReferencia().toPlainString(),
                "ativo", servico.isAtivo());
    }

    static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Serviço não encontrado.");
    }
}
