package br.gov.to.prefeitura.colinas.sistema_chamados_ti.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@Service
public class JwtService {

    /** Tamanho mínimo do segredo HMAC-SHA256 (256 bits). */
    private static final int TAMANHO_MINIMO_SEGREDO = 32;

    /** Valores de exemplo/placeholder que nunca devem ser aceitos em produção. */
    private static final List<String> SEGREDOS_PROIBIDOS = List.of(
            "altere_", "gerar_chave", "dev-secret-nao-use", "changeme", "secret");

    @Value("${app.jwt.secret:}")
    private String secretKeyString;

    @Value("${app.jwt.expiration-visitor:14400000}") // 4 horas (14.400.000 ms)
    private long expirationVisitor;

    @Value("${app.jwt.expiration-user:43200000}") // 12 horas (43.200.000 ms)
    private long expirationUser;

    private SecretKey signKey;

    /**
     * Falha o startup caso APP_JWT_SECRET não esteja definido, seja curto
     * ou seja um valor de exemplo (evita rodar produção com segredo fraco).
     */
    @PostConstruct
    void validarConfiguracao() {
        if (secretKeyString == null || secretKeyString.isBlank()) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET não definido. Configure-o no .env (mínimo de " + TAMANHO_MINIMO_SEGREDO + " caracteres).");
        }
        String normalizado = secretKeyString.trim();
        if (normalizado.length() < TAMANHO_MINIMO_SEGREDO
                || normalizado.getBytes(StandardCharsets.UTF_8).length < TAMANHO_MINIMO_SEGREDO) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET muito curto. Use no mínimo " + TAMANHO_MINIMO_SEGREDO + " caracteres (ex.: openssl rand -base64 48).");
        }
        String minusculo = normalizado.toLowerCase(Locale.ROOT);
        for (String proibido : SEGREDOS_PROIBIDOS) {
            if (minusculo.startsWith(proibido) || (proibido.length() > 6 && minusculo.contains(proibido))) {
                throw new IllegalStateException(
                        "APP_JWT_SECRET contém um valor de exemplo. Gere um segredo aleatório (ex.: openssl rand -base64 48).");
            }
        }
        if (expirationUser <= 0 || expirationVisitor <= 0) {
            throw new IllegalStateException("Tempos de expiração do JWT devem ser positivos.");
        }
        this.signKey = Keys.hmacShaKeyFor(normalizado.getBytes(StandardCharsets.UTF_8));
    }

    private SecretKey getSignKey() {
        return signKey;
    }

    /**
     * Gera o token para Visitantes com expiração exata de 4 horas.
     */
    public String gerarTokenVisitante(String identificadorVisitante) {
        Date agora = new Date();
        Date dataExpiracao = new Date(agora.getTime() + expirationVisitor);

        return Jwts.builder()
                .subject(identificadorVisitante)
                .claim("role", "VISITANTE")
                .claim("tipo", "VISITANTE")
                .issuedAt(agora)
                .expiration(dataExpiracao)
                .signWith(getSignKey())
                .compact();
    }

    /**
     * Gera o token para Usuários Logados (USER, TECNICO, ADMIN).
     * Validade configurável via APP_JWT_EXPIRATION_USER (padrão: 12 horas).
     */
    public String gerarTokenUsuario(String email, String role) {
        Date agora = new Date();
        Date dataExpiracao = new Date(agora.getTime() + expirationUser);

        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .claim("tipo", "USUARIO")
                .issuedAt(agora)
                .expiration(dataExpiracao)
                .signWith(getSignKey())
                .compact();
    }

    public String extrairEmail(String token) {
        return obterClaims(token).getSubject();
    }

    public String extrairRole(String token) {
        return obterClaims(token).get("role", String.class);
    }

    public boolean validarToken(String token) {
        try {
            obterClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Claims obterClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
