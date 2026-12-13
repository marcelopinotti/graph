package com.example.demo.controller;


import com.example.demo.dto.UsuarioRequest;
import com.example.demo.dto.UsuarioResponse;
import com.example.demo.model.Usuario;
import com.example.demo.service.UsuarioService;
import org.springframework.beans.BeanUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }


    @PostMapping("/salvar")
    public ResponseEntity<UsuarioResponse> save(@RequestBody UsuarioRequest usuario) {
        return ResponseEntity.ok(usuarioService.save(usuario));
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<UsuarioResponse>> findByNome(@RequestBody UsuarioRequest nome) {
        return ResponseEntity.ok(usuarioService.findAll(nome));
    }

}