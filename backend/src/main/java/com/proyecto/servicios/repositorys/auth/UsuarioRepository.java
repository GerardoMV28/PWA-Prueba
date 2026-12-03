package com.proyecto.servicios.repositorys.auth;

import com.proyecto.servicios.entity.auth.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsernameIgnoreCase(String username);

    Optional<Usuario> findByCorreoElectronicoIgnoreCase(String correoElectronico);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByCorreoElectronicoIgnoreCase(String correoElectronico);
}
