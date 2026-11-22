package com.hirelens.ai.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.beans.factory.ObjectProvider;

@Configuration
public class SecurityConfig {
	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final GoogleOAuthSuccessHandler googleOAuthSuccessHandler;
	private final ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositories;

	public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
			GoogleOAuthSuccessHandler googleOAuthSuccessHandler,
			ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositories) {
		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
		this.googleOAuthSuccessHandler = googleOAuthSuccessHandler;
		this.clientRegistrationRepositories = clientRegistrationRepositories;
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers("/", "/index.html", "/error").permitAll()
						.requestMatchers("/assets/**", "/favicon.ico").permitAll()
						.requestMatchers("/api/auth/**").permitAll()
						.requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
						.requestMatchers("/api/**").authenticated()
						.anyRequest().permitAll())
				.exceptionHandling(exceptions -> exceptions
						.defaultAuthenticationEntryPointFor(
								(request, response, exception) -> response.sendError(401, "Unauthorized"),
								new AntPathRequestMatcher("/api/**")))
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
		if (clientRegistrationRepositories.getIfAvailable() != null) {
			http.oauth2Login(oauth -> oauth.successHandler(googleOAuthSuccessHandler));
		}
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
