package co.edu.unipamplona.logicode.shared.infrastructure.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientConnectionException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * La sesión vive en PostgreSQL y se lee en un filtro, antes de llegar a los controladores (guía 14 de Software III).
 * Con la base de datos caída ese fallo no pasaba por {@code GlobalExceptionHandler}: salía la página HTML de Tomcat
 * con 500 tras 60 s. Este filtro va antes del de la sesión y responde el mismo 503 en Problem Details.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
public class DatabaseUnavailableFilter extends OncePerRequestFilter {

    static final String BODY = "{\"type\":\"about:blank\",\"title\":\"Servicio no disponible\",\"status\":503,"
            + "\"detail\":\"La base de datos no responde. Intenta de nuevo en unos minutos.\"}";

    private static final Logger log = LoggerFactory.getLogger(DatabaseUnavailableFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } catch (RuntimeException | ServletException e) {
            if (!isDatabaseDown(e) || response.isCommitted()) {
                throw e;
            }
            log.warn("La base de datos no responde: {}", e.getMessage());
            response.resetBuffer();
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("application/problem+json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(BODY);
        }
    }

    /**
     * Sin conexión: la falla de Spring al abrirla, las excepciones JDBC de conexión, un SQLState de conexión (08) o de
     * servidor apagado (57P), o la conexión que Hikari ya cerró. Esta última llega cuando la base de datos se cae a mitad
     * de una transacción y el rollback la encuentra cerrada; Hikari no le pone SQLState.
     */
    static boolean isDatabaseDown(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof DataAccessResourceFailureException || t instanceof CannotCreateTransactionException
                    || t instanceof SQLTransientConnectionException || t instanceof SQLRecoverableException) {
                return true;
            }
            if (t instanceof SQLException sql) {
                String state = sql.getSQLState() == null ? "" : sql.getSQLState();
                if (state.startsWith("08") || state.startsWith("57P") || "Connection is closed".equals(sql.getMessage())) {
                    return true;
                }
            }
        }
        return false;
    }
}
