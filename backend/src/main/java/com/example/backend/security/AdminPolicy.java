package com.example.backend.security;

import com.example.backend.service.AccountService;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AdminPolicy {
  private final Set<String> emails = new HashSet<>();

  public AdminPolicy(@Value("${app.security.admin-emails:}") String configured) {
    Arrays.stream(configured.split(","))
        .filter(s -> !s.isBlank())
        .map(AccountService::normalizeEmail)
        .forEach(emails::add);
  }

  public boolean allows(String email) {
    return emails.contains(AccountService.normalizeEmail(email));
  }
}
