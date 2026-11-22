package com.hirelens.ai.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

@Configuration
@Conditional(GoogleOAuthCredentialsPresent.class)
public class GoogleOAuthClientConfiguration {
	@Bean
	ClientRegistrationRepository googleClientRegistrationRepository(Environment environment) {
		ClientRegistration registration = ClientRegistration.withRegistrationId("google")
				.clientId(environment.getRequiredProperty("GOOGLE_CLIENT_ID"))
				.clientSecret(environment.getRequiredProperty("GOOGLE_CLIENT_SECRET"))
				.clientName("Google")
				.authorizationGrantType(org.springframework.security.oauth2.core.AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
				.scope("openid", "profile", "email")
				.authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
				.tokenUri("https://oauth2.googleapis.com/token")
				.userInfoUri("https://openidconnect.googleapis.com/v1/userinfo")
				.userNameAttributeName("sub")
				.jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
				.build();
		return new InMemoryClientRegistrationRepository(registration);
	}
}

class GoogleOAuthCredentialsPresent implements org.springframework.context.annotation.Condition {
	@Override
	public boolean matches(org.springframework.context.annotation.ConditionContext context,
			org.springframework.core.type.AnnotatedTypeMetadata metadata) {
		Environment environment = context.getEnvironment();
		String clientId = environment.getProperty("GOOGLE_CLIENT_ID");
		String clientSecret = environment.getProperty("GOOGLE_CLIENT_SECRET");
		return clientId != null && !clientId.isBlank()
				&& clientSecret != null && !clientSecret.isBlank();
	}
}
