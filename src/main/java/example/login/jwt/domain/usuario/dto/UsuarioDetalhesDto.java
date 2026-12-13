package example.login.jwt.domain.usuario.dto;

import example.login.jwt.domain.usuario.Usuario;
import example.login.jwt.utils.enums.StatusEnum;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class UsuarioDetalhesDto implements UserDetails {
    private final int id;
    private final String nome;
    private final String email;
    private final String senha;
    private final boolean ativo;
    private final List<GrantedAuthority> authorities;

    public UsuarioDetalhesDto(Usuario usuario) {
        this.id = usuario.getId();
        this.nome = usuario.getNome();
        this.email = usuario.getEmail();
        this.senha = usuario.getSenha();
        this.ativo = usuario.getStatusUsuario() == StatusEnum.ATIVO;
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getPermissao().name()));
    }

    public int getId() { return id; }
    public String getNome() { return nome; }
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }
    @Override
    public String getPassword() { return senha; }
    @Override
    public String getUsername() { return email; }
    @Override
    public boolean isAccountNonExpired() { return true; }
    @Override
    public boolean isAccountNonLocked() { return true; }
    @Override
    public boolean isCredentialsNonExpired() { return true; }
    @Override
    public boolean isEnabled() { return ativo; }
}
