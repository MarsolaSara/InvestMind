package com.investmind.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.investmind.exception.QuestionarioIncompletoException;
import com.investmind.exception.PerguntaRespondidaMaisDeUmaVezException;

import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UsuarioNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> usuarioNaoEncontrado(
            UsuarioNaoEncontradoException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Usuário não encontrado",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(EmailJaCadastradoException.class)
    public ResponseEntity<ErroResponse> emailJaCadastrado(
            EmailJaCadastradoException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Email já cadastrado",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(erro);
    }

    @ExceptionHandler(AlternativaNaoEncontradaException.class)
    public ResponseEntity<ErroResponse> alternativaNaoEncontrada(
            AlternativaNaoEncontradaException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Alternativa não encontrada",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(QuestionarioIncompletoException.class)
    public ResponseEntity<ErroResponse> questionarioIncompleto(
            QuestionarioIncompletoException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Questionário incompleto",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(erro);
    }

    @ExceptionHandler(
            PerguntaRespondidaMaisDeUmaVezException.class
    )
    public ResponseEntity<ErroResponse> perguntaDuplicada(
            PerguntaRespondidaMaisDeUmaVezException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Pergunta duplicada",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(erro);
    }

    @ExceptionHandler(RespostaQuestionarioInvalidaException.class)
    public ResponseEntity<ErroResponse> respostaQuestionarioInvalida(
            RespostaQuestionarioInvalidaException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Resposta de questionário inválida",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(erro);
    }

    @ExceptionHandler(InvestimentoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> investimentoNaoEncontrado(
            InvestimentoNaoEncontradoException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Investimento não encontrado",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(SaldoInsuficienteException.class)
    public ResponseEntity<ErroResponse> saldoInsuficiente(
            SaldoInsuficienteException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Saldo insuficiente",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(erro);
    }

    @ExceptionHandler(InvestimentoJaExisteException.class)
    public ResponseEntity<ErroResponse> investimentoJaExiste(
            InvestimentoJaExisteException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Investimento já existente",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(erro);
    }

    @ExceptionHandler(MetaFinanceiraNaoEncontradaException.class)
    public ResponseEntity<ErroResponse> metaNaoEncontrada(
            MetaFinanceiraNaoEncontradaException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Meta financeira não encontrada",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(LancamentoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> lancamentoNaoEncontrado(
            LancamentoNaoEncontradoException exception
    ) {

        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Lançamento não encontrado",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(
            TickerNaoEncontradoException.class
    )
    public ResponseEntity<ErroResponse>
    tickerNaoEncontrado(
            TickerNaoEncontradoException exception
    ) {

        ErroResponse erro =
                new ErroResponse(
                        LocalDateTime.now(),
                        HttpStatus.NOT_FOUND.value(),
                        "Ticker não encontrado",
                        exception.getMessage()
                );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(
            ServicoMercadoIndisponivelException.class
    )
    public ResponseEntity<ErroResponse>
    mercadoIndisponivel(
            ServicoMercadoIndisponivelException exception
    ) {

        ErroResponse erro =
                new ErroResponse(
                        LocalDateTime.now(),
                        HttpStatus.SERVICE_UNAVAILABLE.value(),
                        "Serviço de mercado indisponível",
                        exception.getMessage()
                );

        return ResponseEntity
                .status(
                        HttpStatus.SERVICE_UNAVAILABLE
                )
                .body(erro);
    }

    @ExceptionHandler(
            BrapiNaoAutorizadoException.class
    )
    public ResponseEntity<ErroResponse>
    brapiNaoAutorizada(
            BrapiNaoAutorizadoException exception
    ) {

        ErroResponse erro =
                new ErroResponse(
                        LocalDateTime.now(),
                        HttpStatus.BAD_GATEWAY.value(),
                        "Erro no serviço de mercado",
                        exception.getMessage()
                );

        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(erro);
    }

    @ExceptionHandler(ContaFinanceiraNaoEncontradaException.class)
    public ResponseEntity<ErroResponse> contaFinanceiraNaoEncontrada(
            ContaFinanceiraNaoEncontradaException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Conta financeira não encontrada",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(ContaFinanceiraJaExisteException.class)
    public ResponseEntity<ErroResponse> contaFinanceiraJaExiste(
            ContaFinanceiraJaExisteException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conta financeira já existente",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(erro);
    }

    @ExceptionHandler({
            CategoriaIncompativelException.class,
            DataLancamentoInvalidaException.class,
            TipoLancamentoManualInvalidoException.class,
            PeriodoRecorrenciaInvalidoException.class,
            TipoRecorrenciaInvalidoException.class,
            DataPagamentoFaturaInvalidaException.class,
            DataMovimentacaoInvalidaException.class,
            ValorMovimentacaoInvalidoException.class
    })
    public ResponseEntity<ErroResponse> regraFinanceiraInvalida(
            RuntimeException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Operação financeira inválida",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(erro);
    }

    @ExceptionHandler(TransferenciaNaoEncontradaException.class)
    public ResponseEntity<ErroResponse> transferenciaNaoEncontrada(
            TransferenciaNaoEncontradaException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Transferência não encontrada",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler(ContasTransferenciaIguaisException.class)
    public ResponseEntity<ErroResponse> contasTransferenciaIguais(
            ContasTransferenciaIguaisException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Transferência inválida",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(erro);
    }

    @ExceptionHandler(TransferenciaInconsistenteException.class)
    public ResponseEntity<ErroResponse> transferenciaInconsistente(
            TransferenciaInconsistenteException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Transferência inconsistente",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(erro);
    }

    @ExceptionHandler(RecorrenciaFinanceiraNaoEncontradaException.class)
    public ResponseEntity<ErroResponse> recorrenciaNaoEncontrada(
            RecorrenciaFinanceiraNaoEncontradaException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Recorrência financeira não encontrada",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(erro);
    }

    @ExceptionHandler({
            CartaoNaoEncontradoException.class,
            CompraCartaoNaoEncontradaException.class,
            FaturaCartaoNaoEncontradaException.class,
            PagamentoFaturaNaoEncontradoException.class
    })
    public ResponseEntity<ErroResponse> recursoCartaoNaoEncontrado(
            RuntimeException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Recurso de cartão não encontrado",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(erro);
    }

    @ExceptionHandler(CartaoJaExisteException.class)
    public ResponseEntity<ErroResponse> cartaoJaExiste(
            CartaoJaExisteException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Cartão já existente",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }

    @ExceptionHandler({
            LimiteCartaoInvalidoException.class,
            LimiteCartaoExcedidoException.class,
            ValorParcelasInvalidoException.class,
            FaturaJaPagaException.class,
            CompraComParcelaPagaException.class,
            FaturaSemSaldoException.class,
            PagamentoFaturaInconsistenteException.class,
            LancamentoGerenciadoNaoPodeSerExcluidoException.class
    })
    public ResponseEntity<ErroResponse> operacaoCartaoInvalida(
            RuntimeException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Operação de cartão inválida",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }

    @ExceptionHandler(ContaPagamentoFaturaObrigatoriaException.class)
    public ResponseEntity<ErroResponse> contaPagamentoObrigatoria(
            ContaPagamentoFaturaObrigatoriaException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Conta de pagamento obrigatória",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(erro);
    }

    @ExceptionHandler(OrcamentoMensalNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> orcamentoNaoEncontrado(
            OrcamentoMensalNaoEncontradoException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Orçamento mensal não encontrado",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(erro);
    }

    @ExceptionHandler(OrcamentoMensalJaExisteException.class)
    public ResponseEntity<ErroResponse> orcamentoJaExiste(
            OrcamentoMensalJaExisteException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Orçamento mensal já existente",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }

    @ExceptionHandler({
            MovimentacaoRetroativaNaoPermitidaException.class,
            InvestimentoComSaldoException.class
    })
    public ResponseEntity<ErroResponse> operacaoInvestimentoInvalida(
            RuntimeException exception
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Operação de investimento inválida",
                exception.getMessage()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }
}
