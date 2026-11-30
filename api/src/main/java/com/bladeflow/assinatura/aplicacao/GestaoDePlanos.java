package com.bladeflow.assinatura.aplicacao;

import com.bladeflow.assinatura.infra.PlanosJdbc;
import com.bladeflow.assinatura.infra.PlanosJdbc.Dados;
import com.bladeflow.assinatura.infra.PlanosJdbc.Item;
import com.bladeflow.assinatura.infra.PlanosJdbc.Plano;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.ServicoDaAgenda;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Planos de assinatura (SPEC 4.4): só o ADMIN escreve. A edição vale para contratações e renovações
 * futuras; ciclos já pagos não mudam (o preço e os saldos ficam no ciclo).
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class GestaoDePlanos {

    public record ItemInformado(Long servicoId, Integer quantidadePorCiclo) {}

    public record PlanoInformado(
            String nome,
            String preco,
            Integer duracaoMeses,
            Integer maxAgendamentosFuturos,
            List<ItemInformado> itens) {}

    private final PlanosJdbc planos;
    private final CatalogoDaAgenda catalogo;
    private final Auditoria auditoria;

    GestaoDePlanos(PlanosJdbc planos, CatalogoDaAgenda catalogo, Auditoria auditoria) {
        this.planos = planos;
        this.catalogo = catalogo;
        this.auditoria = auditoria;
    }

    @Transactional
    public long criar(PlanoInformado informado, long quem) {
        Dados dados = dados(informado);
        List<Item> itens = itens(informado.itens());
        long id = planos.criar(dados);
        planos.substituirItens(id, itens);
        auditoria.registrar("plano", id, "PLANO_CRIADO", null, retrato(dados, itens), null, quem);
        return id;
    }

    @Transactional
    public void editar(long id, PlanoInformado informado, long quem) {
        if (!planos.travar(id)) {
            throw naoEncontrado();
        }
        Plano antes = planos.porId(id).orElseThrow(GestaoDePlanos::naoEncontrado);
        Dados dados = dados(informado);
        List<Item> itens = itens(informado.itens());
        planos.atualizar(id, dados);
        planos.substituirItens(id, itens);
        auditoria.registrar(
                "plano",
                id,
                "PLANO_ALTERADO",
                retrato(
                        new Dados(
                                antes.nome(),
                                antes.preco(),
                                antes.duracaoMeses(),
                                antes.maxAgendamentosFuturos()),
                        antes.itens()),
                retrato(dados, itens),
                null,
                quem);
    }

    /** Inativo não aparece para contratar; as assinaturas existentes seguem e renovam. */
    @Transactional
    public void mudarAtivacao(long id, boolean ativo, long quem) {
        if (!planos.travar(id)) {
            throw naoEncontrado();
        }
        if (planos.mudarAtivacao(id, ativo) == 1) {
            auditoria.registrar(
                    "plano",
                    id,
                    ativo ? "PLANO_REATIVADO" : "PLANO_INATIVADO",
                    Map.of("ativo", !ativo),
                    Map.of("ativo", ativo),
                    null,
                    quem);
        }
    }

    private static Dados dados(PlanoInformado p) {
        String nome = p.nome() == null ? "" : p.nome().strip();
        if (nome.isEmpty() || nome.length() > 80) {
            throw new EntradaInvalidaException("nome", "Informe o nome (até 80 caracteres).");
        }
        BigDecimal preco = preco(p.preco());
        if (p.duracaoMeses() == null || p.duracaoMeses() < 1 || p.duracaoMeses() > 24) {
            throw new EntradaInvalidaException(
                    "duracaoMeses", "Informe a duração de 1 a 24 meses.");
        }
        if (p.maxAgendamentosFuturos() == null
                || p.maxAgendamentosFuturos() < 1
                || p.maxAgendamentosFuturos() > 100) {
            throw new EntradaInvalidaException(
                    "maxAgendamentosFuturos", "Informe de 1 a 100 agendamentos futuros.");
        }
        return new Dados(nome, preco, p.duracaoMeses(), p.maxAgendamentosFuturos());
    }

    private static BigDecimal preco(String texto) {
        BigDecimal preco;
        try {
            preco = texto == null ? null : new BigDecimal(texto.strip());
        } catch (NumberFormatException erro) {
            preco = null;
        }
        if (preco == null || preco.signum() <= 0 || preco.scale() > 2) {
            throw new EntradaInvalidaException(
                    "preco", "Informe o preço com até 2 casas, maior que zero (ex.: 99.90).");
        }
        return Dinheiro.normalizar(preco);
    }

    private List<Item> itens(List<ItemInformado> informados) {
        if (informados == null || informados.isEmpty()) {
            throw new EntradaInvalidaException("itens", "Inclua pelo menos um serviço no plano.");
        }
        List<Long> ids = informados.stream().map(ItemInformado::servicoId).toList();
        if (ids.contains(null) || new HashSet<>(ids).size() != ids.size()) {
            throw new EntradaInvalidaException("itens", "Serviço vazio ou repetido no plano.");
        }
        List<ServicoDaAgenda> servicos = catalogo.servicos(ids);
        if (servicos.size() != ids.size()) {
            throw new NaoEncontradoException("Serviço não encontrado.");
        }
        servicos.stream()
                .filter(s -> !s.ativo())
                .findFirst()
                .ifPresent(s -> {
                    throw new RegraNegocioException(
                            "SERVICO_INATIVO", "O serviço " + s.nome() + " não está ativo.");
                });
        for (ItemInformado item : informados) {
            if (item.quantidadePorCiclo() != null
                    && (item.quantidadePorCiclo() < 1 || item.quantidadePorCiclo() > 100)) {
                throw new EntradaInvalidaException(
                        "quantidadePorCiclo",
                        "Informe de 1 a 100 por ciclo, ou deixe vazio para ilimitado.");
            }
        }
        return informados.stream()
                .map(i -> new Item(i.servicoId(), i.quantidadePorCiclo()))
                .toList();
    }

    private static Map<String, Object> retrato(Dados dados, List<Item> itens) {
        Map<String, Object> retrato = new LinkedHashMap<>();
        retrato.put("nome", dados.nome());
        retrato.put("preco", dados.preco().toPlainString());
        retrato.put("duracaoMeses", dados.duracaoMeses());
        retrato.put("maxAgendamentosFuturos", dados.maxAgendamentosFuturos());
        retrato.put(
                "itens",
                itens.stream()
                        .map(i -> {
                            Map<String, Object> item = new LinkedHashMap<>();
                            item.put("servicoId", i.servicoId());
                            item.put("quantidadePorCiclo", i.quantidadePorCiclo());
                            return item;
                        })
                        .toList());
        return retrato;
    }

    static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Plano não encontrado.");
    }
}
