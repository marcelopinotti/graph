package com.example.demo.repository;

import com.example.demo.dto.UsuarioRequest;
import com.example.demo.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;


public interface UsuarioRepository extends JpaRepository<Usuario, Long> {


    @Query("SELECT u FROM Usuario u WHERE (:#{#usuario.nome} IS NULL OR u.nome = :#{#usuario.nome})")
    List<Usuario> findAll(UsuarioRequest usuario);
}

