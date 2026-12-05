package com.example.backend.security;

import com.example.backend.entity.Account;
import com.example.backend.repository.AccountRepository;
import com.example.backend.service.AccountService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AccountDetailsService implements UserDetailsService {

	private final AccountRepository accountRepository;

	public AccountDetailsService(AccountRepository accountRepository) {
		this.accountRepository = accountRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		Account account = accountRepository.findByEmail(AccountService.normalizeEmail(email))
			.orElseThrow(() -> new UsernameNotFoundException("Account not found."));
		return User.withUsername(account.getEmail())
			.password(account.getPasswordHash() == null ? "" : account.getPasswordHash())
			.roles(account.getRole().name())
			.build();
	}
}
