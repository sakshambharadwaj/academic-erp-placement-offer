package com.example.backend.controller;

import com.example.backend.dto.AccountRegistrationRequest;
import com.example.backend.dto.CurrentAccountResponse;
import com.example.backend.dto.PasswordRequest;
import com.example.backend.entity.Account;
import com.example.backend.repository.AccountRepository;
import com.example.backend.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AccountController {

  private final AccountService accountService;
  private final AccountRepository accountRepository;
  private final com.example.backend.security.OutreachAuthorization outreach;

  public AccountController(
      AccountService accountService,
      AccountRepository accountRepository,
      com.example.backend.security.OutreachAuthorization outreach) {
    this.accountService = accountService;
    this.accountRepository = accountRepository;
    this.outreach = outreach;
  }

  @PostMapping("/register")
  @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
  public void register(@Valid @RequestBody AccountRegistrationRequest request) {
    accountService.register(request.email(), request.password());
  }

  @GetMapping("/me")
  public CurrentAccountResponse currentAccount(Authentication authentication) {
    String email = accountEmail(authentication);
    Account account =
        accountRepository
            .findByEmail(AccountService.normalizeEmail(email))
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account was not found."));
    return new CurrentAccountResponse(
        account.getEmail(),
        account.getRole().name(),
        account.getPasswordHash() != null,
        outreach.canCreatePlacement(authentication));
  }

  @PostMapping("/password")
  @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
  public void setPassword(
      Authentication authentication, @Valid @RequestBody PasswordRequest request) {
    if (!(authentication.getPrincipal()
        instanceof com.example.backend.security.GoogleAccountPrincipal)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Google sign-in is required to set a password.");
    }
    accountService.setPassword(accountEmail(authentication), request.password());
  }

  private String accountEmail(Authentication authentication) {
    if (authentication.getPrincipal() instanceof OidcUser oidcUser) {
      return oidcUser.getEmail();
    }
    return authentication.getName();
  }
}
