# Guion: OMS – OmVital Management System
*Arquitectura Final Unificada a Medida (v01.00), unos 5–7 minutos*

---

### 1. Apertura (30 s)
"Buenos días. Presentamos **OMS, OmVital Management System**, una plataforma clínica y administrativa hecha a medida para una clínica de fisioterapia y rehabilitación de Arequipa. La clínica atiende en **tres sedes**: Principal (Cercado), Hunter y Cerro Colorado."

### 2. El problema y la decisión clave (45 s)
"La primera propuesta separaba el sistema en varias piezas: un sistema clínico aparte (InnovaByte), microservicios de Personal, Pagos y Reportes, bases de datos independientes y un broker de mensajería.
Revisamos tres cosas: el **presupuesto**, el **volumen real de transacciones** y la necesidad de que la ventanilla vea los datos **actualizados al instante**. Con eso decidimos unificar todo en un **Monolito Modular con Clean Architecture**."

### 3. Metodología (30 s)
"Trabajamos con cuatro pilares:
1. **Diseño guiado por atributos de calidad**, con trazabilidad a las educciones EDU-0001 a EDU-0022 y a los requisitos no funcionales RNF-0001 a RNF-0015.
2. **Decisiones documentadas en ADR** con formato MADR.
3. **Modelo C4**, complementado con diagramas ERD y de secuencia.
4. **Arquitectura hexagonal (puertos y adaptadores)** dentro de cada módulo."

### 4. Las 5 decisiones arquitectónicas (1 min)
- **ADR-0001 – Monolito Modular:** un solo artefacto en Java 21 y Spring Boot 3, dentro de un monorepo y con fronteras estrictas entre módulos.
- **ADR-0002 – PostgreSQL única:** una sola base de datos con cuatro esquemas (`personal`, `pagos`, `reportes`, `clinico`). Así hay transacciones ACID y un único respaldo con `pg_dump`.
- **ADR-0003 – Multi-sede por columna `sede_id`:** permite que los terapeutas roten entre sedes, que los pacientes sigan su tratamiento en cualquiera de ellas y que la gerencia vea consolidados al momento.
- **ADR-0004 – Comunicación in-process:** no hay RabbitMQ. Las operaciones que deben ser consistentes al instante usan `@Transactional`, y los efectos secundarios usan `ApplicationEventPublisher` con `@Async`.
- **ADR-0005 – Sin pasarela online:** todos los cobros son presenciales (efectivo, Yape/Plin o transferencia). Así no hay comisiones bancarias ni obligaciones PCI-DSS.

### 5. Vistas C4 (1 min)
- **C1, Contexto:** hay tres actores. El **Gerente General (ACT-0001)**, la **Cajera o Recepcionista (ACT-0002)** y el **Personal Clínico**. Los únicos sistemas externos son el **reloj biométrico ZKTeco** de cada sede y la **descarga local** de reportes en Excel o PDF.
- **C2, Contenedores:** una **SPA web** con autenticación JWT (rol y `sede_id`), un **proxy inverso Nginx/Caddy** con TLS 1.3, el **monolito** con sus cuatro módulos y **PostgreSQL**.
- **Despliegue:** todo corre con **Docker Compose en un único VPS autoalojado**. Se hace un `pg_dump` cifrado cada día a un almacenamiento externo. Cada reloj biométrico guarda hasta **100 000 marcas sin conexión**.

### 6. Módulo de Pagos (1 min)
"Este módulo gestiona la caja diaria, la venta de paquetes y cuotas, las comisiones y los gastos fijos. Sus reglas principales son:
- Se suma un **18 % de IGV**.
- Hay un **descuento de S/ 25** si el paciente se evaluó ese mismo día.
- El **abono inicial mínimo es de S/ 50**.
- Es **obligatorio** firmar el consentimiento informado.
- La deuda (`installment`) se registra por separado del cobro real (`installment_payment`).
- Nunca se borra nada físicamente: los registros se marcan como **ANULADO**.

Cuando se vende un paquete, en una sola transacción se registran la venta, la cuota, el movimiento de caja y, si corresponde, la comisión. Luego se **habilita al paciente** en el módulo clínico y se publica un evento para Reportes."

### 7. Módulo de Reportes (45 s)
"Solo puede usarlo el **Gerente General**. Este módulo **solo lee** los esquemas `pagos` y `clinico`, y **solo inserta** registros en `reportes.monthly_stats`; esa tabla es inmutable y admite un único reporte por año y mes.
Las consultas personalizadas y los gráficos de picos de producción se calculan **en memoria**, sin guardarse en la base de datos."

### 8. Módulo de Personal (45 s)
"Este módulo administra:
- Sedes, roles con JWT, empleados y especialidades.
- **Turnos que no pueden solaparse**, con un margen de 45 minutos entre sedes.
- Asistencia biométrica con **10 minutos de tolerancia** y una bolsa de horas para practicantes.
- Incidencias (permisos, faltas y vacaciones). Al aprobarse una, la agenda clínica del terapeuta se **bloquea en ese momento**.
- La sincronización offline es **idempotente**: usa como clave el empleado, la marca de tiempo y la sede, para no duplicar marcas."

### 9. Observaciones y cierre (45 s)
"Para proteger esta arquitectura durante la implementación, recomendamos:
- Usar **ArchUnit** en el pipeline de CI/CD para que ningún módulo se salte los puertos de otro.
- Aplicar siempre el filtro **`sede_id`** y crear índices compuestos `(sede_id, fecha)`.
- **Probar periódicamente la restauración** de los respaldos y usar roles de base de datos que obliguen a Reportes a operar solo en lectura.

En conclusión: el desacople y la mantenibilidad **no requieren microservicios**. OMS ofrece consistencia inmediata en ventanilla, rotación flexible del personal entre sedes y rentabilidad visible en tiempo real, a un costo de infraestructura que la clínica puede sostener. Gracias."
