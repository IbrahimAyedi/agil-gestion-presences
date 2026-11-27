package com.agil.presences.common.security;

import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Synchronise la session HTTP avec l'état réel du compte en base à chaque requête :
 * <ul>
 *   <li>si le compte a été supprimé ou désactivé, la session est invalidée immédiatement (HTTP 401) ;</li>
 *   <li>si le rôle a changé, le principal et les autorités sont mis à jour sans conserver de droits obsolètes.</li>
 * </ul>
 */
@Component
public class ActiveUserSessionFilter extends OncePerRequestFilter {

    private final UserAccountRepository users;

    public ActiveUserSessionFilter(UserAccountRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AuthenticatedUser principal) {
            Optional<UserAccount> accountOpt = users.findById(principal.id());
            if (accountOpt.isEmpty() || !accountOpt.get().isActive()) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
            } else {
                UserAccount account = accountOpt.get();
                if (account.getRole() != principal.role()) {
                    AuthenticatedUser updated = new AuthenticatedUser(account.getId(), account.getRole());
                    UsernamePasswordAuthenticationToken refreshed = new UsernamePasswordAuthenticationToken(
                        updated, null, List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(refreshed);
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
