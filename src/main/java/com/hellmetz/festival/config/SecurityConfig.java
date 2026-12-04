package com.hellmetz.festival.config;

import com.hellmetz.festival.security.VerificationCompteActifFilter;
import com.hellmetz.festival.service.UtilisateurDetailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    @Lazy
    private UtilisateurDetailService utilisateurDetailService;

    @Autowired
    private VerificationCompteActifFilter verificationCompteActifFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {


        http
                // AJOUT : autorise l'affichage du PDF dans l'iframe (même domaine)
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .authorizeHttpRequests(auth -> auth
                        // Ressources publiques : CSS, JS, images, logo de base
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/assets/**").permitAll()
                        // nimporte qui peut se login
                        .requestMatchers("/login").permitAll()


                        // Plans techniques des scènes : réservés aux rôles habilités
                        .requestMatchers("/scenes/uploads/**", "/documents/plan/**").hasAnyRole("ADMIN", "ORGANISATEUR")


                        // seuls l'admin et l'organisateur ont accès à la page de paramètres
                        .requestMatchers("/parametres/liste").hasAnyRole("ADMIN", "ORGANISATEUR")
                        .requestMatchers(HttpMethod.POST, "/parametres").hasAnyRole("ADMIN", "ORGANISATEUR")
                        // Logo lu depuis la BDD : visible par tous
                        .requestMatchers("/parametres/logo", "/parametres/uploads/**").permitAll()

                        // suppression
                        .requestMatchers("/*/delete/**").hasRole("ADMIN")

                        // édition et ajout
                        .requestMatchers("/*/ajouter").hasAnyRole("ADMIN", "ORGANISATEUR")
                        .requestMatchers(HttpMethod.POST, "/*/edit").hasAnyRole("ADMIN", "ORGANISATEUR")

                        // endpoints internes du back-office (AJAX) : création de rôles réservée à l'admin
                        .requestMatchers(HttpMethod.POST, "/interne/roles").hasRole("ADMIN")

                        // endpoints internes du dashboard : mêmes règles que l'écran (utilisateur connecté)
                        .requestMatchers("/interne/dashboard/**").authenticated()

                        // accès au back office réservé aux admins
                        .requestMatchers("/festival/**").hasRole("ADMIN")
                        // reste des ressources : utilisateur authentifié
                        .requestMatchers("/profil/**", "/uploads/**").authenticated()

                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/dashboard", true)
                        .permitAll()
                )
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll());

        http.sessionManagement(session -> session
                .maximumSessions(-1)
                .sessionRegistry(sessionRegistry())
                .expiredUrl("/login?expired")

        )
.addFilterAfter(verificationCompteActifFilter, org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private SessionRegistry sessionRegistry() {
        return null;
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider chargerUtilisateur() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(utilisateurDetailService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }
}