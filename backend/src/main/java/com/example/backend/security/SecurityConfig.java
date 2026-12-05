package com.example.backend.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import com.example.backend.entity.Account;
import com.example.backend.service.AccountService;

@Configuration
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(
		HttpSecurity http,
		OidcUserService oidcUserService
	) throws Exception {
		http
			.authorizeHttpRequests(authorize -> authorize
					.requestMatchers(HttpMethod.GET, "/api/courses/**").hasAnyRole("ADMIN", "USER")
				.requestMatchers("/api/courses/**").hasRole("ADMIN")
				.requestMatchers("/api/auth/me", "/api/auth/password").authenticated()
				.anyRequest().permitAll()
			)
			.formLogin(form -> form
				.loginProcessingUrl("/api/auth/login")
				.usernameParameter("email")
				.passwordParameter("password")
				.successHandler((request, response, authentication) -> response.setStatus(HttpStatus.OK.value()))
				.failureHandler((request, response, exception) -> {
					response.setStatus(HttpStatus.UNAUTHORIZED.value());
					response.setContentType(MediaType.APPLICATION_JSON_VALUE);
					response.getWriter().write("{\"message\":\"Email or password is incorrect.\"}");
				})
			)
			.oauth2Login(oauth2 -> oauth2
				.defaultSuccessUrl("/", true)
				.userInfoEndpoint(userInfo -> userInfo.oidcUserService(oidcUserService))
			)
			.logout(logout -> logout.logoutSuccessUrl("/"))
			.exceptionHandling(exceptions -> exceptions
				.defaultAuthenticationEntryPointFor(
					new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
					request -> request.getServletPath().startsWith("/api/")
				)
			);
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	OidcUserService oidcUserService(
		@Value("${app.security.admin-emails:}") String adminEmails,
		AccountService accountService
	) {
		Set<String> admins = Arrays.stream(adminEmails.split(","))
			.map(String::trim)
			.filter(email -> !email.isEmpty())
			.map(email -> email.toLowerCase(Locale.ROOT))
			.collect(Collectors.toUnmodifiableSet());

		OidcUserService delegate = new OidcUserService();
		return new OidcUserService() {
			@Override
			public OidcUser loadUser(
				org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest userRequest
			) {
				OidcUser user = delegate.loadUser(userRequest);
				String email = user.getEmail();
				boolean verified = Boolean.TRUE.equals(user.getClaimAsBoolean("email_verified"));
				if (email == null || !verified) {
					throw new OAuth2AuthenticationException(
						new OAuth2Error("invalid_user_info"),
						"Google sign-in requires a verified email address."
					);
				}
				boolean admin = admins.contains(email.toLowerCase(Locale.ROOT));
				Account account = accountService.synchronizeGoogleAccount(email, admin);
				Collection<GrantedAuthority> authorities = user.getAuthorities().stream()
					.collect(Collectors.toCollection(ArrayList::new));
				authorities.add(new SimpleGrantedAuthority("ROLE_" + account.getRole().name()));
				return new DefaultOidcUser(authorities, user.getIdToken(), user.getUserInfo(), "sub");
			}
		};
	}
}
