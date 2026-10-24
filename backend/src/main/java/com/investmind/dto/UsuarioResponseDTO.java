package com.investmind.dto;

import com.investmind.enums.Role;

import java.time.LocalDateTime;

public class UsuarioResponseDTO {

    private Long id;
    private String nome;
    private String email;
    private Boolean ativo;
    private Role role;
    private LocalDateTime dataCadastro;

    public UsuarioResponseDTO() {
    }

    public UsuarioResponseDTO(
            Long id,
            String nome,
            String email,
            Boolean ativo,
            Role role,
            LocalDateTime dataCadastro
    ) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.ativo = ativo;
        this.role = role;
        this.dataCadastro = dataCadastro;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public Role getRole() {
        return role;
    }

    public LocalDateTime getDataCadastro() {
        return dataCadastro;
    }
}