package example.login.jwt.controller.usuario;

import example.login.jwt.domain.usuario.dto.*;
import example.login.jwt.domain.usuario.mapper.UsuarioMapper;
import example.login.jwt.service.usuario.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/usuarios")

public class UsuarioController {

    private final UsuarioService usuarioService;


    @Autowired
    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<List<UsuarioDTO>> listarTodosUsuarios() {
        return ResponseEntity.ok(usuarioService.listarTodosOsUsuarios());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR') or principal.id == #id")
    public ResponseEntity<UsuarioDTO> listarUsuarioPorID(@PathVariable int id) {
        return ResponseEntity.ok(usuarioService.listarUsuarioPorId(id));
    }

    @PostMapping("/cadastro")
    public ResponseEntity<UsuarioDTO> cadastrarUsuario(@RequestBody UsuarioCriacaoDTO usuarioCriacao) {
        return ResponseEntity.status(201).body(usuarioService.cadastrarUsuario(usuarioCriacao));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR') or principal.id == #id")
    public ResponseEntity<UsuarioDTO> atualizarUsuario(@PathVariable int id, @RequestBody UsuarioCriacaoDTO usuario) {
        return ResponseEntity.status(200).body(usuarioService.atualizarUsuario(id, usuario));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR') or principal.id == #id")
    public ResponseEntity<Void> desativarUsuario(@PathVariable int id) {
        usuarioService.desativarUsuario(id);
        return ResponseEntity.status(204).build();
    }

    @PostMapping("/login")
    public ResponseEntity<UsuarioTokenDTO> login(@Valid @RequestBody UsuarioLoginDTO usuarioLoginDTO) {
        UsuarioTokenDTO usuarioTokenDTO = this.usuarioService.autenticar(usuarioLoginDTO);
        return ResponseEntity.ok(usuarioTokenDTO);
    }

    @PatchMapping("/senhas/{idUsuario}")
    @PreAuthorize("hasRole('ADMINISTRADOR') or principal.id == #idUsuario")
    public ResponseEntity<UsuarioDTO> atualizarSenhaUsuario(@PathVariable int idUsuario, @RequestBody UsuarioSenhaDTO usuarioSenhaDTO) {
        return ResponseEntity.ok(UsuarioMapper.toDTO(usuarioService.atualizarSenhaUsuario(idUsuario, usuarioSenhaDTO)));
    }

    @PutMapping("/permissionar/{idUsuario}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<UsuarioDTO> permissionarUsuarioAdministrador(@PathVariable int idUsuario, @RequestParam String permissao) {
        return ResponseEntity.ok(UsuarioMapper.toDTO(usuarioService.permissionarUsuario(idUsuario, permissao)));
    }


    @PutMapping("/ativar/{idUsuario}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Void> ativarUsuario(@PathVariable int idUsuario) {
        usuarioService.ativarUsuario(idUsuario);
        return ResponseEntity.status(204).build();
    }
}
