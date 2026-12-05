package com.example.backend.security;

import com.example.backend.repository.AccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutreachAuthorization {
  private final AccountRepository accounts;
  private final Long departmentId;

  public OutreachAuthorization(
      AccountRepository accounts,
      @Value("${app.security.outreach-department-id:0}") Long departmentId) {
    this.accounts = accounts;
    this.departmentId = departmentId;
  }

  /** Method-security entry point also handles calls outside an HTTP session. */
  @Transactional(readOnly = true)
  public boolean canCreatePlacement() {
    return canCreatePlacement(
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication());
  }

  @Transactional(readOnly = true)
  public boolean canCreatePlacement(Authentication auth) {
    if (auth == null
        || !auth.isAuthenticated()
        || !(auth.getPrincipal() instanceof AccountSession s)
        || departmentId == null
        || departmentId <= 0) return false;
    var a = accounts.findById(s.accountId()).orElse(null);
    if (a == null
        || a.getSecurityVersion() != s.securityVersion()
        || a.getGoogleIssuer() == null
        || a.getGoogleSubject() == null
        || a.getEmployee() == null) return false;
    var d = a.getEmployee().getDepartment();
    return d != null && departmentId.equals(d.getId());
  }
}
