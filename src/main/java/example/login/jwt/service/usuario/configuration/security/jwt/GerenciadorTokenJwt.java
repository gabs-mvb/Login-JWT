package example.login.jwt.service.usuario.configuration.security.jwt;

import example.login.jwt.domain.usuario.dto.UsuarioDetalhesDto;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class GerenciadorTokenJwt {
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public GerenciadorTokenJwt(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public String generateToken(Authentication authentication) {
        UsuarioDetalhesDto usuario = (UsuarioDetalhesDto) authentication.getPrincipal();
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(Integer.toString(usuario.getId()))
                .audience(List.of(properties.audience()))
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plus(properties.ttl()))
                .id(UUID.randomUUID().toString())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
