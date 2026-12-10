package com.bladeflow.identidade.infra;

import com.bladeflow.compartilhado.seguranca.Perfil;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Leituras e transições da tela Equipe (ADR-0030). Ativação e perfis mudam por SQL condicional;
 * quem pode tirar o último ADMIN espera a trava {@link #travarAdmins()}.
 */
@Repository
public class EquipeJdbc {

    /** Perfis que fazem a conta aparecer na Equipe. */
    public static final Set<Perfil> PERFIS_DA_EQUIPE =
            EnumSet.of(Perfil.ADMIN, Perfil.ATENDENTE, Perfil.BARBEIRO);

    /** Chave da trava transacional dos ADMIN (pg_advisory_xact_lock). */
    private static final long TRAVA_DOS_ADMINS = 7_301_001L;

    public record Linha(
            long id,
            String nome,
            String telefone,
            Set<Perfil> perfis,
            boolean ativo,
            boolean comAcesso) {}

    private static final String SELECT =
            """
            SELECT u.id, u.nome, u.telefone, u.ativo,
                   u.senha_hash IS NOT NULL AND u.telefone_verificado AS com_acesso,
                   string_agg(p.perfil, ',' ORDER BY p.perfil) AS perfis
              FROM usuario u
              JOIN usuario_perfil p ON p.usuario_id = u.id
             WHERE u.anonimizado_em IS NULL
               AND EXISTS (SELECT 1 FROM usuario_perfil e
                            WHERE e.usuario_id = u.id AND e.perfil IN ('ADMIN', 'ATENDENTE', 'BARBEIRO'))
            """;

    private final NamedParameterJdbcTemplate jdbc;

    EquipeJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Linha> listar() {
        return jdbc.query(
                SELECT + " GROUP BY u.id ORDER BY u.ativo DESC, lower(u.nome), u.id",
                (r, n) -> linha(r));
    }

    public Optional<Linha> porId(long id) {
        return jdbc
                .query(
                        SELECT + " AND u.id = :id GROUP BY u.id",
                        parametro("id", id),
                        (r, n) -> linha(r))
                .stream()
                .findFirst();
    }

    /** Serializa quem pode tirar um ADMIN ativo, até o fim da transação. */
    public void travarAdmins() {
        jdbc.queryForObject(
                "SELECT pg_advisory_xact_lock(:chave)::text",
                parametro("chave", TRAVA_DOS_ADMINS),
                String.class);
    }

    /** ADMIN ativos e não anonimizados; leia depois de {@link #travarAdmins()}. */
    public int adminsAtivos() {
        Integer total =
                jdbc.queryForObject(
                        """
                        SELECT count(*) FROM usuario u
                          JOIN usuario_perfil p ON p.usuario_id = u.id AND p.perfil = 'ADMIN'
                         WHERE u.ativo AND u.anonimizado_em IS NULL
                        """,
                        new MapSqlParameterSource(),
                        Integer.class);
        return total == null ? 0 : total;
    }

    /** Muda a ativação só se estiver no estado esperado; retorna se a linha mudou. */
    public boolean mudarAtivacao(long id, boolean ativo) {
        return jdbc.update(
                        """
                        UPDATE usuario SET ativo = :ativo
                         WHERE id = :id AND ativo = :esperado AND anonimizado_em IS NULL
                        """,
                        new MapSqlParameterSource("id", id)
                                .addValue("ativo", ativo)
                                .addValue("esperado", !ativo))
                == 1;
    }

    public void adicionarPerfil(long id, Perfil perfil) {
        jdbc.update(
                """
                INSERT INTO usuario_perfil (usuario_id, perfil) VALUES (:id, :perfil)
                ON CONFLICT DO NOTHING
                """,
                parametro("id", id).addValue("perfil", perfil.name()));
    }

    public void removerPerfil(long id, Perfil perfil) {
        jdbc.update(
                "DELETE FROM usuario_perfil WHERE usuario_id = :id AND perfil = :perfil",
                parametro("id", id).addValue("perfil", perfil.name()));
    }

    /** Trava a linha da conta (mudanças de perfil da mesma pessoa em fila). */
    public boolean travar(long id) {
        return !jdbc.queryForList(
                        "SELECT id FROM usuario WHERE id = :id AND anonimizado_em IS NULL FOR UPDATE",
                        parametro("id", id),
                        Long.class)
                .isEmpty();
    }

    private static MapSqlParameterSource parametro(String nome, Object valor) {
        return new MapSqlParameterSource(nome, valor);
    }

    private static Linha linha(java.sql.ResultSet r) throws java.sql.SQLException {
        Set<Perfil> perfis = EnumSet.noneOf(Perfil.class);
        Arrays.stream(r.getString("perfis").split(",")).map(Perfil::valueOf).forEach(perfis::add);
        return new Linha(
                r.getLong("id"),
                r.getString("nome"),
                r.getString("telefone"),
                perfis,
                r.getBoolean("ativo"),
                r.getBoolean("com_acesso"));
    }
}
