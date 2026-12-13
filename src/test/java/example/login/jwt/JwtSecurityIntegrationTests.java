package example.login.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import example.login.jwt.domain.usuario.Usuario;
import example.login.jwt.domain.usuario.dto.UsuarioDetalhesDto;
import example.login.jwt.domain.usuario.repository.UsuarioRepository;
import example.login.jwt.service.usuario.configuration.security.jwt.GerenciadorTokenJwt;
import example.login.jwt.utils.enums.PermissaoEnum;
import example.login.jwt.utils.enums.StatusEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class JwtSecurityIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UsuarioRepository repository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired GerenciadorTokenJwt tokens;
    @Autowired JwtEncoder encoder;
    @Autowired JwtDecoder decoder;
    Usuario usuario;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        usuario = repository.save(Usuario.builder()
                .nome("Teste").sobrenome("JWT").email("teste@example.com")
                .senha(passwordEncoder.encode("senha-de-teste"))
                .cpf("12345678901").statusUsuario(StatusEnum.ATIVO)
                .permissao(PermissaoEnum.USUARIO).build());
    }

    String token() {
        var details = new UsuarioDetalhesDto(usuario);
        return tokens.generateToken(UsernamePasswordAuthenticationToken.authenticated(
                details, null, details.getAuthorities()));
    }

    String login(String email, String senha) throws Exception {
        return mapper.writeValueAsString(Map.of("email", email, "senha", senha));
    }

    @Test
    void loginEmitsTokenWithFifteenMinuteLifetimeAndAuthenticatesWithoutSession() throws Exception {
        var response = mvc.perform(post("/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login(usuario.getEmail(), "senha-de-teste")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString())
                .andReturn();
        assertThat(response.getRequest().getSession(false)).isNull();
        String jwt = mapper.readTree(response.getResponse().getContentAsString()).get("token").asText();
        Jwt decoded = decoder.decode(jwt);
        assertThat(decoded.getSubject()).isEqualTo(Integer.toString(usuario.getId()));
        assertThat(decoded.getClaimAsString("iss")).isEqualTo("login-jwt");
        assertThat(decoded.getAudience()).containsExactly("login-jwt-api");
        assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
        assertThat(decoded.getId()).isNotBlank();
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(usuario.getEmail()));
    }

    @Test
    void registrationIsPublicAndPasswordIsHashed() throws Exception {
        mvc.perform(post("/usuarios/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Novo","sobrenome":"Usuario","email":"novo@example.com",
                 "senha":"senha-nova","cpf":"12345678902","telefone":"11999999999"}
                """)).andExpect(status().isCreated());
        var created = repository.findByEmail("novo@example.com").orElseThrow();
        assertThat(passwordEncoder.matches("senha-nova", created.getSenha())).isTrue();
        assertThat(created.getPermissao()).isEqualTo(PermissaoEnum.USUARIO);
    }

    @Test
    void loginRejectsIncorrectPasswordUnknownUserAndInactiveAccount() throws Exception {
        mvc.perform(post("/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                .content(login(usuario.getEmail(), "errada"))).andExpect(status().isUnauthorized());
        mvc.perform(post("/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                .content(login("inexistente@example.com", "errada"))).andExpect(status().isUnauthorized());
        usuario.setStatusUsuario(StatusEnum.INATIVO);
        repository.save(usuario);
        mvc.perform(post("/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                .content(login(usuario.getEmail(), "senha-de-teste"))).andExpect(status().isUnauthorized());
    }

    @Test
    void emptyLoginIsBadRequest() throws Exception {
        mvc.perform(post("/usuarios/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingTokenIsUnauthorizedWithBearerChallenge() throws Exception {
        mvc.perform(get("/usuarios/" + usuario.getId())).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer", "Bearer ", "Bearer invalid", "Bearer a.b.c", "BearerX abc"})
    void malformedAuthorizationNeverBecomesServerError(String header) throws Exception {
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, header))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"expired", "issuer", "audience", "subject", "overflow", "expiration", "issuedAt", "future", "notBefore"})
    void rejectsSignedTokensWithInvalidClaims(String invalid) throws Exception {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("login-jwt")
                .subject(Integer.toString(usuario.getId())).audience(List.of("login-jwt-api"))
                .issuedAt(now.minusSeconds(120)).expiresAt(now.plusSeconds(600));
        switch (invalid) {
            case "expired" -> claims.expiresAt(now.minusSeconds(60));
            case "issuer" -> claims.issuer("outro-emissor");
            case "audience" -> claims.audience(List.of("outra-api"));
            case "subject" -> claims.subject("email@example.com");
            case "overflow" -> claims.subject("999999999999999999999999");
            case "expiration" -> claims.claims(values -> values.remove("exp"));
            case "issuedAt" -> claims.claims(values -> values.remove("iat"));
            case "future" -> claims.issuedAt(now.plusSeconds(300));
            case "notBefore" -> claims.notBefore(now.plusSeconds(300));
            default -> throw new IllegalArgumentException(invalid);
        }
        String jwt = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTamperedSignatureAndUnsignedToken() throws Exception {
        String valid = token();
        String[] parts = valid.split("\\.");
        String tampered = parts[0] + "." + parts[1] + "." + (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
        String unsigned = "eyJhbGciOiJub25lIn0." + parts[1] + ".";
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + unsigned))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deactivationAndDeletionInvalidateAccessOnNextRequest() throws Exception {
        String jwt = token();
        usuario.setStatusUsuario(StatusEnum.INATIVO);
        repository.save(usuario);
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isUnauthorized());
        repository.delete(usuario);
        mvc.perform(get("/usuarios/" + usuario.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCannotReadAnotherAccountOrElevatePermissions() throws Exception {
        String jwt = token();
        mvc.perform(get("/usuarios/" + (usuario.getId() + 1)).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mvc.perform(put("/usuarios/permissionar/" + usuario.getId()).param("permissao", "ADMINISTRADOR")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/usuarios/senhas/" + (usuario.getId() + 1))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"nova-senha\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorAccessUsesCurrentDatabasePermissions() throws Exception {
        usuario.setPermissao(PermissaoEnum.ADMINISTRADOR);
        repository.save(usuario);
        String jwt = token();
        mvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk());
        usuario.setPermissao(PermissaoEnum.USUARIO);
        repository.save(usuario);
        mvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());
    }
}
