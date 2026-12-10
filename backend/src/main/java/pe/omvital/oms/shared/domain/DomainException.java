package pe.omvital.oms.shared.domain;

/**
 * Error de negocio con código HTTP y código de mensaje trazable a la especificación (MSG / IGU).
 */
public class DomainException extends RuntimeException {
    private final int status;
    private final String code;

    public DomainException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static DomainException badRequest(String code, String message) { return new DomainException(400, code, message); }
    public static DomainException notFound(String code, String message) { return new DomainException(404, code, message); }
    public static DomainException conflict(String code, String message) { return new DomainException(409, code, message); }
    public static DomainException forbidden(String message) { return new DomainException(403, "AUTH-0403", message); }

    public int status() { return status; }
    public String code() { return code; }
}
