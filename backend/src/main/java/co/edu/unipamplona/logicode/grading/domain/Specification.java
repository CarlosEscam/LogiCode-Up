package co.edu.unipamplona.logicode.grading.domain;

/**
 * Regla de negocio con nombre que dice si un candidato la cumple (Specification, guía 13 de Software III). Se combina
 * con {@link #and} y {@link #not} para armar reglas más grandes sin repetir condiciones.
 */
@FunctionalInterface
public interface Specification<T> {

    boolean isSatisfiedBy(T candidate);

    default Specification<T> and(Specification<T> other) {
        return candidate -> isSatisfiedBy(candidate) && other.isSatisfiedBy(candidate);
    }

    default Specification<T> not() {
        return candidate -> !isSatisfiedBy(candidate);
    }
}
