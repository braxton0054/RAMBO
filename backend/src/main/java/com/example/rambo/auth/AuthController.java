package com.example.rambo.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/login")
	public AuthService.LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
		return authService.login(request.email(), request.password(), httpRequest.getHeader("User-Agent"));
	}

	@GetMapping("/me")
	public AuthService.UserView me(@AuthenticationPrincipal AuthPrincipal principal) {
		return AuthService.toView(principal);
	}

	@PostMapping("/logout")
	public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
		if (authorization != null && authorization.startsWith("Bearer ")) {
			authService.logout(authorization.substring("Bearer ".length()).trim());
		}
	}

	public record LoginRequest(@NotBlank(message = "Email is required") @Email(message = "Enter a valid email") String email,
			@NotBlank(message = "Password is required") String password) {
	}

}
