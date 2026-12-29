package com.investmind.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mail.MailException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.LockedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import com.investmind.exception.QuestionarioIncompletoException;
import com.investmind.exception.PerguntaRespondidaMaisDeUmaVezException;

import java.time.DateTimeException;
import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            GlobalExceptionHandler.class
    );

    @ExceptionHandler(MailException.class)
    public ResponseEntity<ErroResponse> emailIndisponivel(
            MailException exception, HttpServletRequest request
    ) {
        LOGGER.atWarn()
                .addKeyValue("event", "email_delivery_unavailable")
                .addKeyValue("http.method", request.getMethod())
                .addKeyValue("url.path", request.getRequestURI())
                .addKeyValue("mail.exception", exception.getClass().getSimpleName())
                .log("Envio de e-mail não confirmado");
        return erro(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Serviço de e-mail indisponível",
                "Não foi possível confirmar o envio do código. Verifique seu e-mail e tente novamente mais tarde."
        );
    }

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

    @ExceptionHandler(NotificacaoNaoEncontradaException.class)
    public ResponseEntity<ErroResponse> notificacaoNaoEncontrada(
            NotificacaoNaoEncontradaException exception
    ) {
        return erro(
                HttpStatus.NOT_FOUND,
                "Notificação não encontrada",
                exception.getMessage()
        );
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

    @ExceptionHandler(ConsentimentoAssistenteObrigatorioException.class)
    public ResponseEntity<ErroResponse> consentimentoAssistenteObrigatorio(
            ConsentimentoAssistenteObrigatorioException exception
    ) {
        return erro(
                HttpStatus.FORBIDDEN,
                "Consentimento necessário",
                exception.getMessage()
        );
    }

    @ExceptionHandler(AssistenteIndisponivelException.class)
    public ResponseEntity<ErroResponse> assistenteIndisponivel(
            AssistenteIndisponivelException exception
    ) {
        return erro(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Assistente generativo indisponível",
                exception.getMessage()
        );
    }

    @ExceptionHandler(SolicitacaoAssistenteInseguraException.class)
    public ResponseEntity<ErroResponse> solicitacaoAssistenteInsegura(
            SolicitacaoAssistenteInseguraException exception
    ) {
        return erro(
                HttpStatus.BAD_REQUEST,
                "Pergunta não permitida",
                exception.getMessage()
        );
    }

    @ExceptionHandler(PerfilInvestidorNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> perfilInvestidorNaoEncontrado(
            PerfilInvestidorNaoEncontradoException exception
    ) {
        return erro(
                HttpStatus.NOT_FOUND,
                "Perfil de investidor não encontrado",
                exception.getMessage()
        );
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

    @ExceptionHandler(ContaFinanceiraComSaldoException.class)
    public ResponseEntity<ErroResponse> contaFinanceiraComSaldo(
            ContaFinanceiraComSaldoException exception
    ) {
        return erro(
                HttpStatus.CONFLICT,
                "Conta possui saldo",
                exception.getMessage()
        );
    }

    @ExceptionHandler({
            CategoriaIncompativelException.class,
            DataLancamentoInvalidaException.class,
            TipoLancamentoManualInvalidoException.class,
            PeriodoRecorrenciaInvalidoException.class,
            TipoRecorrenciaInvalidoException.class,
            DataPagamentoFaturaInvalidaException.class,
            DataMovimentacaoInvalidaException.class,
            ValorMovimentacaoInvalidoException.class,
            QuantidadePosicaoExcedidaException.class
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
            CompraCartaoInconsistenteException.class,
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
            InvestimentoComSaldoException.class,
            OperacaoIdempotenteInconsistenteException.class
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

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> validacaoInvalida(
            MethodArgumentNotValidException exception
    ) {
        String mensagem = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("Dados inválidos");
        return erro(
                HttpStatus.BAD_REQUEST,
                "Dados inválidos",
                mensagem
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> corpoInvalido(
            HttpMessageNotReadableException exception
    ) {
        return erro(
                HttpStatus.BAD_REQUEST,
                "Corpo da requisição inválido",
                "Verifique o formato e os valores enviados"
        );
    }

    @ExceptionHandler({
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            DateTimeException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<ErroResponse> parametroInvalido(Exception exception) {
        return erro(
                HttpStatus.BAD_REQUEST,
                "Parâmetro inválido",
                "Verifique os parâmetros informados"
        );
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErroResponse> credenciaisInvalidas(
            BadCredentialsException exception
    ) {
        return erro(
                HttpStatus.UNAUTHORIZED,
                "Credenciais inválidas",
                exception.getMessage()
        );
    }

    @ExceptionHandler({
            DisabledException.class,
            InsufficientAuthenticationException.class
    })
    public ResponseEntity<ErroResponse> autenticacaoNaoPermitida(
            RuntimeException exception
    ) {
        return erro(
                HttpStatus.FORBIDDEN,
                "Autenticação não permitida",
                exception.getMessage()
        );
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ErroResponse> tentativasExcedidas(
            LockedException exception
    ) {
        return erro(
                HttpStatus.TOO_MANY_REQUESTS,
                "Limite de tentativas excedido",
                exception.getMessage()
        );
    }

    @ExceptionHandler(SolicitacaoMuitoFrequenteException.class)
    public ResponseEntity<ErroResponse> solicitacaoMuitoFrequente(
            SolicitacaoMuitoFrequenteException exception
    ) {
        return erro(
                HttpStatus.TOO_MANY_REQUESTS,
                "Solicitação muito frequente",
                exception.getMessage()
        );
    }

    @ExceptionHandler(OperacaoIdentidadeInvalidaException.class)
    public ResponseEntity<ErroResponse> operacaoIdentidadeInvalida(
            OperacaoIdentidadeInvalidaException exception
    ) {
        return erro(
                HttpStatus.BAD_REQUEST,
                "Operação de identidade inválida",
                exception.getMessage()
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErroResponse> acessoNegado(
            AccessDeniedException exception
    ) {
        return erro(
                HttpStatus.FORBIDDEN,
                "Acesso negado",
                exception.getMessage()
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroResponse> conflitoDeIntegridade(
            DataIntegrityViolationException exception
    ) {
        return erro(
                HttpStatus.CONFLICT,
                "Conflito de dados",
                "A operação viola uma restrição de integridade"
        );
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ErroResponse> conflitoDeConcorrencia(
            ConcurrencyFailureException exception
    ) {
        return erro(
                HttpStatus.CONFLICT,
                "Conflito de concorrência",
                "Os dados foram alterados por outra operação; tente novamente"
        );
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErroResponse> recursoNaoEncontrado(
            NoResourceFoundException exception
    ) {
        return erro(
                HttpStatus.NOT_FOUND,
                "Recurso não encontrado",
                "A rota solicitada não existe"
        );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErroResponse> metodoNaoSuportado(
            HttpRequestMethodNotSupportedException exception
    ) {
        return erro(
                HttpStatus.METHOD_NOT_ALLOWED,
                "Método não permitido",
                "O método HTTP não é aceito para esta rota"
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResponse> erroInesperado(
            Exception exception,
            HttpServletRequest request
    ) {
        LOGGER.atError()
                .addKeyValue("event", "unhandled_api_error")
                .addKeyValue("http.method", request.getMethod())
                .addKeyValue("url.path", request.getRequestURI())
                .setCause(exception)
                .log("Erro inesperado ao processar requisição");
        return erro(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Erro interno",
                "Não foi possível concluir a operação"
        );
    }

    private ResponseEntity<ErroResponse> erro(
            HttpStatus status,
            String titulo,
            String mensagem
    ) {
        ErroResponse erro = new ErroResponse(
                LocalDateTime.now(),
                status.value(),
                titulo,
                mensagem
        );
        return ResponseEntity.status(status).body(erro);
    }
}
