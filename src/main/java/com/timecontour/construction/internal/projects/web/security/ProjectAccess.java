package com.timecontour.construction.internal.projects.web.security;

import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.UUID;

@Component("projectAccess")
@RequiredArgsConstructor
public class ProjectAccess {
    private final ProjectMemberStore memberRepository;

    public boolean canRead(UUID projectId, Authentication authentication) {
        if (isAdmin(authentication)) {
            return true;
        }
        UUID userId = userId(authentication);
        return userId != null && memberRepository.existsByProjectIdAndUserId(projectId, userId);
    }

    public boolean hasAnyRole(UUID projectId, Authentication authentication, String... roles) {
        if (isAdmin(authentication)) {
            return true;
        }
        UUID userId = userId(authentication);
        if (userId == null) {
            return false;
        }
        return memberRepository.findRoleByProjectIdAndUserId(projectId, userId)
                .map(role -> Arrays.stream(roles).anyMatch(roleName -> role.name().equals(roleName)))
                .orElse(false);
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private static UUID userId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof UUID id ? id : null;
    }
}
