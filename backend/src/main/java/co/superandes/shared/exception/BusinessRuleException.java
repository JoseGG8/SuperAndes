package co.superandes.shared.exception;

/**
 * Se lanza cuando una operación incumple una regla de negocio o transición válida (HTTP 400).
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
