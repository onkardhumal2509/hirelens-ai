package com.hirelens.ai.security;

import com.hirelens.ai.user.AppUser;
import com.hirelens.ai.user.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class GoogleOAuthSuccessHandler implements AuthenticationSuccessHandler {
	private final AppUserRepository userRepository;
	private final JwtService jwtService;

	public GoogleOAuthSuccessHandler(AppUserRepository userRepository, JwtService jwtService) {
		this.userRepository = userRepository;
		this.jwtService = jwtService;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		OAuth2User principal = (OAuth2User) authentication.getPrincipal();
		String email = String.valueOf(principal.getAttribute("email")).trim().toLowerCase();
		String name = String.valueOf(principal.getAttribute("name"));
		AppUser user = userRepository.findByEmail(email)
				.orElseGet(() -> userRepository.save(
						new AppUser(email, null, name, AppUser.AuthProvider.GOOGLE)));
		String token = jwtService.generateToken(user);
		response.sendRedirect("/?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8));
	}
}
