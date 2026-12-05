package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.dominio.Horarios.Faixa;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.BarbeiroDoDia;
import com.bladeflow.cadastro.CatalogoDaAgenda.BloqueioDoDia;
import com.bladeflow.cadastro.CatalogoDaAgenda.IntervaloDoDia;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moldura da grade do dia no painel (painel-v1.md): o funcionamento da unidade na data (a exceção
 * já aplicada) e, por barbeiro ativo, o expediente (funcionamento ∩ jornada, a mesma janela da
 * disponibilidade) e os bloqueios com o motivo. Os agendamentos vêm de {@code GET /v1/agenda}.
 */
@Service
@Transactional(readOnly = true)
@PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
public class GradeDoDia {

    public record Coluna(
            long id, String nome, List<Faixa> expediente, List<BloqueioDoDia> bloqueios) {}

    public record Grade(LocalDate data, List<Faixa> funcionamento, List<Coluna> barbeiros) {}

    private final CatalogoDaAgenda catalogo;

    GradeDoDia(CatalogoDaAgenda catalogo) {
        this.catalogo = catalogo;
    }

    public Grade executar(long unidadeId, LocalDate data) {
        catalogo.unidade(unidadeId)
                .orElseThrow(() -> new NaoEncontradoException("Unidade não encontrada."));
        List<Faixa> funcionamento = faixas(catalogo.funcionamento(unidadeId, data));
        List<Coluna> colunas =
                catalogo.barbeirosDoDia(unidadeId, data).stream()
                        .map((BarbeiroDoDia b) ->
                                new Coluna(
                                        b.id(),
                                        b.nome(),
                                        Horarios.intersecao(funcionamento, faixas(b.jornada())),
                                        catalogo.bloqueiosDoDia(b.id(), data)))
                        .toList();
        return new Grade(data, funcionamento, colunas);
    }

    private static List<Faixa> faixas(List<IntervaloDoDia> intervalos) {
        return intervalos.stream().map(i -> new Faixa(i.inicio(), i.fim())).toList();
    }
}
