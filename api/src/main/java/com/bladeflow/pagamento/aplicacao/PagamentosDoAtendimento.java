package com.bladeflow.pagamento.aplicacao;

import com.bladeflow.agenda.CobrancaDoAgendamento;
import com.bladeflow.agenda.CobrancaDoAgendamento.Cobranca;
import com.bladeflow.agenda.CobrancaDoAgendamento.Situacao;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.compartilhado.Idempotencia;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.identidade.ContasDaEquipe;
import com.bladeflow.pagamento.dominio.Forma;
import com.bladeflow.pagamento.infra.PagamentosJdbc;
import com.bladeflow.pagamento.infra.PagamentosJdbc.Pagamento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Pagamento do atendimento (SPEC 4.5, P15, P28, P39; ADR-0026): registro com valor igual ao devido,
 * desconto no agendamento, correção com motivo e anulação sem apagar. Toda operação de agendamento
 * trava a linha dele primeiro (a mesma trava da mudança de status) e só depois o pagamento.
 */
@Service
public class PagamentosDoAtendimento {

    private static final Logger log = LoggerFactory.getLogger(PagamentosDoAtendimento.class);

    static final String OPERACAO = "PAGAMENTO_ATENDIMENTO";
    static final String REGISTRADO = "PAGAMENTO_REGISTRADO";
    static final String CORRIGIDO = "PAGAMENTO_CORRIGIDO";
    static final String ANULADO = "PAGAMENTO_ANULADO";
    static final String DESCONTO = "DESCONTO_ALTERADO";

    /** Maior valor de NUMERIC(10,2). */
    private static final BigDecimal MAXIMO = new BigDecimal("99999999.99");

    private static final int MOTIVO_MINIMO = 3;
    private static final int MOTIVO_MAXIMO = 200;
    private static final int MOTIVO_DESCONTO_MAXIMO = 120;

    /** Campos opcionais: nulo = não muda. {@code motivo} é obrigatório (P28). */
    public record Correcao(
            Forma forma,
            BigDecimal gorjeta,
            BigDecimal desconto,
            String motivoDesconto,
            String motivo) {}

    public record CorrecaoVista(
            Instant ocorridoEm,
            Long usuarioId,
            String usuarioNome,
            String motivo,
            JsonNode antes,
            JsonNode depois) {}

    public record PagamentoVisto(
            Pagamento pagamento,
            String registradoPorNome,
            String anuladoPorNome,
            List<CorrecaoVista> correcoes) {}

    private record CorpoCanonico(long agendamentoId, Forma forma, BigDecimal gorjeta) {}

    private final PagamentosJdbc pagamentos;
    private final CobrancaDoAgendamento cobranca;
    private final Idempotencia idempotencia;
    private final Auditoria auditoria;
    private final ContasDaEquipe contas;
    private final Clock relogio;

    PagamentosDoAtendimento(
            PagamentosJdbc pagamentos,
            CobrancaDoAgendamento cobranca,
            Idempotencia idempotencia,
            Auditoria auditoria,
            ContasDaEquipe contas,
            Clock relogio) {
        this.pagamentos = pagamentos;
        this.cobranca = cobranca;
        this.idempotencia = idempotencia;
        this.auditoria = auditoria;
        this.contas = contas;
        this.relogio = relogio;
    }

    /**
     * Registra o pagamento pelo valor devido. Só depois do início e fora de CANCELADO e
     * NAO_COMPARECEU (P39). A mesma {@code Idempotency-Key} devolve o já registrado.
     *
     * @return o id do pagamento
     */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public long registrar(
            long agendamentoId,
            Forma forma,
            BigDecimal gorjetaInformada,
            UUID chave,
            UsuarioAutenticado usuario) {
        if (forma == null) {
            throw new EntradaInvalidaException("forma", "Escolha Dinheiro, Pix ou Cartão.");
        }
        BigDecimal informada = gorjetaInformada == null ? Dinheiro.de("0") : gorjetaInformada;
        exigirValor(informada, "gorjeta");
        // "5" e "5.00" são o mesmo pedido para a Idempotency-Key (revisão do PR #16).
        BigDecimal gorjeta = Dinheiro.normalizar(informada);
        String hash = null;
        if (chave != null) {
            hash = idempotencia.hash(new CorpoCanonico(agendamentoId, forma, gorjeta));
            Optional<Long> existente =
                    idempotencia.travarEProcurar(usuario.usuarioId(), chave, OPERACAO, hash);
            if (existente.isPresent()) {
                return existente.get();
            }
        }
        Cobranca atendimento = cobranca.travar(agendamentoId);
        exigirQueAceitaPagamento(atendimento);
        BigDecimal valor = atendimento.valorDevido();
        if (valor.signum() == 0) {
            throw new RegraNegocioException(
                    "SEM_VALOR_DEVIDO", "Este atendimento não tem valor a cobrar.");
        }
        if (pagamentos.validoDoAgendamento(agendamentoId).isPresent()) {
            throw jaRegistrado();
        }
        long id =
                pagamentos.inserirDoAgendamento(
                        agendamentoId,
                        atendimento.unidadeId(),
                        valor,
                        gorjeta,
                        forma,
                        usuario.usuarioId(),
                        Instant.now(relogio));
        auditoria.registrar(
                "pagamento",
                id,
                REGISTRADO,
                null,
                snapshot(agendamentoId, valor, gorjeta, forma, atendimento.desconto()),
                null,
                usuario.usuarioId());
        if (chave != null) {
            idempotencia.registrar(usuario.usuarioId(), chave, OPERACAO, hash, id);
        }
        log.info("pagamento registrado id={} agendamento={} forma={}", id, agendamentoId, forma);
        return id;
    }

    /** Desconto antes do pagamento; com pagamento válido, muda-se pela correção. */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public void alterarDesconto(
            long agendamentoId,
            BigDecimal desconto,
            String motivoDesconto,
            UsuarioAutenticado usuario) {
        if (desconto == null) {
            throw new EntradaInvalidaException("desconto", "Informe o desconto (0 para nenhum).");
        }
        exigirValor(desconto, "desconto");
        String motivo = desconto.signum() == 0 ? null : motivoDoDesconto(motivoDesconto);
        Cobranca atendimento = cobranca.travar(agendamentoId);
        if (atendimento.situacao() == Situacao.CANCELADO
                || atendimento.situacao() == Situacao.NAO_COMPARECEU) {
            throw statusSemPagamento();
        }
        exigirDescontoAte(desconto, atendimento);
        if (desconto.signum() > 0
                && desconto.compareTo(atendimento.avulsos()) == 0
                && !usuario.tem(Perfil.ADMIN)) {
            // Desconto total tira o atendimento das pendências: só o ADMIN (P39, revisão #16).
            throw new AccessDeniedException("só o ADMIN dá desconto total");
        }
        if (pagamentos.validoDoAgendamento(agendamentoId).isPresent()) {
            throw new ConflitoException(
                    "PAGAMENTO_JA_REGISTRADO",
                    "Este atendimento já foi pago. Para mudar o desconto, corrija o pagamento.");
        }
        if (desconto.compareTo(atendimento.desconto()) == 0
                && Objects.equals(motivo, atendimento.motivoDesconto())) {
            return;
        }
        cobranca.alterarDesconto(agendamentoId, desconto, motivo);
        auditoria.registrar(
                "agendamento",
                agendamentoId,
                DESCONTO,
                comMotivoDoDesconto(
                        new LinkedHashMap<>(
                                Map.of("desconto", atendimento.desconto().toPlainString())),
                        atendimento.motivoDesconto(),
                        !Objects.equals(motivo, atendimento.motivoDesconto())),
                comMotivoDoDesconto(
                        new LinkedHashMap<>(Map.of("desconto", desconto.toPlainString())),
                        motivo,
                        !Objects.equals(motivo, atendimento.motivoDesconto())),
                motivo,
                usuario.usuarioId());
    }

    /**
     * Corrige forma, gorjeta ou desconto (este só no atendimento) com motivo obrigatório (P28). O
     * valor acompanha o novo valor devido. Pagamento de ciclo: só o ADMIN, sem desconto (P39). Nada
     * a mudar = sem auditoria.
     */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public long corrigir(long pagamentoId, Correcao correcao, UsuarioAutenticado usuario) {
        String motivo = motivoObrigatorio(correcao.motivo(), "motivo");
        if (correcao.gorjeta() != null) {
            exigirValor(correcao.gorjeta(), "gorjeta");
        }
        if (correcao.desconto() != null) {
            exigirValor(correcao.desconto(), "desconto");
        }
        Pagamento lido =
                pagamentos.porId(pagamentoId).orElseThrow(PagamentosDoAtendimento::naoEncontrado);
        Cobranca atendimento = null;
        if (lido.cicloId() != null) {
            if (!usuario.tem(Perfil.ADMIN)) {
                throw new AccessDeniedException("só o ADMIN corrige pagamento de ciclo");
            }
            if (correcao.desconto() != null || correcao.motivoDesconto() != null) {
                throw new EntradaInvalidaException(
                        "desconto", "Pagamento de assinatura não tem desconto.");
            }
        } else {
            atendimento = cobranca.travar(lido.agendamentoId());
        }
        Pagamento atual = pagamentos.travar(pagamentoId);
        if (atual.anulado()) {
            throw new ConflitoException(
                    "PAGAMENTO_ANULADO", "Este pagamento foi anulado e não pode ser corrigido.");
        }
        Forma forma = Objects.requireNonNullElse(correcao.forma(), atual.forma());
        BigDecimal gorjeta = Objects.requireNonNullElse(correcao.gorjeta(), atual.gorjeta());
        BigDecimal valor = atual.valor();
        BigDecimal descontoAntes = atendimento == null ? null : atendimento.desconto();
        BigDecimal desconto = descontoAntes;
        String motivoDesconto = atendimento == null ? null : atendimento.motivoDesconto();
        if (atendimento != null && correcao.desconto() != null) {
            desconto = correcao.desconto();
            exigirDescontoAte(desconto, atendimento);
            valor = Dinheiro.normalizar(atendimento.avulsos().subtract(desconto));
            if (valor.signum() == 0) {
                throw new RegraNegocioException(
                        "SEM_VALOR_DEVIDO",
                        "Com esse desconto não sobra valor a cobrar. Anule o pagamento.");
            }
            if (correcao.motivoDesconto() != null) {
                motivoDesconto = motivoDoDesconto(correcao.motivoDesconto());
            }
        } else if (atendimento != null && correcao.motivoDesconto() != null) {
            motivoDesconto = motivoDoDesconto(correcao.motivoDesconto());
        }
        if (desconto != null && desconto.signum() == 0) {
            // Sem desconto, não há motivo de desconto (revisão do PR #16).
            motivoDesconto = null;
        }
        boolean mudouMotivoDoDesconto =
                atendimento != null
                        && !Objects.equals(motivoDesconto, atendimento.motivoDesconto());
        boolean mudouDesconto =
                atendimento != null
                        && (desconto.compareTo(descontoAntes) != 0
                                || !Objects.equals(motivoDesconto, atendimento.motivoDesconto()));
        boolean mudouPagamento =
                forma != atual.forma()
                        || gorjeta.compareTo(atual.gorjeta()) != 0
                        || valor.compareTo(atual.valor()) != 0;
        if (!mudouDesconto && !mudouPagamento) {
            return pagamentoId;
        }
        if (mudouDesconto) {
            cobranca.alterarDesconto(atendimento.agendamentoId(), desconto, motivoDesconto);
        }
        if (mudouPagamento) {
            pagamentos.corrigir(pagamentoId, valor, gorjeta, forma);
        }
        auditoria.registrar(
                "pagamento",
                pagamentoId,
                CORRIGIDO,
                comMotivoDoDesconto(
                        snapshot(
                                atual.agendamentoId(),
                                atual.valor(),
                                atual.gorjeta(),
                                atual.forma(),
                                descontoAntes),
                        atendimento == null ? null : atendimento.motivoDesconto(),
                        mudouMotivoDoDesconto),
                comMotivoDoDesconto(
                        snapshot(atual.agendamentoId(), valor, gorjeta, forma, desconto),
                        motivoDesconto,
                        mudouMotivoDoDesconto),
                motivo,
                usuario.usuarioId());
        log.info("pagamento corrigido id={}", pagamentoId);
        return pagamentoId;
    }

    /**
     * Anula com motivo, sem apagar (SPEC 4.5). Repetir devolve o estado atual, sem efeito
     * (ADR-0012). Pagamento de ciclo não é anulado por aqui (P39).
     */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public long anular(long pagamentoId, String motivoInformado, UsuarioAutenticado usuario) {
        String motivo = motivoObrigatorio(motivoInformado, "motivo");
        Pagamento lido =
                pagamentos.porId(pagamentoId).orElseThrow(PagamentosDoAtendimento::naoEncontrado);
        if (lido.cicloId() != null) {
            throw new RegraNegocioException(
                    "ANULACAO_DE_CICLO_INDISPONIVEL",
                    "O pagamento de assinatura não pode ser anulado; corrija a forma, se preciso.");
        }
        cobranca.travar(lido.agendamentoId());
        int mudou =
                pagamentos.anular(pagamentoId, usuario.usuarioId(), Instant.now(relogio), motivo);
        if (mudou == 0) {
            return pagamentoId;
        }
        auditoria.registrar(
                "pagamento",
                pagamentoId,
                ANULADO,
                Map.of("anulado", false),
                Map.of("anulado", true),
                motivo,
                usuario.usuarioId());
        log.info("pagamento anulado id={} agendamento={}", pagamentoId, lido.agendamentoId());
        return pagamentoId;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public PagamentoVisto pagamento(long pagamentoId) {
        Pagamento pagamento =
                pagamentos.porId(pagamentoId).orElseThrow(PagamentosDoAtendimento::naoEncontrado);
        return vistos(List.of(pagamento)).getFirst();
    }

    /** Todos os pagamentos do agendamento (inclusive anulados), com as correções. */
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public List<PagamentoVisto> doAgendamento(long agendamentoId) {
        cobranca.consultar(agendamentoId)
                .orElseThrow(() -> new NaoEncontradoException("Agendamento não encontrado."));
        return vistos(pagamentos.doAgendamento(agendamentoId));
    }

    private List<PagamentoVisto> vistos(List<Pagamento> lista) {
        Map<Long, List<Auditoria.Registro>> correcoes = new LinkedHashMap<>();
        Set<Long> usuarios = new HashSet<>();
        for (Pagamento p : lista) {
            List<Auditoria.Registro> registros =
                    auditoria.historico("pagamento", p.id(), CORRIGIDO);
            correcoes.put(p.id(), registros);
            usuarios.add(p.registradoPor());
            if (p.anuladoPor() != null) {
                usuarios.add(p.anuladoPor());
            }
            registros.stream()
                    .map(Auditoria.Registro::usuarioId)
                    .filter(Objects::nonNull)
                    .forEach(usuarios::add);
        }
        Map<Long, String> nomes = contas.nomes(usuarios);
        return lista.stream()
                .map(p ->
                        new PagamentoVisto(
                                p,
                                nomes.get(p.registradoPor()),
                                p.anuladoPor() == null ? null : nomes.get(p.anuladoPor()),
                                correcoes.get(p.id()).stream()
                                        .map(r ->
                                                new CorrecaoVista(
                                                        r.ocorridoEm(),
                                                        r.usuarioId(),
                                                        r.usuarioId() == null
                                                                ? null
                                                                : nomes.get(r.usuarioId()),
                                                        r.motivo(),
                                                        r.antes(),
                                                        r.depois()))
                                        .toList()))
                .toList();
    }

    private void exigirQueAceitaPagamento(Cobranca atendimento) {
        switch (atendimento.situacao()) {
            case CANCELADO, NAO_COMPARECEU -> throw statusSemPagamento();
            case AGENDADO, NAO_ATUALIZADO -> {
                if (Instant.now(relogio).isBefore(atendimento.inicio())) {
                    throw new RegraNegocioException(
                            "ANTES_DO_INICIO",
                            "O pagamento é registrado a partir do início do atendimento.");
                }
            }
            case CONCLUIDO -> {}
        }
    }

    private static void exigirDescontoAte(BigDecimal desconto, Cobranca atendimento) {
        if (desconto.compareTo(atendimento.avulsos()) > 0) {
            throw new EntradaInvalidaException(
                    "desconto", "O desconto não pode passar do valor dos serviços avulsos.");
        }
    }

    /** Não negativo e com no máximo 2 casas (dinheiro em centavos). */
    private static void exigirValor(BigDecimal valor, String campo) {
        // O teto vem antes de tudo: compareTo olha o expoente primeiro, então "1e999999999" é
        // recusado sem expandir o número (revisão do PR #16).
        if (valor.compareTo(MAXIMO) > 0) {
            throw new EntradaInvalidaException(campo, "O valor máximo é 99999999.99.");
        }
        if (valor.signum() < 0 || valor.stripTrailingZeros().scale() > Dinheiro.ESCALA) {
            throw new EntradaInvalidaException(
                    campo, "Use um valor em reais, sem centavos de centavo.");
        }
    }

    private static String motivoObrigatorio(String motivo, String campo) {
        String limpo = motivo == null ? "" : motivo.strip();
        if (limpo.length() < MOTIVO_MINIMO || limpo.length() > MOTIVO_MAXIMO) {
            throw new EntradaInvalidaException(
                    campo, "Informe o motivo (de 3 a 200 caracteres, sem dados pessoais).");
        }
        return limpo;
    }

    private static String motivoDoDesconto(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            return null;
        }
        String limpo = motivo.strip();
        if (limpo.length() > MOTIVO_DESCONTO_MAXIMO) {
            throw new EntradaInvalidaException(
                    "motivoDesconto", "O motivo do desconto tem até 120 caracteres.");
        }
        return limpo;
    }

    /**
     * Quando o motivo do desconto muda, o texto antes e depois entra no snapshot, para não se
     * perder (decisão do usuário na revisão do PR #16). É texto livre: o painel orienta a não
     * escrever dados pessoais, como no motivo da correção (P28). Sem mudança, o texto fica fora.
     */
    private static Map<String, Object> comMotivoDoDesconto(
            Map<String, Object> snapshot, String texto, boolean mudou) {
        if (mudou) {
            snapshot.put("motivoDesconto", texto);
        }
        return snapshot;
    }

    /** Snapshot sem dado pessoal: só valores e ids. */
    private static Map<String, Object> snapshot(
            Long agendamentoId,
            BigDecimal valor,
            BigDecimal gorjeta,
            Forma forma,
            BigDecimal desconto) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        if (agendamentoId != null) {
            mapa.put("agendamentoId", agendamentoId);
        }
        mapa.put("valor", Dinheiro.normalizar(valor).toPlainString());
        mapa.put("gorjeta", Dinheiro.normalizar(gorjeta).toPlainString());
        mapa.put("forma", forma.name());
        if (desconto != null) {
            mapa.put("desconto", Dinheiro.normalizar(desconto).toPlainString());
        }
        return mapa;
    }

    private static RegraNegocioException statusSemPagamento() {
        return new RegraNegocioException(
                "STATUS_SEM_PAGAMENTO", "Atendimento cancelado ou com falta não recebe pagamento.");
    }

    private static ConflitoException jaRegistrado() {
        return new ConflitoException(
                "PAGAMENTO_JA_REGISTRADO", "Este atendimento já tem um pagamento registrado.");
    }

    private static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Pagamento não encontrado.");
    }
}
