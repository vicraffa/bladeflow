package com.bladeflow.assinatura.aplicacao;

import com.bladeflow.assinatura.infra.PlanosJdbc;
import com.bladeflow.assinatura.infra.PlanosJdbc.Plano;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leitura dos planos (SPEC 4.4): ativos para todos; inativos só para o ADMIN (quem chama decide).
 */
@Service
@Transactional(readOnly = true)
public class ConsultasDePlanos {

    public record PlanoVisto(Plano plano, Map<Long, String> nomesDosServicos) {}

    private final PlanosJdbc planos;
    private final CatalogoDaAgenda catalogo;

    ConsultasDePlanos(PlanosJdbc planos, CatalogoDaAgenda catalogo) {
        this.planos = planos;
        this.catalogo = catalogo;
    }

    public List<PlanoVisto> listar(boolean comInativos) {
        return vistos(planos.listar(comInativos));
    }

    /** Inativo só para o ADMIN; para os outros é 404. */
    public PlanoVisto detalhe(long id, boolean comInativos) {
        return vistos(
                        List.of(
                                planos.porId(id)
                                        .filter(p -> comInativos || p.ativo())
                                        .orElseThrow(GestaoDePlanos::naoEncontrado)))
                .getFirst();
    }

    private List<PlanoVisto> vistos(List<Plano> lista) {
        Set<Long> servicos = new HashSet<>();
        lista.forEach(p -> p.itens().forEach(i -> servicos.add(i.servicoId())));
        Map<Long, String> nomes = catalogo.nomesDosServicos(servicos);
        return lista.stream().map(p -> new PlanoVisto(p, nomes)).toList();
    }
}
