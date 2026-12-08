package com.bladeflow.relatorio.aplicacao;

import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.relatorio.infra.RelatoriosJdbc;
import com.bladeflow.relatorio.infra.RelatoriosJdbc.AtendimentoProduzido;
import com.bladeflow.relatorio.infra.RelatoriosJdbc.ContagemPorPlano;
import com.bladeflow.relatorio.infra.RelatoriosJdbc.LinhaDeCaixa;
import com.bladeflow.relatorio.infra.RelatoriosJdbc.TotalDoServico;
import com.bladeflow.relatorio.infra.RelatoriosJdbc.UsoDoServico;
import com.bladeflow.relatorio.infra.RelatoriosJdbc.Vencendo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Visões de caixa, produção e assinaturas (SPEC 3.1, P16, P27; ADR-0028). Caixa: ADMIN e ATENDENTE.
 * Produção: ADMIN, e o BARBEIRO só a própria. Assinaturas: só ADMIN. Período em datas de São Paulo,
 * de até 366 dias.
 */
@Service
@Transactional(readOnly = true)
public class Relatorios {

    static final int MAXIMO_DE_DIAS = 366;
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public record Periodo(LocalDate de, LocalDate ate) {}

    // Caixa

    public record TotaisDoCaixa(
            String atendimentos,
            String assinaturas,
            String total,
            String gorjeta,
            long pagamentos) {}

    public record TotalPorForma(String forma, String total, String gorjeta, long pagamentos) {}

    public record LinhaDoCaixa(
            LocalDate data,
            long unidadeId,
            String unidade,
            String forma,
            String atendimentos,
            String assinaturas,
            String total,
            String gorjeta,
            long pagamentos) {}

    public record Caixa(
            Periodo periodo,
            TotaisDoCaixa totais,
            List<TotalPorForma> porForma,
            List<LinhaDoCaixa> linhas) {}

    // Produção

    public record ValoresDeProducao(
            long atendimentos, String avulso, String assinatura, String total, String gorjeta) {}

    public record ProducaoDoBarbeiro(
            Long barbeiroId,
            String barbeiro,
            long unidadeId,
            String unidade,
            ValoresDeProducao valores) {}

    public record ProducaoDoDia(LocalDate data, ValoresDeProducao valores) {}

    public record Producao(
            Periodo periodo,
            ValoresDeProducao totais,
            List<ProducaoDoBarbeiro> porBarbeiro,
            List<ProducaoDoDia> porDia) {}

    // Assinaturas

    public record AssinaturasDoPlano(
            long planoId,
            String plano,
            long ativas,
            long vendidas,
            long renovadas,
            long canceladas,
            String receita) {}

    public record TotaisDeAssinaturas(
            long ativas, long vendidas, long renovadas, long canceladas, String receita) {}

    public record AssinaturaVencendo(
            long assinaturaId,
            long clienteId,
            String cliente,
            String plano,
            LocalDate ultimoDia,
            boolean cancelamentoAgendado) {}

    public record UsoDosCreditos(
            long servicoId,
            String servico,
            long usados,
            long reservados,
            long totalDosCiclos,
            boolean ilimitado) {}

    public record Assinaturas(
            Periodo periodo,
            TotaisDeAssinaturas totais,
            List<AssinaturasDoPlano> porPlano,
            List<AssinaturaVencendo> vencendoNaSemana,
            List<UsoDosCreditos> creditos) {}

    private final RelatoriosJdbc jdbc;
    private final Clock relogio;

    Relatorios(RelatoriosJdbc jdbc, Clock relogio) {
        this.jdbc = jdbc;
        this.relogio = relogio;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public Caixa caixa(LocalDate de, LocalDate ate, Long unidadeId) {
        Periodo periodo = validar(de, ate);
        List<LinhaDoCaixa> linhas =
                jdbc.caixa(inicio(de), inicio(ate.plusDays(1)), unidadeId).stream()
                        .map(Relatorios::linha)
                        .toList();
        Map<String, List<LinhaDoCaixa>> porForma =
                linhas.stream()
                        .collect(
                                Collectors.groupingBy(
                                        LinhaDoCaixa::forma, TreeMap::new, Collectors.toList()));
        return new Caixa(
                periodo,
                new TotaisDoCaixa(
                        soma(linhas, LinhaDoCaixa::atendimentos),
                        soma(linhas, LinhaDoCaixa::assinaturas),
                        soma(linhas, LinhaDoCaixa::total),
                        soma(linhas, LinhaDoCaixa::gorjeta),
                        linhas.stream().mapToLong(LinhaDoCaixa::pagamentos).sum()),
                porForma.entrySet().stream()
                        .map(e ->
                                new TotalPorForma(
                                        e.getKey(),
                                        soma(e.getValue(), LinhaDoCaixa::total),
                                        soma(e.getValue(), LinhaDoCaixa::gorjeta),
                                        e.getValue().stream()
                                                .mapToLong(LinhaDoCaixa::pagamentos)
                                                .sum()))
                        .toList(),
                linhas);
    }

    private static LinhaDoCaixa linha(LinhaDeCaixa l) {
        return new LinhaDoCaixa(
                l.data(),
                l.unidadeId(),
                l.unidade(),
                l.forma(),
                texto(l.atendimentos()),
                texto(l.assinaturas()),
                texto(l.atendimentos().add(l.assinaturas())),
                texto(l.gorjeta()),
                l.pagamentos());
    }

    /** O barbeiro (sem ADMIN) vê só a própria produção: o filtro de barbeiro é ignorado. */
    @PreAuthorize("hasAnyRole('ADMIN', 'BARBEIRO')")
    public Producao producao(
            LocalDate de,
            LocalDate ate,
            Long unidadeId,
            Long barbeiroId,
            UsuarioAutenticado usuario) {
        Periodo periodo = validar(de, ate);
        Long filtro = barbeiroId;
        if (!usuario.tem(Perfil.ADMIN)) {
            filtro = jdbc.barbeiroDoUsuario(usuario.usuarioId()).orElse(-1L);
        }
        List<AtendimentoProduzido> atendimentos =
                jdbc.producao(inicio(de), inicio(ate.plusDays(1)), unidadeId, filtro);

        Map<String, List<AtendimentoProduzido>> porBarbeiro = new LinkedHashMap<>();
        atendimentos.stream()
                .sorted(
                        Comparator.comparing((AtendimentoProduzido a) ->
                                        a.barbeiro() == null ? "" : a.barbeiro())
                                .thenComparing(AtendimentoProduzido::unidade))
                .forEach(a ->
                        porBarbeiro
                                .computeIfAbsent(
                                        a.barbeiroId() + "-" + a.unidadeId(),
                                        k -> new ArrayList<>())
                                .add(a));
        Map<LocalDate, List<AtendimentoProduzido>> porDia =
                atendimentos.stream()
                        .collect(
                                Collectors.groupingBy(
                                        AtendimentoProduzido::data,
                                        TreeMap::new,
                                        Collectors.toList()));
        return new Producao(
                periodo,
                valores(atendimentos),
                porBarbeiro.values().stream()
                        .map(lista -> {
                            AtendimentoProduzido a = lista.getFirst();
                            return new ProducaoDoBarbeiro(
                                    a.barbeiroId(),
                                    a.barbeiro(),
                                    a.unidadeId(),
                                    a.unidade(),
                                    valores(lista));
                        })
                        .toList(),
                porDia.entrySet().stream()
                        .map(e -> new ProducaoDoDia(e.getKey(), valores(e.getValue())))
                        .toList());
    }

    /** Avulso já com o desconto do atendimento (nunca negativo); assinatura pelo preço gravado. */
    private static ValoresDeProducao valores(List<AtendimentoProduzido> lista) {
        BigDecimal avulso = ZERO;
        BigDecimal assinatura = ZERO;
        BigDecimal gorjeta = ZERO;
        for (AtendimentoProduzido a : lista) {
            avulso = avulso.add(a.avulsoBruto().subtract(a.desconto()).max(BigDecimal.ZERO));
            assinatura = assinatura.add(a.assinatura());
            gorjeta = gorjeta.add(a.gorjeta());
        }
        return new ValoresDeProducao(
                lista.size(),
                texto(avulso),
                texto(assinatura),
                texto(avulso.add(assinatura)),
                texto(gorjeta));
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Assinaturas assinaturas(LocalDate de, LocalDate ate, Long unidadeId) {
        Periodo periodo = validar(de, ate);
        Instant inicio = inicio(de);
        Instant fim = inicio(ate.plusDays(1));
        Map<Long, ContagemPorPlano> vendidas =
                porPlano(jdbc.ciclosQueComecam(de, ate, unidadeId, true));
        Map<Long, ContagemPorPlano> renovadas =
                porPlano(jdbc.ciclosQueComecam(de, ate, unidadeId, false));
        Map<Long, ContagemPorPlano> canceladas = porPlano(jdbc.canceladas(inicio, fim, unidadeId));
        Map<Long, ContagemPorPlano> ativas = porPlano(jdbc.ativas(ate, fim, unidadeId));

        List<AssinaturasDoPlano> planos =
                jdbc.planos().stream()
                        .map(p ->
                                new AssinaturasDoPlano(
                                        p.id(),
                                        p.nome(),
                                        quantidade(ativas, p.id()),
                                        quantidade(vendidas, p.id()),
                                        quantidade(renovadas, p.id()),
                                        quantidade(canceladas, p.id()),
                                        texto(
                                                valor(vendidas, p.id())
                                                        .add(valor(renovadas, p.id())))))
                        .filter(p -> p.ativas() + p.vendidas() + p.renovadas() + p.canceladas() > 0)
                        .toList();

        LocalDate hoje = LocalDate.now(relogio.withZone(Fuso.SAO_PAULO));
        List<AssinaturaVencendo> vencendo =
                jdbc.vencendo(hoje, inicio(hoje.plusDays(1)), hoje.plusDays(7), unidadeId).stream()
                        .map(Relatorios::vencendo)
                        .toList();

        Map<Long, TotalDoServico> totais =
                jdbc.creditosDosCiclos(ate, fim, unidadeId).stream()
                        .collect(Collectors.toMap(TotalDoServico::servicoId, t -> t));
        Map<Long, UsoDoServico> usos =
                jdbc.usoDosCreditos(inicio, fim, unidadeId).stream()
                        .collect(Collectors.toMap(UsoDoServico::servicoId, u -> u));
        Map<Long, String> nomes = new TreeMap<>();
        totais.values().forEach(t -> nomes.put(t.servicoId(), t.servico()));
        usos.values().forEach(u -> nomes.put(u.servicoId(), u.servico()));
        List<UsoDosCreditos> creditos =
                nomes.entrySet().stream()
                        .map(e -> {
                            UsoDoServico u = usos.get(e.getKey());
                            TotalDoServico t = totais.get(e.getKey());
                            return new UsoDosCreditos(
                                    e.getKey(),
                                    e.getValue(),
                                    u == null ? 0 : u.usados(),
                                    u == null ? 0 : u.reservados(),
                                    t == null ? 0 : t.total(),
                                    t != null && t.ilimitado());
                        })
                        .sorted(Comparator.comparing(UsoDosCreditos::servico))
                        .toList();

        return new Assinaturas(
                periodo,
                new TotaisDeAssinaturas(
                        planos.stream().mapToLong(AssinaturasDoPlano::ativas).sum(),
                        planos.stream().mapToLong(AssinaturasDoPlano::vendidas).sum(),
                        planos.stream().mapToLong(AssinaturasDoPlano::renovadas).sum(),
                        planos.stream().mapToLong(AssinaturasDoPlano::canceladas).sum(),
                        soma(planos, AssinaturasDoPlano::receita)),
                planos,
                vencendo,
                creditos);
    }

    private static AssinaturaVencendo vencendo(Vencendo v) {
        return new AssinaturaVencendo(
                v.assinaturaId(),
                v.clienteId(),
                v.cliente(),
                v.plano(),
                v.ultimoDia(),
                v.cancelamentoAgendado());
    }

    private static Map<Long, ContagemPorPlano> porPlano(List<ContagemPorPlano> lista) {
        return lista.stream().collect(Collectors.toMap(ContagemPorPlano::planoId, c -> c));
    }

    private static long quantidade(Map<Long, ContagemPorPlano> mapa, long planoId) {
        ContagemPorPlano c = mapa.get(planoId);
        return c == null ? 0 : c.quantidade();
    }

    private static BigDecimal valor(Map<Long, ContagemPorPlano> mapa, long planoId) {
        ContagemPorPlano c = mapa.get(planoId);
        return c == null || c.valor() == null ? ZERO : c.valor();
    }

    private static <T> String soma(List<T> lista, Function<T, String> valor) {
        return texto(lista.stream().map(valor).map(BigDecimal::new).reduce(ZERO, BigDecimal::add));
    }

    /** Dinheiro como string com 2 casas no JSON (CLAUDE.md). */
    private static String texto(BigDecimal valor) {
        return valor.setScale(2).toPlainString();
    }

    private static Instant inicio(LocalDate dia) {
        return dia.atStartOfDay(Fuso.SAO_PAULO).toInstant();
    }

    private static Periodo validar(LocalDate de, LocalDate ate) {
        if (de == null || ate == null) {
            throw new EntradaInvalidaException("de", "Informe o início e o fim do período.");
        }
        if (ate.isBefore(de)) {
            throw new EntradaInvalidaException("ate", "O fim do período vem antes do início.");
        }
        if (ChronoUnit.DAYS.between(de, ate) + 1 > MAXIMO_DE_DIAS) {
            throw new EntradaInvalidaException(
                    "ate", "O período pode ter no máximo " + MAXIMO_DE_DIAS + " dias.");
        }
        return new Periodo(de, ate);
    }
}
