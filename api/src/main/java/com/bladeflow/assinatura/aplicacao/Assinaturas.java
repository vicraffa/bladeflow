package com.bladeflow.assinatura.aplicacao;

import com.bladeflow.assinatura.PagamentoDoCiclo;
import com.bladeflow.assinatura.PagamentoDoCiclo.Forma;
import com.bladeflow.assinatura.dominio.Ciclos;
import com.bladeflow.assinatura.infra.AssinaturasJdbc;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Assinatura;
import com.bladeflow.assinatura.infra.AssinaturasJdbc.Ciclo;
import com.bladeflow.assinatura.infra.PlanosJdbc;
import com.bladeflow.assinatura.infra.PlanosJdbc.Item;
import com.bladeflow.assinatura.infra.PlanosJdbc.Plano;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.Idempotencia;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contratação, renovação e cancelamento de assinatura, só pelo ADMIN (CLAUDE.md, SPEC 4.4, 4.6,
 * P07, P29, P37). Contratar e renovar gravam o ciclo, os saldos e o pagamento na mesma transação.
 * Nenhuma regra depende do job de expiração: a contratação encerra na hora a ativa vencida.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class Assinaturas {

    private static final Logger log = LoggerFactory.getLogger(Assinaturas.class);
    static final String CONTRATAR = "contratar-assinatura";
    static final String RENOVAR = "renovar-assinatura";

    public record Contratacao(Long clienteId, Long planoId, Long unidadeId, Forma forma) {}

    public record Renovacao(Integer numeroCiclo, Long unidadeId, Forma forma) {}

    private final AssinaturasJdbc assinaturas;
    private final PlanosJdbc planos;
    private final CatalogoDaAgenda catalogo;
    private final PagamentoDoCiclo pagamentos;
    private final Idempotencia idempotencia;
    private final Auditoria auditoria;
    private final EncerramentoDeAssinatura encerramento;
    private final Clock relogio;

    Assinaturas(
            AssinaturasJdbc assinaturas,
            PlanosJdbc planos,
            CatalogoDaAgenda catalogo,
            PagamentoDoCiclo pagamentos,
            Idempotencia idempotencia,
            Auditoria auditoria,
            EncerramentoDeAssinatura encerramento,
            Clock relogio) {
        this.encerramento = encerramento;
        this.assinaturas = assinaturas;
        this.planos = planos;
        this.catalogo = catalogo;
        this.pagamentos = pagamentos;
        this.idempotencia = idempotencia;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /**
     * @return o id da assinatura criada (ou da já criada com a mesma chave e o mesmo corpo)
     */
    @Transactional
    public long contratar(Contratacao pedido, UUID chave, long quem) {
        if (pedido.clienteId() == null) {
            throw new EntradaInvalidaException("clienteId", "Escolha o cliente.");
        }
        exigirPagamento(pedido.unidadeId(), pedido.forma());
        if (pedido.planoId() == null) {
            throw new EntradaInvalidaException("planoId", "Escolha o plano.");
        }
        String hash = null;
        if (chave != null) {
            hash = idempotencia.hash(pedido);
            Optional<Long> existente = idempotencia.travarEProcurar(quem, chave, CONTRATAR, hash);
            if (existente.isPresent()) {
                return existente.get();
            }
        }
        if (!catalogo.travarCliente(pedido.clienteId())) {
            throw new NaoEncontradoException("Cliente não encontrado.");
        }
        LocalDate hoje = hoje();
        assinaturas
                .ativaDoCliente(pedido.clienteId())
                .ifPresent(ativa -> {
                    if (!encerramento.seVencida(ativa, hoje, quem)) {
                        throw new ConflitoException(
                                "ASSINATURA_ATIVA_EXISTENTE",
                                "O cliente já tem uma assinatura ativa.");
                    }
                });
        Plano plano =
                planos.porId(pedido.planoId())
                        .filter(Plano::ativo)
                        .orElseThrow(() ->
                                new RegraNegocioException(
                                        "PLANO_INDISPONIVEL", "Este plano não está disponível."));
        long id = assinaturas.criar(pedido.clienteId(), plano.id(), hoje, quem, pedido.unidadeId());
        Ciclos.Intervalo intervalo = Ciclos.intervalo(hoje, 1, plano.duracaoMeses());
        long ciclo = novoCiclo(id, 1, intervalo, plano, pedido.unidadeId(), pedido.forma(), quem);
        Map<String, Object> depois = new LinkedHashMap<>();
        depois.put("clienteId", pedido.clienteId());
        depois.put("planoId", plano.id());
        depois.put("dataBase", hoje.toString());
        depois.put("cicloId", ciclo);
        depois.put("precoPago", plano.preco().toPlainString());
        auditoria.registrar("assinatura", id, "ASSINATURA_CONTRATADA", null, depois, null, quem);
        if (chave != null) {
            idempotencia.registrar(quem, chave, CONTRATAR, hash, id);
        }
        log.info("assinatura contratada id={} plano={}", id, plano.id());
        return id;
    }

    /**
     * Renovação: o próximo ciclo começa no fim do último (antecipada); vencida, recomeça hoje e
     * redefine a data base. No máximo um ciclo futuro (P29).
     */
    @Transactional
    public long renovar(long id, Renovacao pedido, UUID chave, long quem) {
        exigirPagamento(pedido.unidadeId(), pedido.forma());
        if (pedido.numeroCiclo() == null) {
            throw new EntradaInvalidaException("numeroCiclo", "Informe o número do ciclo.");
        }
        String hash = null;
        if (chave != null) {
            hash = idempotencia.hash(Map.of("assinaturaId", id, "pedido", pedido));
            Optional<Long> existente = idempotencia.travarEProcurar(quem, chave, RENOVAR, hash);
            if (existente.isPresent()) {
                return existente.get();
            }
        }
        Assinatura lida = assinaturas.porId(id).orElseThrow(Assinaturas::naoEncontrada);
        catalogo.travarCliente(lida.clienteId());
        Assinatura assinatura = assinaturas.travar(id).orElseThrow(Assinaturas::naoEncontrada);
        if ("CANCELADA".equals(assinatura.status())) {
            throw new RegraNegocioException(
                    "STATUS_INVALIDO", "Assinatura cancelada não renova. Contrate uma nova.");
        }
        if (assinatura.cancelamentoAgendado()) {
            throw new RegraNegocioException(
                    "CANCELAMENTO_AGENDADO",
                    "A assinatura tem cancelamento agendado. Desfaça o cancelamento para renovar.");
        }
        LocalDate hoje = hoje();
        List<Ciclo> ciclos = assinaturas.ciclos(id);
        Ciclo ultimo = ciclos.getLast();
        if (ultimo.inicio().isAfter(hoje) || pedido.numeroCiclo() != ultimo.numero() + 1) {
            throw new ConflitoException(
                    "CICLO_DIVERGENTE",
                    "A assinatura já tem o ciclo " + ultimo.numero() + ". Atualize e confira.");
        }
        Plano plano = planos.porId(assinatura.planoId()).orElseThrow(GestaoDePlanos::naoEncontrado);
        boolean vencida = "EXPIRADA".equals(assinatura.status()) || !ultimo.fim().isAfter(hoje);
        Ciclos.Intervalo intervalo;
        LocalDate dataBase = assinatura.dataBase();
        if (vencida) {
            if ("ATIVA".equals(assinatura.status())) {
                encerramento.seVencida(assinatura, hoje, quem);
            }
            assinaturas
                    .ativaDoCliente(assinatura.clienteId())
                    .ifPresent(outra -> {
                        throw new ConflitoException(
                                "ASSINATURA_ATIVA_EXISTENTE",
                                "O cliente já tem outra assinatura ativa.");
                    });
            dataBase = hoje;
            assinaturas.reativar(id, "EXPIRADA", dataBase);
            intervalo = Ciclos.intervalo(dataBase, 1, plano.duracaoMeses());
        } else {
            LocalDate base = dataBase;
            int k = (int) ciclos.stream().filter(c -> !c.inicio().isBefore(base)).count() + 1;
            intervalo = Ciclos.intervalo(dataBase, k, plano.duracaoMeses());
        }
        long ciclo =
                novoCiclo(
                        id,
                        ultimo.numero() + 1,
                        intervalo,
                        plano,
                        pedido.unidadeId(),
                        pedido.forma(),
                        quem);
        Map<String, Object> depois = new LinkedHashMap<>();
        depois.put("cicloId", ciclo);
        depois.put("numero", ultimo.numero() + 1);
        depois.put("inicio", intervalo.inicio().toString());
        depois.put("fim", intervalo.fim().toString());
        depois.put("dataBase", dataBase.toString());
        depois.put("precoPago", plano.preco().toPlainString());
        auditoria.registrar(
                "assinatura",
                id,
                "ASSINATURA_RENOVADA",
                Map.of("status", assinatura.status(), "dataBase", assinatura.dataBase().toString()),
                depois,
                null,
                quem);
        if (chave != null) {
            idempotencia.registrar(quem, chave, RENOVAR, hash, id);
        }
        log.info("assinatura renovada id={} ciclo={} vencida={}", id, ultimo.numero() + 1, vencida);
        return id;
    }

    /** Vale no fim do último ciclo pago; até lá segue ATIVA. Repetir não tem efeito. */
    @Transactional
    public void cancelar(long id, long quem) {
        Assinatura assinatura = ativaEmVigor(id);
        if (assinatura.cancelamentoAgendado()) {
            return;
        }
        if (assinaturas.agendarCancelamento(id, Instant.now(relogio), quem) == 1) {
            auditoria.registrar(
                    "assinatura",
                    id,
                    "CANCELAMENTO_AGENDADO",
                    Map.of("cancelamentoAgendado", false),
                    Map.of("cancelamentoAgendado", true),
                    null,
                    quem);
        }
    }

    @Transactional
    public void desfazerCancelamento(long id, long quem) {
        Assinatura assinatura = ativaEmVigor(id);
        if (!assinatura.cancelamentoAgendado()) {
            return;
        }
        if (assinaturas.desfazerCancelamento(id) == 1) {
            auditoria.registrar(
                    "assinatura",
                    id,
                    "CANCELAMENTO_DESFEITO",
                    Map.of("cancelamentoAgendado", true),
                    Map.of("cancelamentoAgendado", false),
                    null,
                    quem);
        }
    }

    private Assinatura ativaEmVigor(long id) {
        Assinatura assinatura = assinaturas.travar(id).orElseThrow(Assinaturas::naoEncontrada);
        boolean vigente =
                "ATIVA".equals(assinatura.status())
                        && assinaturas.ciclos(id).getLast().fim().isAfter(hoje());
        if (!vigente) {
            throw new RegraNegocioException("STATUS_INVALIDO", "A assinatura não está mais ativa.");
        }
        return assinatura;
    }

    private long novoCiclo(
            long assinaturaId,
            int numero,
            Ciclos.Intervalo intervalo,
            Plano plano,
            long unidadeId,
            Forma forma,
            long quem) {
        long ciclo =
                assinaturas.criarCiclo(
                        assinaturaId, numero, intervalo.inicio(), intervalo.fim(), plano.preco());
        for (Item item : plano.itens()) {
            assinaturas.criarSaldo(ciclo, item.servicoId(), item.quantidadePorCiclo());
        }
        pagamentos.registrar(ciclo, unidadeId, plano.preco(), forma, quem);
        return ciclo;
    }

    private void exigirPagamento(Long unidadeId, Forma forma) {
        if (forma == null) {
            throw new EntradaInvalidaException("forma", "Escolha a forma de pagamento.");
        }
        if (unidadeId == null) {
            throw new EntradaInvalidaException("unidadeId", "Escolha a unidade.");
        }
        catalogo.unidade(unidadeId)
                .filter(CatalogoDaAgenda.UnidadeDaAgenda::ativa)
                .orElseThrow(() -> new NaoEncontradoException("Unidade não encontrada."));
    }

    private LocalDate hoje() {
        return LocalDate.ofInstant(relogio.instant(), Fuso.SAO_PAULO);
    }

    static NaoEncontradoException naoEncontrada() {
        return new NaoEncontradoException("Assinatura não encontrada.");
    }
}
