package co.superandes.shared.exception;

/**
 * Se lanza cuando una entidad o recurso solicitado no existe (HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
