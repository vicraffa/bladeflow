package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.DiaDaReserva.Candidato;
import com.bladeflow.agenda.aplicacao.DiaDaReserva.DeFora;
import com.bladeflow.agenda.aplicacao.DiaDaReserva.Dia;
import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.assinatura.CreditosDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.ServicoDaAgenda;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Horários livres de um dia na grade de 15 min (SPEC 4.1, P04, P34). Só leitura e sem trava: a
 * criação confere tudo de novo depois de travar o cliente e os barbeiros.
 */
@Service
public class ConsultarDisponibilidade {

    /** Horário livre: quem pode atender e o menor preço entre eles ("a partir de"). */
    public record HorarioLivre(Instant inicio, List<Long> barbeiroIds, BigDecimal aPartirDe) {}

    public record BarbeiroOfertado(long id, String nome, BigDecimal preco, int atendimentosNoDia) {}

    public record BarbeiroDeFora(long id, String nome, List<String> servicosQueNaoFaz) {}

    public record Disponibilidade(
            LocalDate data,
            int duracaoMinutos,
            List<HorarioLivre> horarios,
            List<BarbeiroOfertado> barbeiros,
            List<BarbeiroDeFora> deFora) {}

    /** Por serviço: coberto pela assinatura (com o disponível; nulo = ilimitado) ou avulso. */
    public record ServicoCoberto(long servicoId, boolean coberto, Integer disponivel) {}

    /**
     * O que a assinatura do cliente cobre na data (P38). {@code limiteAtingido}: já está no máximo
     * de agendamentos futuros do plano, e a reserva com a assinatura seria recusada.
     */
    public record Cobertura(List<ServicoCoberto> servicos, boolean limiteAtingido) {}

    private final DiaDaReserva dia;
    private final CreditosDaAgenda creditos;
    private final CatalogoDaAgenda catalogo;
    private final AgendamentoRepository agendamentos;
    private final Clock relogio;

    ConsultarDisponibilidade(
            DiaDaReserva dia,
            CreditosDaAgenda creditos,
            CatalogoDaAgenda catalogo,
            AgendamentoRepository agendamentos,
            Clock relogio) {
        this.dia = dia;
        this.creditos = creditos;
        this.catalogo = catalogo;
        this.agendamentos = agendamentos;
        this.relogio = relogio;
    }

    /**
     * Cobertura para quem vai ser atendido: no app, o próprio cliente; no painel, o {@code
     * clienteId} informado (recepção). Sem cliente → nulo.
     */
    @Transactional(readOnly = true)
    public Cobertura cobertura(
            LocalDate data, List<Long> servicoIds, Long clienteId, UsuarioAutenticado usuario) {
        Optional<Long> cliente =
                usuario.canal() == Canal.APP && usuario.tem(Perfil.CLIENTE)
                        ? catalogo.clienteDoUsuario(usuario.usuarioId())
                        : (usuario.tem(Perfil.ADMIN) || usuario.tem(Perfil.ATENDENTE))
                                ? Optional.ofNullable(clienteId)
                                : Optional.empty();
        if (cliente.isEmpty() || servicoIds == null) {
            return null;
        }
        Optional<CreditosDaAgenda.Cobertura> doCliente = creditos.cobertura(cliente.get(), data);
        List<ServicoCoberto> servicos =
                servicoIds.stream()
                        .map(id -> {
                            CreditosDaAgenda.SaldoDoServico saldo =
                                    doCliente.map(c -> c.porServico().get(id)).orElse(null);
                            return saldo == null
                                    ? new ServicoCoberto(id, false, null)
                                    : new ServicoCoberto(id, true, saldo.disponivel());
                        })
                        .toList();
        boolean limite =
                doCliente.isPresent()
                        && agendamentos.futurosComAssinatura(cliente.get(), Instant.now(relogio))
                                >= doCliente.get().maxAgendamentosFuturos();
        return new Cobertura(servicos, limite);
    }

    @Transactional(readOnly = true)
    public Disponibilidade executar(
            long unidadeId, LocalDate data, List<Long> servicoIds, Long barbeiroId) {
        dia.exigirUnidade(unidadeId);
        List<ServicoDaAgenda> servicos = dia.servicos(servicoIds);
        dia.exigirHorizonte(data);
        Dia montado = dia.montar(unidadeId, data, servicos);

        List<Candidato> considerados = montado.candidatos();
        if (barbeiroId != null) {
            considerados = considerados.stream().filter(c -> c.id() == barbeiroId).toList();
            if (considerados.isEmpty()) {
                throw barbeiroIndisponivel();
            }
        }

        Map<Instant, List<Candidato>> porHorario = new TreeMap<>();
        for (Candidato candidato : considerados) {
            for (Instant inicio :
                    Horarios.livres(
                            data,
                            candidato.janela(),
                            candidato.ocupados(),
                            montado.duracaoMinutos(),
                            montado.minimo())) {
                porHorario.computeIfAbsent(inicio, k -> new ArrayList<>()).add(candidato);
            }
        }
        List<HorarioLivre> horarios =
                porHorario.entrySet().stream()
                        .map(e ->
                                new HorarioLivre(
                                        e.getKey(),
                                        e.getValue().stream().map(Candidato::id).toList(),
                                        e.getValue().stream()
                                                .map(c -> c.preco(servicos))
                                                .min(Comparator.naturalOrder())
                                                .orElseThrow()))
                        .toList();
        return new Disponibilidade(
                data,
                montado.duracaoMinutos(),
                horarios,
                considerados.stream()
                        .map(c ->
                                new BarbeiroOfertado(
                                        c.id(),
                                        c.barbeiro().nome(),
                                        c.preco(servicos),
                                        c.ativosNoDia()))
                        .toList(),
                barbeiroId != null
                        ? List.of()
                        : montado.deFora().stream()
                                .map((DeFora d) ->
                                        new BarbeiroDeFora(d.id(), d.nome(), d.servicosQueNaoFaz()))
                                .toList());
    }

    static RegraNegocioException barbeiroIndisponivel() {
        return new RegraNegocioException(
                "BARBEIRO_INDISPONIVEL",
                "Este barbeiro não atende nesta unidade ou não faz todos os serviços escolhidos.");
    }
}
