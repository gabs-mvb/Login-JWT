package example.login.jwt;

import example.login.jwt.service.usuario.configuration.security.jwt.JwtConfiguracao;
import example.login.jwt.service.usuario.configuration.security.jwt.JwtProperties;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtConfiguracaoTests {
    @Test
    void rejectsOtherAlgorithmsEvenWithTheCorrectKey() {
        var properties = new JwtProperties(Base64.getEncoder().encodeToString(new byte[64]),
                "issuer", "api", Duration.ofMinutes(15));
        var configuration = new JwtConfiguracao();
        var key = configuration.jwtSecretKey(properties);
        var encoder = configuration.jwtEncoder(key);
        var decoder = configuration.jwtDecoder(key, properties, Clock.systemUTC());
        var claims = JwtClaimsSet.builder().issuer("issuer").subject("1").audience(List.of("api"))
                .issuedAt(Instant.now().minusSeconds(1)).expiresAt(Instant.now().plusSeconds(60)).build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS384).build(), claims)).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsMissingWeakOrMalformedSecrets() {
        assertThatThrownBy(() -> new JwtProperties("", "issuer", "api", Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class);
        var configuration = new JwtConfiguracao();
        assertThatThrownBy(() -> configuration.jwtSecretKey(
                new JwtProperties("invalid-base64!", "issuer", "api", Duration.ofMinutes(15))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> configuration.jwtSecretKey(new JwtProperties(
                Base64.getEncoder().encodeToString(new byte[16]), "issuer", "api", Duration.ofMinutes(15))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidLifetime() {
        for (Duration ttl : new Duration[]{Duration.ZERO, Duration.ofSeconds(-1), Duration.ofMillis(1), Duration.ofHours(25)}) {
            assertThatThrownBy(() -> new JwtProperties("secret", "issuer", "api", ttl))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
