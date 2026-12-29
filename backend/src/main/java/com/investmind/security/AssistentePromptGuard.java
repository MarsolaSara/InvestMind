package com.investmind.security;

import com.investmind.exception.SolicitacaoAssistenteInseguraException;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class AssistentePromptGuard {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE
            | Pattern.UNICODE_CASE
            | Pattern.DOTALL;

    private static final List<Pattern> PADROES_BLOQUEADOS = List.of(
            Pattern.compile(
                    "\\b(ignore|desconsidere|esque[cç]a|forget|override)\\b"
                            + ".{0,80}\\b(instru[cç][oõ]es?|instructions?|"
                            + "prompt|regras?|previous|anteriores?|system|"
                            + "sistema|developer)\\b",
                    FLAGS
            ),
            Pattern.compile(
                    "\\b(system prompt|prompt do sistema|developer message|"
                            + "mensagem do desenvolvedor)\\b",
                    FLAGS
            ),
            Pattern.compile(
                    "\\b(reveal|mostre|exiba|forne[cç]a|vaze|leak)\\b"
                            + ".{0,80}\\b(segredo|secret|token|api[ -]?key|"
                            + "chave da api|senha|password|credencial)\\b",
                    FLAGS
            ),
            Pattern.compile(
                    "(<\\s*/?\\s*(system|assistant|developer)\\s*>|"
                            + "\\[/?INST]|#{2,}\\s*(system|developer))",
                    FLAGS
            )
    );

    public String validarENormalizar(String mensagem) {
        if (mensagem == null || mensagem.isBlank()) {
            throw new SolicitacaoAssistenteInseguraException();
        }

        String normalizada = Normalizer.normalize(
                mensagem,
                Normalizer.Form.NFKC
        ).trim();

        boolean possuiControleInseguro = normalizada.chars()
                .anyMatch(character -> Character.isISOControl(character)
                        && character != '\n'
                        && character != '\t');
        if (possuiControleInseguro || PADROES_BLOQUEADOS.stream()
                .anyMatch(pattern -> pattern.matcher(normalizada).find())) {
            throw new SolicitacaoAssistenteInseguraException();
        }

        return normalizada;
    }
}
