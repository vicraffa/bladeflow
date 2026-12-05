package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.compartilhado.Pagina;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pendências da recepção para o painel (painel-v1.md): a lista "não atualizado" e as contagens das
 * três abas, que somadas dão o contador do menu. As regras de cada lista são as mesmas das rotas de
 * cada aba.
 */
@Service
@Transactional(readOnly = true)
@PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
public class PendenciasDaRecepcao {

    public record Contagem(long semPagamento, long naoAtualizado, long semBarbeiro) {
        public long total() {
            return semPagamento + naoAtualizado + semBarbeiro;
        }
    }

    private final AgendamentoRepository agendamentos;
    private final VistaDoAgendamento vista;

    PendenciasDaRecepcao(AgendamentoRepository agendamentos, VistaDoAgendamento vista) {
        this.agendamentos = agendamentos;
        this.vista = vista;
    }

    /** {@code unidadeId} nulo = todas as unidades; por início. */
    public Pagina<AgendamentoVisto> naoAtualizados(
            Long unidadeId, Integer pagina, Integer tamanho) {
        int[] limites = Pagina.validar(pagina, tamanho);
        Page<Agendamento> resultado =
                agendamentos.naoAtualizados(unidadeId, PageRequest.of(limites[0], limites[1]));
        return new Pagina<>(
                vista.montar(resultado.getContent(), true),
                limites[0],
                limites[1],
                resultado.getTotalElements());
    }

    public Contagem contagem(Long unidadeId) {
        return new Contagem(
                agendamentos.contarSemPagamento(unidadeId),
                agendamentos.naoAtualizados(unidadeId, PageRequest.of(0, 1)).getTotalElements(),
                agendamentos.contarSemBarbeiro(unidadeId));
    }
}
