package com.investmind.security;

import com.investmind.exception.OperacaoIdentidadeInvalidaException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class PoliticaSenha {

    public void validar(String senha, String confirmacao) {
        if (senha == null || senha.length() < 8 || senha.length() > 64) {
            throw new OperacaoIdentidadeInvalidaException(
                    "A senha deve possuir entre 8 e 64 caracteres"
            );
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new OperacaoIdentidadeInvalidaException(
                    "A senha excede o tamanho máximo permitido"
            );
        }
        if (!senha.equals(confirmacao)) {
            throw new OperacaoIdentidadeInvalidaException(
                    "A confirmação da senha não corresponde à nova senha"
            );
        }
    }

    public void validarCadastro(String senha) {
        validar(senha, senha);
    }
}
