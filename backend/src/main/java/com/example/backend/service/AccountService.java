package com.example.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.entity.Account;
import com.example.backend.entity.AccountRole;
import com.example.backend.repository.AccountRepository;

@Service
public class AccountService {

	private final AccountRepository accountRepository;
	private final PasswordEncoder passwordEncoder;

	public AccountService(AccountRepository accountRepository, PasswordEncoder passwordEncoder) {
		this.accountRepository = accountRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public void register(String email, String password) {
		validatePassword(password);
		String normalizedEmail = normalizeEmail(email);
		if (accountRepository.existsByEmail(normalizedEmail)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
		}
		accountRepository.save(new Account(
			normalizedEmail,
			passwordEncoder.encode(password),
			AccountRole.USER
		));
	}

	@Transactional
	public Account synchronizeGoogleAccount(String email, boolean admin) {
		String normalizedEmail = normalizeEmail(email);
		Account account = accountRepository.findByEmail(normalizedEmail)
			.orElseGet(() -> new Account(normalizedEmail, null, AccountRole.USER));
		AccountRole role = admin ? AccountRole.ADMIN : AccountRole.USER;
		if (account.getRole() != role) {
			account.setRole(role);
			if (admin) {
				account.setPasswordHash(null);
			}
		}
		return accountRepository.save(account);
	}

	@Transactional
	public void setPassword(String email, String password) {
		validatePassword(password);
		Account account = accountRepository.findByEmail(normalizeEmail(email))
			.orElseThrow(() -> new ResponseStatusException(
				HttpStatus.NOT_FOUND,
				"Sign in with Google before setting a local password."
			));
		if (account.getPasswordHash() != null) {
			throw new ResponseStatusException(
				HttpStatus.CONFLICT,
				"A local password is already set for this account."
			);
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
				HttpStatus.BAD_REQUEST,
				"Password must not exceed 72 UTF-8 bytes."
			);
		}
	}
}
