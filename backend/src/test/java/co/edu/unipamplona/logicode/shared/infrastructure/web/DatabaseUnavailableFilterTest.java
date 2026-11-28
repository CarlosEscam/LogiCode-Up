package co.edu.unipamplona.logicode.shared.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.transaction.CannotCreateTransactionException;

/** Guía 14: con la base de datos caída, la lectura de la sesión responde 503 en Problem Details y no HTML 500. */
class DatabaseUnavailableFilterTest {

    final DatabaseUnavailableFilter filter = new DatabaseUnavailableFilter();

    @Test
    void sessionLookupWithoutDatabaseAnswersServiceUnavailable() throws Exception {
        MockHttpServletResponse response = run(new CannotCreateTransactionException("Could not open JPA EntityManager"));
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString()).contains("\"status\":503").contains("Intenta de nuevo");
    }

    @Test
    void aClosedConnectionInsideAnotherErrorAlsoCounts() throws Exception {
        RuntimeException error = new JpaSystemException(new RuntimeException("Unable to rollback",
                new SQLException("This connection has been closed.", "08003")));
        assertThat(run(new ServletException(error)).getStatus()).isEqualTo(503);
        // Lo que se vio en Docker: la BD se apagó a mitad de la lectura de la sesión y el rollback halló la conexión cerrada.
        assertThat(run(new JpaSystemException(new RuntimeException("Unable to rollback against JDBC Connection",
                new SQLException("Connection is closed")))).getStatus()).isEqualTo(503);
    }

    @Test
    void otherErrorsAreLeftAlone() {
        assertThatThrownBy(() -> run(new IllegalStateException("otra cosa"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> run(new JpaSystemException(new RuntimeException(new SQLException("duplicada", "23505")))))
                .isInstanceOf(JpaSystemException.class);
    }

    private MockHttpServletResponse run(Exception error) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            if (error instanceof ServletException servlet) {
                throw servlet;
            }
            throw (RuntimeException) error;
        };
        filter.doFilter(new MockHttpServletRequest("PUT", "/api/v1/courses/c1/ai-publication"), response, chain);
        return response;
    }
}
