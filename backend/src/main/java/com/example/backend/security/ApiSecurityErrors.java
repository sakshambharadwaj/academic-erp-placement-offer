package com.example.backend.security;

import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

public final class ApiSecurityErrors {
  private ApiSecurityErrors() {}

  public static void write(HttpServletResponse response, int status, String code, String message)
      throws IOException {
    response.setStatus(status);
    response.setContentType("application/json");
    response.setCharacterEncoding("UTF-8");
    response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
  }

  public static final AuthenticationEntryPoint UNAUTHENTICATED =
      (req, res, ex) -> write(res, 401, "UNAUTHENTICATED", "Sign in to continue.");
  public static final AccessDeniedHandler FORBIDDEN =
      (req, res, ex) ->
          write(
              res,
              403,
              ex instanceof CsrfException ? "CSRF_INVALID" : "FORBIDDEN",
              ex instanceof CsrfException
                  ? "Refresh the CSRF token and try again."
                  : "Access is denied.");
}
