package com.example.backend.repository;

import com.example.backend.entity.Account;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {

  Optional<Account> findByEmail(String email);

  boolean existsByEmail(String email);

  Optional<Account> findByGoogleIssuerAndGoogleSubject(String issuer, String subject);

  boolean existsByEmployee_Id(Long employeeId);
}
