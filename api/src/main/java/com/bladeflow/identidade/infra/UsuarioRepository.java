package com.bladeflow.identidade.infra;

import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.dominio.Usuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /** Só contas com telefone confirmado podem entrar; o índice parcial garante uma só. */
    Optional<Usuario> findByTelefoneAndTelefoneVerificadoTrue(String telefone);

    boolean existsByTelefone(String telefone);

    @Query("select count(u) > 0 from Usuario u join u.perfis p where p = :perfil")
    boolean existeComPerfil(@Param("perfil") Perfil perfil);
}
