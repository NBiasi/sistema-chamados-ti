package br.gov.to.prefeitura.colinas.sistema_chamados_ti.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.XXssProtectionHeaderWriter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String TECNICO = "TECNICO";
    private static final String USER = "USER";
    private static final String VISITANTE = "VISITANTE";

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers
                .xssProtection(xss -> xss.headerValue(XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK))
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; script-src 'self'; frame-ancestors 'none';"))
                .frameOptions(frame -> frame.deny())
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
            )
            .authorizeHttpRequests(auth -> auth
                // ---------- Infra / público ----------
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/ws-chamados/**").permitAll() // Broadcast apenas do sinal "ATUALIZADO" (sem dados)
                .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/actuator/**").hasRole(ADMIN)

                // ---------- Autenticação (login, visitante, recuperar-senha) ----------
                .requestMatchers("/api/auth/**").permitAll()

                // ---------- Usuários ----------
                // Cadastro público: o backend força SEMPRE a role USER.
                .requestMatchers(HttpMethod.POST, "/api/usuarios/cadastrar").permitAll()
                // Criação de contas (USER/TECNICO/ADMIN) apenas por administradores.
                .requestMatchers(HttpMethod.POST, "/api/usuarios").hasRole(ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/usuarios/tecnicos", "/api/usuarios/comuns").hasRole(ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/usuarios/**").hasRole(ADMIN)
                .requestMatchers("/api/usuarios", "/api/usuarios/**").hasRole(ADMIN)

                // ---------- Secretarias e Locais (leitura pública, escrita ADMIN) ----------
                .requestMatchers(HttpMethod.GET, "/api/secretarias", "/api/secretarias/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/locais", "/api/locais/**").permitAll()
                .requestMatchers("/api/secretarias", "/api/secretarias/**").hasRole(ADMIN)
                .requestMatchers("/api/locais", "/api/locais/**").hasRole(ADMIN)

                // ---------- Chamados ----------
                // Portal do visitante (sem login)
                .requestMatchers(HttpMethod.POST, "/api/chamados/visitante").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/chamados/visitante/**").permitAll()

                // Fila pública sanitizada (LGPD)
                .requestMatchers(HttpMethod.GET, "/api/chamados/fila").hasAnyRole(VISITANTE, USER, TECNICO, ADMIN)

                // Chamados do próprio usuário logado
                .requestMatchers(HttpMethod.GET, "/api/chamados/meus").hasAnyRole(USER, TECNICO, ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/chamados").hasAnyRole(USER, TECNICO, ADMIN)

                // Visão completa (com dados pessoais): apenas equipe de TI
                .requestMatchers(HttpMethod.GET, "/api/chamados", "/api/chamados/historico-global").hasAnyRole(TECNICO, ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/chamados/usuario/**").hasAnyRole(TECNICO, ADMIN)

                // Fluxo de atendimento
                .requestMatchers(HttpMethod.PATCH,
                        "/api/chamados/*/atribuir/**",
                        "/api/chamados/*/desatribuir",
                        "/api/chamados/*/concluir").hasAnyRole(TECNICO, ADMIN)

                // Cancelar / avaliar (dono do chamado validado no ChamadoService)
                .requestMatchers(HttpMethod.PATCH, "/api/chamados/*/cancelar").hasAnyRole(USER, TECNICO, ADMIN)
                .requestMatchers(HttpMethod.PATCH, "/api/chamados/*/avaliar").hasAnyRole(USER, TECNICO, ADMIN)

                // Exclusão definitiva
                .requestMatchers(HttpMethod.DELETE, "/api/chamados/**").hasRole(ADMIN)

                // Qualquer outra rota de chamados não mapeada acima é negada
                .requestMatchers("/api/chamados", "/api/chamados/**").denyAll()

                // ---------- Dashboard gerencial ----------
                .requestMatchers("/api/dashboard/**").hasRole(ADMIN)

                // ---------- Notificações Web Push (exclusivo TECNICO) ----------
                .requestMatchers(HttpMethod.GET, "/api/notificacoes/vapid-public-key").hasRole(TECNICO)
                .requestMatchers(HttpMethod.POST, "/api/notificacoes/inscricoes").hasRole(TECNICO)
                .requestMatchers(HttpMethod.DELETE, "/api/notificacoes/inscricoes").hasAnyRole(TECNICO, ADMIN, USER)

                // ---------- Demais rotas (ex.: /api/lgpd/**) ----------
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
