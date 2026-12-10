package pe.omvital.oms.shared.web;

/** Respuesta estándar con código de mensaje trazable (MSG-xxx de la especificación). */
public record ApiMessage(String code, String message, Object data) {
    public static ApiMessage of(String code, String message) { return new ApiMessage(code, message, null); }
    public static ApiMessage of(String code, String message, Object data) { return new ApiMessage(code, message, data); }
}
