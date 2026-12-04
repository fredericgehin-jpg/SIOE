package com.hellmetz.festival.security;

import com.hellmetz.festival.model.Role;
import com.hellmetz.festival.model.Utilisateur;
import com.hellmetz.festival.repository.UtilisateurRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class VerificationCompteActifFilter extends OncePerRequestFilter {

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UtilisateurDetails details) {
            Long userId = details.getUtilisateur().getId();
            Utilisateur enBase = utilisateurRepository.findById(userId).orElse(null);

            if (enBase == null || !Boolean.TRUE.equals(enBase.getActif())) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
                response.sendRedirect(request.getContextPath() + "/login?expired");
                return;
            }

            Set<Long> rolesEnSession = details.getUtilisateur().getRoles() == null ? Set.of() :
                    details.getUtilisateur().getRoles().stream().map(Role::getIdRole).collect(Collectors.toSet());

            Set<Long> rolesEnBase = enBase.getRoles() == null ? Set.of() :
                    enBase.getRoles().stream().map(Role::getIdRole).collect(Collectors.toSet());

            if (!rolesEnSession.equals(rolesEnBase)) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
                response.sendRedirect(request.getContextPath() + "/login?roleChanged");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}