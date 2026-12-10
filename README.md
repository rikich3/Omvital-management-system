# OMS · OmVital Management System

Sistema de gestión para la clínica de fisioterapia **OmVital**, con tres sedes en Arequipa: Principal · Cercado, Hunter y Cerro Colorado.
Cubre caja diaria, venta de paquetes con cuotas, comisiones, gastos fijos, módulo clínico (pacientes, evaluaciones, agenda y sesiones), personal (turnos, asistencia biométrica, permisos, faltas y vacaciones) y reportes gerenciales.

Está construido según `some/ArtefactoEspecificacion.docx.pdf` (requisitos) y `some/Informe - Arquitectura Final Unificada a Medida v01.00.pdf` (arquitectura).

---

## Arquitectura

```
 Navegador (SPA React)  ──HTTPS──▶  Caddy (reverse-proxy)  ──/api──▶  clinical-monolith (Spring Boot 3, Java 21)
                                     └─ sirve la SPA                         │  JDBC
                                                                             ▼
 Biométricos ZKTeco ──HTTPS + X-Device-Key──▶ /api/personal/attendance   PostgreSQL 16 (una BD, 4 esquemas)
                                                                             ▲
                                                           backup (pg_dump diario, retención 14 días)
```

- **Monolito modular con arquitectura hexagonal.** Cada módulo tiene `api` (puerto público), `domain` (sin Spring), `application`, `infrastructure` y `presentation`.

  | Módulo | Esquema | Responsabilidad |
  |---|---|---|
  | `personal` | `personal` | sedes, roles, empleados, turnos, asistencia, incidencias, autenticación |
  | `clinico` | `clinico` | pacientes, evaluaciones, citas, sesiones, bloqueos de agenda |
  | `pagos` | `pagos` | caja, paquetes y cuotas, comisiones, gastos fijos |
  | `reportes` | `reportes` | reportes mensuales inmutables, estadísticas y consultas efímeras (solo lectura sobre vistas) |

- **Comunicación en proceso.** Las llamadas entre módulos usan `@Transactional` a través de los puertos `api`. Los efectos secundarios (feed de actividad, bloqueo de agenda) se resuelven con eventos de dominio `@Async` posteriores al commit.
- **Multi-sede por columna `sede_id`.** El JWT lleva el rol, los permisos y la `sede_id`. Solo los roles globales (gerencia) pueden consultar otra sede o todas a la vez.
- **Reglas verificadas con ArchUnit** (`ModuleBoundariesTest`):
  - un módulo solo usa el paquete `api` de otro;
  - el dominio no depende de Spring.
- **Sin pasarela de pago en línea.** Los cobros (efectivo, Yape, Plin, transferencia) se registran en caja.

### Reglas de negocio implementadas

| Regla | Dónde |
|---|---|
| IGV 18 %, descuento de S/ 25 solo si el paciente se evaluó el mismo día, abono inicial ≥ S/ 50 y ≤ total | `pagos/domain/PricingPolicy` |
| La deuda se calcula al vuelo (total − pagos); cobrar ≠ deber | `PackageSaleUseCase` |
| Cuotas vencidas bloquean las citas del paciente (job a las 5 am y al arrancar) | `OverdueDebtJob` |
| Las anulaciones son lógicas: nada financiero se borra | todas las entidades `status`/`active` |
| Los turnos no se cruzan; 45 min de margen entre sedes distintas | `personal/domain/ShiftPolicy` |
| Tolerancia de 10 min; la tardanza de practicantes va a una bolsa de horas compensable los sábados | `TardinessPolicy`, `AttendanceService` |
| Marcación biométrica idempotente (empleado + hora + sede) | índice único en `attendance_mark` |
| Un permiso o vacación aprobado bloquea la agenda clínica del terapeuta | evento `ExceptionApproved` → `ClinicalFacade` |
| `monthly_stats` es inmutable (`@Immutable` + trigger en BD) y solo se genera para meses cerrados | `V4__reportes.sql` |
| Estadísticas y consultas personalizadas son efímeras (en RAM, no se guardan) | `ReportUseCases` |

---

## Puesta en marcha

### Producción (un VPS con Docker)

```bash
cp .env.example .env
#  - POSTGRES_PASSWORD
#  - OMS_JWT_SECRET   →  openssl rand -base64 48
#  - OMS_DOMAIN       →  clinica.tudominio.pe   (Caddy obtiene el certificado HTTPS solo)
#  - OMS_ADMIN_PASSWORD (opcional; si se deja vacío se genera una y se muestra una vez en el log)
docker compose up -d --build
docker compose logs clinical-monolith | grep gerencia   # contraseña temporal, si se generó
```

Servicios: `db` (PostgreSQL 16), `clinical-monolith` (API, `restart: unless-stopped`), `reverse-proxy` (Caddy: SPA + `/api` + HTTPS) y `backup` (`pg_dump` diario a las 03:00 en `./backups`).

Restaurar un respaldo:

```bash
docker compose exec -T db pg_restore -U oms -d oms --clean < backups/oms-AAAAMMDD-HHMM.dump
```

### Demostración local con datos de ejemplo

Pon `OMS_SEED_DEMO=true` en `.env` antes del **primer** arranque. Se cargan 3 sedes, 12 colaboradores, unos 100 días de pacientes, ventas, cuotas, caja, comisiones, asistencia y la agenda de la semana. La clave de todos los usuarios es `omvital2026`.

| Usuario | Rol | Ve |
|---|---|---|
| `gerencia` | Gerente General | todo, en las tres sedes |
| `cajera.cercado` / `cajera.hunter` / `cajera.cerro` | Recepcionista / Cajera | caja, ventas, comisiones y pacientes de su sede |
| `fisio.lucia` | Fisioterapeuta | pacientes y agenda |
| `coordinacion` | Coordinación clínica | turnos, asistencia, incidencias y clínico |

### Desarrollo

```bash
# Base de datos
docker run -d --name oms-dev-db -e POSTGRES_DB=oms -e POSTGRES_USER=oms -e POSTGRES_PASSWORD=oms -p 55432:5432 postgres:16-alpine

# Backend (Java 21 + Maven)
cd backend
mvn package                      # compila y corre las pruebas (dominio + ArchUnit)
OMS_DB_URL=jdbc:postgresql://localhost:55432/oms PORT=8088 java -jar target/oms.jar

# Frontend (Node 20+)
cd frontend
npm install
OMS_API=http://localhost:8088 npm run dev      # http://localhost:5173
```

---

## Integración con biométricos ZKTeco

Cada equipo se identifica con su `X-Device-Key` (tabla `personal.biometric_device`). Las claves de demostración son `zk-cercado-demo-key`, `zk-hunter-demo-key` y `zk-cerro-demo-key`.

```bash
# Marcación en línea (la primera del día es entrada; la segunda, salida)
curl -X POST https://clinica.tudominio.pe/api/personal/attendance/biometric \
  -H 'X-Device-Key: zk-hunter-demo-key' -H 'Content-Type: application/json' \
  -d '{"employeeId": 4, "markedAt": "2026-12-03T07:42:00"}'

# Sincronización por lotes tras una caída de internet (idempotente: reenviar no duplica)
curl -X POST https://clinica.tudominio.pe/api/personal/attendance/sync-batch \
  -H 'X-Device-Key: zk-hunter-demo-key' -H 'Content-Type: application/json' \
  -d '{"marks": [{"employeeId": 4, "markedAt": "2026-12-03T07:42:00"},
                 {"employeeId": 4, "markedAt": "2026-12-03T13:35:00"}]}'
```

Respuestas: `200` (entrada, salida o duplicado), `409` (el día ya estaba cerrado), `404` (empleado desconocido), `401` (equipo no autorizado).

---

## Trazabilidad con la especificación

Las pantallas llevan atributos `data-igu="IGU-…"` y los mensajes del API devuelven el código de la especificación (por ejemplo, `IGU-PAG-0001-MSG-0001`). Así se puede ubicar cada interfaz y cada mensaje en el documento.

| Especificación | Pantalla (frontend) | API |
|---|---|---|
| EDU-0001 Caja diaria (IGU-PAG-0001…0004) | `pages/Cash.tsx` | `/api/payments/cash` |
| EDU-0002 Paquetes y cuotas | `pages/Sales.tsx` | `/api/payments/package-sales`, `/api/payments/installments` |
| EDU-0005 Comisiones (IGU-PAG-0005…0009) | `pages/Commissions.tsx` | `/api/payments/commissions`, `/api/payments/referrers` |
| EDU-0021 Gastos fijos (IGU-PAG-0010…0014) | `pages/FixedExpenses.tsx` | `/api/payments/fixed-expenses` |
| Módulo clínico | `pages/Patients.tsx`, `pages/Agenda.tsx` | `/api/clinical/**` |
| EDU-0006 Sedes y roles | `pages/Settings.tsx` | `/api/personal/branches`, `/api/personal/roles` |
| EDU-0007 Personal | `pages/Employees.tsx` | `/api/personal/employees` |
| EDU-0008 Turnos | `pages/Shifts.tsx` | `/api/personal/shifts` |
| EDU-0009/0010 Asistencia | `pages/Attendance.tsx` | `/api/personal/attendance` |
| EDU-0011…0013 Permisos, faltas, vacaciones | `pages/Incidents.tsx` | `/api/personal/exceptions?kind=` |
| EDU-0014/0015 Reportes mensuales | `pages/MonthlyReports.tsx` | `/api/reports/monthly` |
| EDU-0016/0017 Estadísticas | `pages/Statistics.tsx` | `/api/reports/analytics` |
| EDU-0018/0019 Consulta personalizada | `pages/CustomReport.tsx` | `/api/reports/custom` |
| IGU-LOG-0001 Inicio de sesión | `pages/Login.tsx` | `/api/auth/login` |
