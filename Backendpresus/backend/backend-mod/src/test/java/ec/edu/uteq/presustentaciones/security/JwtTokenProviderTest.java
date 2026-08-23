package ec.edu.uteq.presustentaciones.security;

import ec.edu.uteq.presustentaciones.security.jwt.JwtTokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias de JwtTokenProvider —
 * RNF Seguridad › Autenticidad: autenticación mediante token JWT válido.
 *
 * No requiere contexto de Spring: los valores de @Value se inyectan por reflexión.
 */
@DisplayName("JwtTokenProvider — Seguridad › Autenticidad")
class JwtTokenProviderTest {

    /** Clave de prueba de 64 bytes (HS256 exige al menos 32). No es la clave de producción. */
    private static final String SECRETO_PRUEBA =
            "clave-de-prueba-exclusiva-para-tests-unitarios-jwt-uteq-2026-0123456789";

    private static final String OTRO_SECRETO =
            "otra-clave-distinta-para-simular-firma-invalida-uteq-2026-9876543210";

    private static final long EXPIRACION_1_HORA = 3_600_000L;
    private static final String EMAIL = "ana.perez@uteq.edu.ec";

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", SECRETO_PRUEBA);
        ReflectionTestUtils.setField(provider, "jwtExpiration", EXPIRACION_1_HORA);
    }

    private Authentication autenticacion(String email) {
        UserDetails userDetails = new User(email, "irrelevante",
                List.of(new SimpleGrantedAuthority("ROLE_ESTUDIANTE")));
        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Generación
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Genera un token JWT con las tres secciones separadas por punto")
    void generaTokenConFormatoValido() {
        String token = provider.generateToken(autenticacion(EMAIL));

        assertNotNull(token);
        assertEquals(3, token.split("\\.").length, "Un JWT compacto tiene header.payload.signature");
    }

    @Test
    @DisplayName("El subject del token es el email del usuario autenticado")
    void subjectEsElEmail() {
        String token = provider.generateToken(autenticacion(EMAIL));

        assertEquals(EMAIL, provider.getUsernameFromToken(token));
    }

    @Test
    @DisplayName("El token incluye fecha de emisión y expiración coherentes")
    void tokenTieneFechasCoherentes() {
        Date antes = new Date(System.currentTimeMillis() - 1000);
        String token = provider.generateToken(autenticacion(EMAIL));

        SecretKey key = Keys.hmacShaKeyFor(SECRETO_PRUEBA.getBytes(StandardCharsets.UTF_8));
        var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();

        assertAll(
                () -> assertTrue(claims.getIssuedAt().after(antes)),
                () -> assertTrue(claims.getExpiration().after(claims.getIssuedAt())),
                () -> assertEquals(EXPIRACION_1_HORA,
                        claims.getExpiration().getTime() - claims.getIssuedAt().getTime())
        );
    }

    @Test
    @DisplayName("Tokens de usuarios distintos identifican a cada usuario")
    void tokensDistintosPorUsuario() {
        String tokenAna = provider.generateToken(autenticacion(EMAIL));
        String tokenLuis = provider.generateToken(autenticacion("luis.mora@uteq.edu.ec"));

        assertNotEquals(tokenAna, tokenLuis);
        assertEquals(EMAIL, provider.getUsernameFromToken(tokenAna));
        assertEquals("luis.mora@uteq.edu.ec", provider.getUsernameFromToken(tokenLuis));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Validación
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Valida como correcto un token recién generado")
    void validaTokenCorrecto() {
        String token = provider.generateToken(autenticacion(EMAIL));

        assertTrue(provider.validateToken(token));
    }

    @Test
    @DisplayName("Rechaza un token expirado")
    void rechazaTokenExpirado() {
        // Expiración negativa ⇒ el token nace ya vencido
        ReflectionTestUtils.setField(provider, "jwtExpiration", -60_000L);
        String tokenExpirado = provider.generateToken(autenticacion(EMAIL));

        assertFalse(provider.validateToken(tokenExpirado),
                "Un token vencido no debe considerarse válido");
    }

    @Test
    @DisplayName("Rechaza un token firmado con una clave distinta (firma inválida)")
    void rechazaFirmaInvalida() {
        SecretKey claveAjena = Keys.hmacShaKeyFor(OTRO_SECRETO.getBytes(StandardCharsets.UTF_8));
        String tokenAjeno = Jwts.builder()
                .subject(EMAIL)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRACION_1_HORA))
                .signWith(claveAjena)
                .compact();

        assertFalse(provider.validateToken(tokenAjeno),
                "Un token firmado con otra clave no debe considerarse válido");
    }

    @Test
    @DisplayName("Rechaza un token con la firma manipulada")
    void rechazaTokenManipulado() {
        String token = provider.generateToken(autenticacion(EMAIL));
        String manipulado = token.substring(0, token.length() - 4) + "AAAA";

        assertFalse(provider.validateToken(manipulado));
    }

    @Test
    @DisplayName("Rechaza cadenas que no son un JWT")
    void rechazaTokenMalformado() {
        assertAll(
                () -> assertFalse(provider.validateToken("no-es-un-token")),
                () -> assertFalse(provider.validateToken("")),
                () -> assertFalse(provider.validateToken("a.b.c"))
        );
    }

    @Test
    @DisplayName("Rechaza un token sin firma (algoritmo 'none')")
    void rechazaTokenSinFirma() {
        String sinFirma = Jwts.builder()
                .subject(EMAIL)
                .expiration(new Date(System.currentTimeMillis() + EXPIRACION_1_HORA))
                .compact();

        assertFalse(provider.validateToken(sinFirma));
    }

    @Test
    @DisplayName("Extraer el usuario de un token con firma inválida lanza excepción")
    void getUsernameFallaConFirmaInvalida() {
        SecretKey claveAjena = Keys.hmacShaKeyFor(OTRO_SECRETO.getBytes(StandardCharsets.UTF_8));
        String tokenAjeno = Jwts.builder()
                .subject(EMAIL)
                .expiration(new Date(System.currentTimeMillis() + EXPIRACION_1_HORA))
                .signWith(claveAjena)
                .compact();

        assertThrows(Exception.class, () -> provider.getUsernameFromToken(tokenAjeno));
    }
}
