package com.example.backend.security;

import com.example.backend.entity.AccountRole;
import com.example.backend.repository.AccountRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class CurrentSessionFilter extends OncePerRequestFilter {
  private final AccountRepository accounts;
  private final AdminPolicy admins;

  public CurrentSessionFilter(AccountRepository accounts, AdminPolicy admins) {
    this.accounts = accounts;
    this.admins = admins;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof AccountSession snapshot) {
      var a = accounts.findById(snapshot.accountId()).orElse(null);
      boolean stale = a == null || a.getSecurityVersion() != snapshot.securityVersion();
      // Also detect role changes made by trusted SQL without the entity setter.
      if (a != null) {
        stale |=
            auth.getAuthorities().stream()
                .noneMatch(
                    authority -> authority.getAuthority().equals("ROLE_" + a.getRole().name()));
      }
      if (a != null && a.getRole() == AccountRole.ADMIN)
        stale |= !admins.allows(a.getEmail()) || a.getGoogleSubject() == null;
      if (stale) {
        SecurityContextHolder.clearContext();
        var session = req.getSession(false);
        if (session != null) session.invalidate();
        ApiSecurityErrors.write(res, 401, "SESSION_REVOKED", "Sign in again.");
        return;
      }
    }
    chain.doFilter(req, res);
  }
}
