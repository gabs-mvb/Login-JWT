package example.login.jwt.service.usuario.configuration.security.jwt;

import example.login.jwt.domain.usuario.dto.UsuarioDetalhesDto;
import example.login.jwt.domain.usuario.repository.UsuarioRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

@Component
public class UsuarioJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final UsuarioRepository repository;

    public UsuarioJwtConverter(UsuarioRepository repository) {
        this.repository = repository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        int id;
        try {
            id = Integer.parseInt(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new InvalidBearerTokenException("Token inválido");
        }
        UsuarioDetalhesDto usuario = repository.findById(id).map(UsuarioDetalhesDto::new)
                .orElseThrow(() -> new InvalidBearerTokenException("Token inválido"));
        // Aplica desativação e mudanças de permissão na próxima requisição.
        if (!usuario.isEnabled()) {
            throw new InvalidBearerTokenException("Token inválido");
        }
        return UsernamePasswordAuthenticationToken.authenticated(usuario, null, usuario.getAuthorities());
    }
}
