package com.example.backend.security;

import com.example.backend.entity.Account;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class LocalAccountPrincipal extends User implements AccountSession {
  private final Long id;
  private final long version;

  public LocalAccountPrincipal(Account a) {
    super(
        a.getEmail(),
        a.getPasswordHash() == null ? "" : a.getPasswordHash(),
        List.of(new SimpleGrantedAuthority("ROLE_" + a.getRole().name())));
    id = a.getId();
    version = a.getSecurityVersion();
  }

  public Long accountId() {
    return id;
  }

  public long securityVersion() {
    return version;
  }
}
