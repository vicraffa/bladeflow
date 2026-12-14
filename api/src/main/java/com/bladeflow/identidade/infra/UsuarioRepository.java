package com.bladeflow.identidade.infra;

import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.dominio.Usuario;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /** Só contas com telefone confirmado podem entrar; o índice parcial garante uma só. */
    Optional<Usuario> findByTelefoneAndTelefoneVerificadoTrue(String telefone);

    boolean existsByTelefone(String telefone);

    /** A conta travada ({@code FOR UPDATE}): duas trocas de senha simultâneas se enfileiram. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> travar(@Param("id") long id);

    @Query("select count(u) > 0 from Usuario u join u.perfis p where p = :perfil")
    boolean existeComPerfil(@Param("perfil") Perfil perfil);

    /**
     * A conta do telefone: confirmada, ou criada pela recepção sem senha. São as que o índice
     * {@code uk_usuario_telefone} mantém únicas (SPEC 5).
     */
    @Query(
            "select u from Usuario u where u.telefone = :telefone"
                    + " and (u.telefoneVerificado = true or u.senhaHash is null)")
    Optional<Usuario> contaDoTelefone(@Param("telefone") String telefone);

    /** Cadastro pelo app ainda não confirmado do telefone, o mais recente. */
    Optional<Usuario>
            findFirstByTelefoneAndTelefoneVerificadoFalseAndSenhaHashNotNullOrderByCriadoEmDesc(
                    String telefone);
}
