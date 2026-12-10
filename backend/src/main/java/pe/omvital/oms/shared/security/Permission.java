package pe.omvital.oms.shared.security;

/**
 * Los 10 permisos asignables a un rol (IGU-PER-0001-CHK-0001 al 0010).
 */
public enum Permission {
    CAJA("Caja diaria: ingresos, egresos y arqueo"),
    VENTAS("Venta de paquetes y cobro de cuotas"),
    COMISIONES("Comisiones de promotores y médicos"),
    GASTOS_FIJOS("Egresos fijos mensuales (confidencial)"),
    REPORTES("Reportes y estadísticas gerenciales"),
    EMPLEADOS("Fichas de personal"),
    TURNOS("Turnos y asistencia"),
    INCIDENCIAS("Permisos, faltas y vacaciones"),
    CONFIGURACION("Sedes y roles"),
    CLINICO("Pacientes, evaluaciones y citas");

    private final String label;
    Permission(String label) { this.label = label; }
    public String label() { return label; }
}
