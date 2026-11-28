package co.superandes.shared.exception;

/**
 * Se lanza cuando existe conflicto de unicidad o estado incompatible (HTTP 409).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
