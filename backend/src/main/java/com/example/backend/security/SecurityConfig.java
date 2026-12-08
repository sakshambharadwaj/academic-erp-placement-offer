package com.example.backend.security;

import com.example.backend.repository.AccountRepository;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      OidcUserService oidc,
      OutreachAuthorization outreach,
      AccountRepository accounts,
      AdminPolicy admins)
      throws Exception {
    http.authorizeHttpRequests(
            a ->
                a.requestMatchers(HttpMethod.GET, "/api/csrf", "/api/hello")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login")
                    .permitAll()
                    .requestMatchers("/api/auth/me", "/api/auth/password")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/courses/**")
                    .hasAnyRole("ADMIN", "USER")
                    .requestMatchers("/api/courses/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/placements")
                    .access(
                        (auth, ctx) ->
                            new AuthorizationDecision(outreach.canCreatePlacement(auth.get())))
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/placements",
                        "/api/placements/*",
                        "/api/placement-options/organisations",
                        "/api/placement-options/domains",
                        "/api/placement-options/specialisations")
                    .access(
                        (auth, ctx) ->
                            new AuthorizationDecision(outreach.canCreatePlacement(auth.get())))
                    .requestMatchers("/api/**")
                    .denyAll()
                    .anyRequest()
                    .permitAll())
        .addFilterBefore(new CurrentSessionFilter(accounts, admins), AuthorizationFilter.class)
        .formLogin(
            f ->
                f.loginProcessingUrl("/api/auth/login")
                    .usernameParameter("email")
                    .passwordParameter("password")
                    .successHandler((req, res, auth) -> res.setStatus(200))
                    .failureHandler(
                        (req, res, ex) ->
                            ApiSecurityErrors.write(
                                res, 401, "BAD_CREDENTIALS", "Email or password is incorrect.")))
        .oauth2Login(
            o ->
                o.defaultSuccessUrl("/", true)
                    .userInfoEndpoint(u -> u.oidcUserService(oidc))
                    .failureHandler(
                        (req, res, ex) -> res.sendRedirect("/?oauthError=authentication_failed")))
        .logout(l -> l.logoutSuccessUrl("/"))
        .exceptionHandling(
            e ->
                e.accessDeniedHandler(ApiSecurityErrors.FORBIDDEN)
                    .defaultAuthenticationEntryPointFor(
                        ApiSecurityErrors.UNAUTHENTICATED,
                        req -> req.getServletPath().startsWith("/api/")));
    return http.build();
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  OidcUserService oidcUserService(GoogleAccountMapper mapper) {
    OidcUserService delegate = new OidcUserService();
    return new OidcUserService() {
      @Override
      public OidcUser loadUser(
          org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest request) {
        return mapper.map(delegate.loadUser(request));
      }
    };
  }
}
