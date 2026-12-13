package example.login.jwt.domain.usuario.dto;

import lombok.Data;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Data
public class UsuarioLoginDTO {
    @NotBlank
    @Email
    private String email;
    @NotBlank
    private String senha;
}
