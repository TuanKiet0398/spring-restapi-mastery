package com.spring.springrestwithai.security;

import org.springframework.http.server.PathContainer;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.pattern.PathPatternParser;
import com.spring.springrestwithai.feature.permission.Permission;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.feature.role.Role;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Role-based access from the database: a request matching a permission (api_path pattern + method)
 * is allowed only if one of the caller's roles holds that permission. Requests matching no permission
 * only need authentication.
 */
@Component
public class PermissionAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    private final PermissionRepository permissionRepository;

    public PermissionAuthorizationManager(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    // ponytail: one DB query per protected request; add a short-lived cache if it shows up in profiling
    @Override
    @Transactional(readOnly = true)
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext context) {
        Authentication auth = authentication.get();
        // Anonymous tokens report isAuthenticated() == true, so they must be excluded explicitly.
        if (auth == null || !auth.isAuthenticated() || TRUST_RESOLVER.isAnonymous(auth)) {
            return new AuthorizationDecision(false);
        }
        String method = context.getRequest().getMethod();
        PathContainer path = PathContainer.parsePath(requestPath(context));
        List<Permission> matching = permissionRepository.findByMethodWithRoles(method).stream()
                .filter(permission -> PathPatternParser.defaultInstance.parse(permission.getApiPath()).matches(path))
                .toList();
        if (matching.isEmpty()) {
            return new AuthorizationDecision(true);
        }
        Set<String> callerRoles = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith(ROLE_PREFIX))
                .collect(Collectors.toSet());
        boolean granted = matching.stream()
                .flatMap(permission -> permission.getRoles().stream())
                .map(PermissionAuthorizationManager::authorityOf)
                .anyMatch(callerRoles::contains);
        return new AuthorizationDecision(granted);
    }

    private static String authorityOf(Role role) {
        return role.getName().startsWith(ROLE_PREFIX) ? role.getName() : ROLE_PREFIX + role.getName();
    }

    private static String requestPath(RequestAuthorizationContext context) {
        String uri = context.getRequest().getRequestURI();
        String contextPath = context.getRequest().getContextPath();
        return uri.substring(contextPath.length());
    }
}
