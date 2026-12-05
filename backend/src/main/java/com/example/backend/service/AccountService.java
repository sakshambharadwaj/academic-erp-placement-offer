package com.example.backend.service;

import com.example.backend.entity.Account;
import com.example.backend.entity.AccountRole;
import com.example.backend.repository.AccountRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

  private final AccountRepository accountRepository;
  private final PasswordEncoder passwordEncoder;
  private final com.example.backend.repository.EmployeeRepository employees;

  public AccountService(
      AccountRepository accountRepository,
      PasswordEncoder passwordEncoder,
      com.example.backend.repository.EmployeeRepository employees) {
    this.accountRepository = accountRepository;
    this.passwordEncoder = passwordEncoder;
    this.employees = employees;
  }

  @Transactional
  public void register(String email, String password) {
    validatePassword(password);
    String normalizedEmail = normalizeEmail(email);
    if (accountRepository.existsByEmail(normalizedEmail)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "An account with this email already exists.");
    }
    accountRepository.save(
        new Account(normalizedEmail, passwordEncoder.encode(password), AccountRole.USER));
  }

  // Called only after the OIDC provider has verified issuer, subject and email.
  @Transactional
  public Account synchronizeGoogleAccount(
      String email, String issuer, String subject, boolean admin) {
    if (email == null || issuer == null || subject == null || subject.isBlank())
      throw identityConflict();
    String normalizedEmail = normalizeEmail(email);
    Account account =
        accountRepository.findByGoogleIssuerAndGoogleSubject(issuer, subject).orElse(null);
    var byEmail = accountRepository.findByEmail(normalizedEmail);
    if (account == null) {
      // Never silently merge a local/preclaimed account, even for a verified email.
      if (byEmail.isPresent()) throw identityConflict();
      account = new Account(normalizedEmail, null, AccountRole.USER);
      account.bindGoogle(issuer, subject);
      var matches = employees.findAllByEmailIgnoreCase(normalizedEmail);
      if (matches.size() > 1) throw identityConflict();
      if (matches.size() == 1) {
        if (accountRepository.existsByEmployee_Id(matches.get(0).getId())) throw identityConflict();
        account.setEmployee(matches.get(0));
      }
    } else if (!account.getEmail().equals(normalizedEmail)) {
      // Email changes need a trusted reconciliation; the stable identity is never transferred.
      throw identityConflict();
    }
    // Do not automatically relink an existing account: a removed association is a revocation.
    account.setRole(admin ? AccountRole.ADMIN : AccountRole.USER);
    return accountRepository.saveAndFlush(account);
  }

  private org.springframework.security.oauth2.core.OAuth2AuthenticationException
      identityConflict() {
    return new org.springframework.security.oauth2.core.OAuth2AuthenticationException(
        new org.springframework.security.oauth2.core.OAuth2Error("identity_conflict"),
        "Identity linking requires trusted administrator reconciliation.");
  }

  @Transactional
  public void setPassword(String email, String password) {
    validatePassword(password);
    Account account =
        accountRepository
            .findByEmail(normalizeEmail(email))
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sign in with Google before setting a local password."));
    if (account.getPasswordHash() != null) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "A local password is already set for this account.");
    }
    account.setPasswordHash(passwordEncoder.encode(password));
    accountRepository.save(account);
  }

  public static String normalizeEmail(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private void validatePassword(String password) {
    if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
    }
  }
}
