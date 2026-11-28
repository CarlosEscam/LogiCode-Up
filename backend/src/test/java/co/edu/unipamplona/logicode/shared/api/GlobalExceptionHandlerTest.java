package co.edu.unipamplona.logicode.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.logicode.shared.application.ApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.transaction.CannotCreateTransactionException;

/** Una dependencia caída responde 503 y no se confunde con una regla de negocio (422) ni con un error interno (500). */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void databaseWithoutConnectionIsServiceUnavailable() {
        ProblemDetail noTransaction = handler.handleDatabaseUnavailable(
                new CannotCreateTransactionException("Could not open JPA EntityManager for transaction"));
        assertThat(noTransaction.getStatus()).isEqualTo(503);
        assertThat(noTransaction.getTitle()).isEqualTo("Servicio no disponible");
        assertThat(noTransaction.getDetail()).contains("base de datos no responde");
        assertThat(handler.handleDatabaseUnavailable(new DataAccessResourceFailureException("sin conexión"))
                .getStatus()).isEqualTo(503);
    }

    @Test
    void storageWithoutConnectionIsServiceUnavailableAndBusinessRulesStayUnprocessable() {
        assertThat(handler.handleApplication(ApplicationException.unavailable("El almacenamiento no responde."))
                .getStatus()).isEqualTo(503);
        assertThat(handler.handleApplication(ApplicationException.businessRule("Regla")).getStatus()).isEqualTo(422);
    }
}
