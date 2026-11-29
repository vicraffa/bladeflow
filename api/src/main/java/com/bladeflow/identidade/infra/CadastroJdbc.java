package com.bladeflow.identidade.infra;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** SQL do cadastro que não cabe no JPA: trava por telefone, aceite, cliente, alertas e limpeza. */
@Repository
public class CadastroJdbc {

    private final JdbcTemplate jdbc;

    CadastroJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Serializa, até o fim da transação, quem mexe no cadastro do mesmo telefone. */
    public void travarTelefone(String telefone) {
        jdbc.query(
                "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                (ResultSetExtractor<Void>) resultado -> null,
                "cadastro:" + telefone);
    }

    /** Aceite da versão dos termos; repetir só atualiza o instante. */
    public void registrarAceite(long usuarioId, String versao, Instant agora) {
        jdbc.update(
                """
                INSERT INTO aceite_termos (usuario_id, versao, aceito_em) VALUES (?, ?, ?)
                ON CONFLICT (usuario_id, versao) DO UPDATE SET aceito_em = EXCLUDED.aceito_em
                """,
                usuarioId,
                versao,
                Timestamp.from(agora));
    }

    /** Linha de cliente do usuário (SPEC 5); repetir não tem efeito. */
    public void criarCliente(long usuarioId) {
        jdbc.update(
                "INSERT INTO cliente (usuario_id) VALUES (?) ON CONFLICT (usuario_id) DO NOTHING",
                usuarioId);
    }

    /**
     * Um alerta para cada ADMIN ativo. A chave por fato, dia e pessoa faz o mesmo fato avisar uma
     * vez só (ADR-0012). Transação própria: o alerta fica mesmo quando o pedido que o disparou é
     * recusado. Retorna quantos alertas novos foram criados.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int alertarAdmins(
            String fato, LocalDate dia, String titulo, String corpo, Instant agora) {
        return jdbc.update(
                """
                INSERT INTO notificacao (usuario_id, tipo, chave, titulo, corpo, criada_em)
                SELECT u.id, 'ALERTA_SISTEMA', ? || ':' || ? || ':' || u.id, ?, ?, ?
                FROM usuario u
                JOIN usuario_perfil p ON p.usuario_id = u.id AND p.perfil = 'ADMIN'
                WHERE u.ativo
                ON CONFLICT (chave) DO NOTHING
                """,
                fato,
                dia.toString(),
                titulo,
                corpo,
                Timestamp.from(agora));
    }

    /** Apaga cadastros pelo app não confirmados, criados antes do limite, com códigos e aceites. */
    public int apagarCadastrosPendentes(Instant limite) {
        return jdbc.update(
                """
                WITH vencidos AS (
                    SELECT id FROM usuario
                    WHERE NOT telefone_verificado AND senha_hash IS NOT NULL AND criado_em < ?
                ),
                codigos AS (
                    DELETE FROM codigo_verificacao WHERE usuario_id IN (SELECT id FROM vencidos)
                ),
                aceites AS (
                    DELETE FROM aceite_termos WHERE usuario_id IN (SELECT id FROM vencidos)
                ),
                perfis AS (
                    DELETE FROM usuario_perfil WHERE usuario_id IN (SELECT id FROM vencidos)
                )
                DELETE FROM usuario WHERE id IN (SELECT id FROM vencidos)
                """,
                Timestamp.from(limite));
    }
}
