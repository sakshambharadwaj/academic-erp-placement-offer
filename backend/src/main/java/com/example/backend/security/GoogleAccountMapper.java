package com.example.backend.security;

import com.example.backend.service.AccountService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

@Component
public class GoogleAccountMapper {
  private final AccountService accounts;
  private final AdminPolicy admins;

  public GoogleAccountMapper(AccountService accounts, AdminPolicy admins) {
    this.accounts = accounts;
    this.admins = admins;
  }

  // Spring's OIDC client validates signature, issuer, audience, nonce and token lifetime before
  // this mapping.
  public GoogleAccountPrincipal map(OidcUser user) {
    if (user.getEmail() == null
        || user.getIssuer() == null
        || user.getSubject() == null
        || !Boolean.TRUE.equals(user.getClaimAsBoolean("email_verified")))
      throw new OAuth2AuthenticationException(
          new OAuth2Error("invalid_user_info"), "Google sign-in requires a verified email.");
    try {
      var account =
          accounts.synchronizeGoogleAccount(
              user.getEmail(),
              user.getIssuer().toString(),
              user.getSubject(),
              admins.allows(user.getEmail()));
      return new GoogleAccountPrincipal(user, account);
    } catch (DataIntegrityViolationException ex) {
      throw new OAuth2AuthenticationException(
          new OAuth2Error("identity_conflict"),
          "Identity linking requires trusted administrator reconciliation.");
    }
  }
}
