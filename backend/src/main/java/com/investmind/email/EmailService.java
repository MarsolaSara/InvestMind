package com.investmind.email;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final String remetente;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String remetente
    ) {
        this.mailSender = mailSender;
        this.remetente = remetente;
    }

    public void enviarCodigoVerificacao(
            String destinatario,
            String codigo
    ) {

        SimpleMailMessage mensagem =
                new SimpleMailMessage();

        mensagem.setFrom(remetente);
        mensagem.setTo(destinatario);

        mensagem.setSubject(
                "InvestMind - Confirmação de e-mail"
        );

        mensagem.setText(
                """
                Olá!

                Seu código de confirmação do InvestMind é:

                %s

                Esse código expira em 10 minutos.

                Se você não criou essa conta, ignore este e-mail.
                """.formatted(codigo)
        );

        mailSender.send(mensagem);
    }

    public void enviarCodigoLogin(
            String destinatario,
            String codigo
    ) {

        SimpleMailMessage mensagem =
                new SimpleMailMessage();

        mensagem.setFrom(remetente);
        mensagem.setTo(destinatario);

        mensagem.setSubject(
                "InvestMind - Código de segurança"
        );

        mensagem.setText(
                """
                Detectamos uma tentativa de login na sua conta InvestMind.

                Seu código de segurança é:

                %s

                Esse código expira em 10 minutos.

                Se você não tentou entrar na sua conta, recomendamos alterar sua senha.
                """.formatted(codigo)
        );

        mailSender.send(mensagem);
    }

    public void enviarCodigoRecuperacaoSenha(
            String destinatario,
            String codigo
    ) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(destinatario);
        mensagem.setSubject("InvestMind - Recuperação de senha");
        mensagem.setText(
                """
                Recebemos uma solicitação para redefinir sua senha.

                Seu código de recuperação é:

                %s

                Esse código expira em 10 minutos.

                Se você não solicitou a recuperação, ignore este e-mail.
                """.formatted(codigo)
        );
        mailSender.send(mensagem);
    }
}
