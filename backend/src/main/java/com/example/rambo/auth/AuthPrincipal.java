package com.example.rambo.auth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record AuthPrincipal(
		UUID userId,
		String email,
		String displayName,
		String platformRole,
		List<Membership> memberships) {

	public record Membership(
			UUID schoolId,
			String schoolName,
			String schoolSlug,
			String schoolStatus,
			String roleCode) {
	}

	public boolean isPlatformUser() {
		return platformRole != null;
	}

	public boolean isSuperAdmin() {
		return "OWNER".equals(platformRole) || "SUPER_ADMIN".equals(platformRole);
	}

	public Optional<Membership> membership(UUID schoolId) {
		return memberships.stream()
				.filter(membership -> membership.schoolId().equals(schoolId))
				.findFirst();
	}

}
