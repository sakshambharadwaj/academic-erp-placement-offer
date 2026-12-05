package com.example.backend.security;

import com.example.backend.entity.Account;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.*;

public class GoogleAccountPrincipal extends DefaultOidcUser implements AccountSession {
  private final Long id;
  private final long version;

  public GoogleAccountPrincipal(OidcUser user, Account a) {
    super(
        List.of(new SimpleGrantedAuthority("ROLE_" + a.getRole().name())),
        user.getIdToken(),
        user.getUserInfo(),
        "sub");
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
