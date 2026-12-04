package leg.estoque.repository;

import leg.estoque.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByEmail(String email);

    @Modifying
    @Transactional
    @Query(value="UPDATE users SET password = :senhaNova WHERE email = :email" , nativeQuery=true)
    void TrocarSenha(@Param("email")String email,@Param("senhaNova") String senhaNova);

    boolean existsByUsuario(String usuario);
}
