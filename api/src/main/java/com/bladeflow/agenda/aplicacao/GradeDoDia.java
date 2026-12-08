package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.dominio.Horarios.Faixa;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.BarbeiroDoDia;
import com.bladeflow.cadastro.CatalogoDaAgenda.IntervaloDoDia;
import com.bladeflow.cadastro.CatalogoDaAgenda.Periodo;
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

    public record Coluna(long id, String nome, List<Faixa> expediente, List<Periodo> bloqueios) {}

    public record Grade(LocalDate data, List<Faixa> funcionamento, List<Coluna> barbeiros) {}

    private final CatalogoDaAgenda catalogo;

    GradeDoDia(CatalogoDaAgenda catalogo) {
        this.catalogo = catalogo;
    }

    public Grade executar(long unidadeId, LocalDate data) {
        catalogo.unidade(unidadeId)
                .orElseThrow(() -> new NaoEncontradoException("Unidade não encontrada."));
        return montar(unidadeId, data, null);
    }

    /**
     * Minha agenda do barbeiro: só a própria coluna, na unidade atual. Sem cadastro de barbeiro
     * ativo, a grade vem vazia.
     */
    @PreAuthorize("hasRole('BARBEIRO')")
    public Grade doBarbeiro(long usuarioId, LocalDate data) {
        return catalogo.unidadeDoBarbeiroDoUsuario(usuarioId)
                .map(unidadeId -> montar(unidadeId, data, usuarioId))
                .orElseGet(() -> new Grade(data, List.of(), List.of()));
    }

    private Grade montar(long unidadeId, LocalDate data, Long soDoUsuario) {
        List<Faixa> funcionamento = faixas(catalogo.funcionamento(unidadeId, data));
        List<Coluna> colunas =
                catalogo.barbeirosDoDia(unidadeId, data).stream()
                        .filter(b -> soDoUsuario == null || b.usuarioId() == soDoUsuario)
                        .map((BarbeiroDoDia b) ->
                                new Coluna(
                                        b.id(),
                                        b.nome(),
                                        Horarios.intersecao(funcionamento, faixas(b.jornada())),
                                        b.bloqueios()))
                        .toList();
        return new Grade(data, funcionamento, colunas);
    }

    private static List<Faixa> faixas(List<IntervaloDoDia> intervalos) {
        return intervalos.stream().map(i -> new Faixa(i.inicio(), i.fim())).toList();
    }
}
