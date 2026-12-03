package com.proyecto.servicios.repositorys.auth;

import com.proyecto.servicios.entity.auth.AuthChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AuthChallengeRepository extends JpaRepository<AuthChallenge, Long> {
    Optional<AuthChallenge> findByChallengeHash(String challengeHash);
}
