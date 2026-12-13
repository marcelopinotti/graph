package com.example.demo.service;

import com.example.demo.dto.UsuarioRequest;
import com.example.demo.dto.UsuarioResponse;
import com.example.demo.model.Usuario;
import com.example.demo.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.util.List;


@Service
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }



    public UsuarioResponse save(UsuarioRequest usuario) {

        Usuario usuarioEntity = new Usuario();
        usuarioEntity.setNome(usuario.nome());
        usuarioEntity.setEmail(usuario.email());
        Usuario savedUsuario = usuarioRepository.save(usuarioEntity);
        return new UsuarioResponse(savedUsuario.getId(), savedUsuario.getNome(), savedUsuario.getEmail());
    }

    public List<UsuarioResponse> findAll(UsuarioRequest usuario) {
        return usuarioRepository.findAll(usuario).stream()
                .map(u -> new UsuarioResponse(u.getId(), u.getNome(), u.getEmail()))
                .toList();
    }

}
