package com.example.backend.controller;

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

import com.example.backend.dto.AccountRegistrationRequest;
import com.example.backend.dto.CurrentAccountResponse;
import com.example.backend.dto.PasswordRequest;
import com.example.backend.entity.Account;
import com.example.backend.repository.AccountRepository;
import com.example.backend.service.AccountService;

@RestController
@RequestMapping("/api/auth")
public class AccountController {

	private final AccountService accountService;
	private final AccountRepository accountRepository;

	public AccountController(AccountService accountService, AccountRepository accountRepository) {
		this.accountService = accountService;
		this.accountRepository = accountRepository;
	}

	@PostMapping("/register")
	@org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
	public void register(@Valid @RequestBody AccountRegistrationRequest request) {
		accountService.register(request.email(), request.password());
	}

	@GetMapping("/me")
	public CurrentAccountResponse currentAccount(Authentication authentication) {
		String email = accountEmail(authentication);
		Account account = accountRepository.findByEmail(AccountService.normalizeEmail(email))
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account was not found."));
		return new CurrentAccountResponse(
			account.getEmail(),
			account.getRole().name(),
			account.getPasswordHash() != null
		);
	}

	@PostMapping("/password")
	@org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
	public void setPassword(
		Authentication authentication,
		@Valid @RequestBody PasswordRequest request
	) {
		accountService.setPassword(accountEmail(authentication), request.password());
	}

	private String accountEmail(Authentication authentication) {
		if (authentication.getPrincipal() instanceof OidcUser oidcUser) {
			return oidcUser.getEmail();
		}
		return authentication.getName();
	}
}
