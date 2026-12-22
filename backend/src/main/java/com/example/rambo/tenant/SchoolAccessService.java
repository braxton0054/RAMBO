package com.example.rambo.tenant;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.example.rambo.auth.AuthPrincipal;
import com.example.rambo.shared.ApiException;

@Service
public class SchoolAccessService {

	public SchoolContext resolve(AuthPrincipal principal, String schoolHeader) {
		if (principal == null) {
			throw ApiException.unauthorized("Authentication required.");
		}
		UUID requested = null;
		if (schoolHeader != null && !schoolHeader.isBlank()) {
			try {
				requested = UUID.fromString(schoolHeader.trim());
			}
			catch (IllegalArgumentException ex) {
				throw ApiException.badRequest("INVALID_SCHOOL_ID", "The selected school ID is not valid.");
			}
		}

		AuthPrincipal.Membership membership;
		if (requested == null) {
			if (principal.memberships().isEmpty()) {
				throw ApiException.forbidden("NO_SCHOOL_ACCESS", "Your account is not linked to a school yet.");
			}
			if (principal.memberships().size() > 1) {
				throw ApiException.badRequest("SCHOOL_SELECTION_REQUIRED", "Choose a school to continue.");
			}
			membership = principal.memberships().getFirst();
		}
		else {
			membership = principal.membership(requested)
					.orElseThrow(() -> ApiException.forbidden("SCHOOL_ACCESS_DENIED",
							"You do not have access to that school."));
		}

		switch (membership.schoolStatus()) {
			case "PENDING" -> throw ApiException.forbidden("SCHOOL_PENDING",
					"This school registration is still awaiting approval.");
			case "SUSPENDED" -> throw ApiException.forbidden("SCHOOL_SUSPENDED",
					"This school account is suspended. Contact platform support.");
			case "ARCHIVED", "REJECTED" -> throw ApiException.forbidden("SCHOOL_UNAVAILABLE",
					"This school account is no longer active.");
			default -> {
			}
		}

		return new SchoolContext(
				membership.schoolId(),
				membership.schoolName(),
				membership.schoolSlug(),
				membership.schoolStatus(),
				membership.roleCode(),
				principal);
	}

	public record SchoolContext(UUID schoolId, String schoolName, String schoolSlug, String schoolStatus,
			String roleCode, AuthPrincipal principal) {

		public boolean hasAnyRole(String... roles) {
			for (String role : roles) {
				if (role.equals(roleCode)) {
					return true;
				}
			}
			return false;
		}
	}

}
