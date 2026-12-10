package pe.omvital.oms.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.shared.domain.Clock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

/**
 * Carga datos de demostración (solo si la BD está vacía y OMS_SEED_DEMO=true): las tres sedes de Arequipa,
 * personal, pacientes y ~100 días de movimientos para que los tableros tengan vida desde el primer arranque.
 * Usa SQL directo para no acoplarse a las clases internas de ningún módulo.
 */
@Component
@Order(0)
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final boolean enabled;
    private final Random rnd = new Random(2026);

    public DemoDataSeeder(JdbcTemplate db, PasswordEncoder encoder, @Value("${oms.seed-demo}") boolean enabled) {
        this.db = db;
        this.encoder = encoder;
        this.enabled = enabled;
    }

    private long id(String sql, Object... args) { return db.queryForObject(sql + " RETURNING id", Long.class, args); }
    private static BigDecimal m(double v) { return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP); }
    private <T> T pick(List<T> l) { return l.get(rnd.nextInt(l.size())); }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Integer branches = db.queryForObject("SELECT COUNT(*) FROM personal.branch", Integer.class);
        if (branches != null && branches > 0) return;
        if (!enabled) { seedMinimal(); return; }
        log.info("Sembrando datos de demostración de OmVital…");
        LocalDate today = Clock.today();

        // ---------------- Sedes
        long cercado = id("INSERT INTO personal.branch(name,address,hours_of_operation) VALUES (?,?,?)", "Principal · Cercado", "Calle Mercaderes 312, Cercado", "Lun–Sáb 7:00–21:00");
        long hunter = id("INSERT INTO personal.branch(name,address,hours_of_operation) VALUES (?,?,?)", "Hunter", "Av. Viña del Mar 105, J. L. Bustamante y Rivero", "Lun–Sáb 8:00–20:00");
        long cerro = id("INSERT INTO personal.branch(name,address,hours_of_operation) VALUES (?,?,?)", "Cerro Colorado", "Av. Aviación 602, Cerro Colorado", "Lun–Sáb 8:00–20:00");
        List<Long> sedes = List.of(cercado, hunter, cerro);

        // ---------------- Roles
        long rGer = id("INSERT INTO personal.role(name,permissions,all_branches,system_role) VALUES (?,?,true,true)", "Gerente General",
                "CAJA,CLINICO,COMISIONES,CONFIGURACION,EMPLEADOS,GASTOS_FIJOS,INCIDENCIAS,REPORTES,TURNOS,VENTAS");
        long rCaj = id("INSERT INTO personal.role(name,permissions,all_branches,system_role) VALUES (?,?,false,true)", "Recepcionista / Cajera", "CAJA,CLINICO,COMISIONES,VENTAS");
        long rFis = id("INSERT INTO personal.role(name,permissions,all_branches,system_role) VALUES (?,?,false,false)", "Fisioterapeuta", "CLINICO");
        long rCoo = id("INSERT INTO personal.role(name,permissions,all_branches,system_role) VALUES (?,?,true,false)", "Coordinación clínica", "CLINICO,INCIDENCIAS,TURNOS");

        List<Long> specs = new ArrayList<>();
        for (String s : List.of("Traumatología", "Neurológica", "Deportiva", "Pediátrica", "Geriátrica", "Suelo pélvico"))
            specs.add(id("INSERT INTO personal.specialization(name) VALUES (?)", s));

        // ---------------- Personal
        record Emp(long id, String type, long branch, String first) {}
        List<Emp> emps = new ArrayList<>();
        Object[][] people = {
                {"40112233", "Rosa María", "Huamán Quispe", "ADMINISTRATIVO", "PLANILLA", rGer, cercado},
                {"45678901", "Milagros", "Condori Apaza", "RECEPCIONISTA", "PLANILLA", rCaj, cercado},
                {"46789012", "Karina", "Mamani Ccama", "RECEPCIONISTA", "PLANILLA", rCaj, hunter},
                {"47890123", "Yesenia", "Pari Choque", "RECEPCIONISTA", "PLANILLA", rCaj, cerro},
                {"42345678", "Lucía", "Zegarra Paredes", "FISIOTERAPEUTA", "PLANILLA", rFis, cercado},
                {"43456789", "Diego", "Valdivia Linares", "FISIOTERAPEUTA", "RECIBO_HONORARIOS", rFis, cercado},
                {"44567890", "Andrea", "Chávez Núñez", "FISIOTERAPEUTA", "PLANILLA", rFis, hunter},
                {"41234567", "Renzo", "Salas Benavente", "COORDINADOR", "PLANILLA", rCoo, hunter},
                {"48901234", "Pamela", "Flores Ticona", "TECNICO", "RECIBO_HONORARIOS", rFis, cerro},
                {"49012345", "Jhonatan", "Quispe Arratea", "FISIOTERAPEUTA", "PLANILLA", rFis, cerro},
                {"70123456", "Alexandra", "Cari Lipe", "PRACTICANTE", "PRACTICAS", rFis, cercado},
                {"71234567", "Fernando", "Garambel Marín", "PRACTICANTE", "PRACTICAS", rFis, hunter},
        };
        for (Object[] p : people) {
            String phone = "9" + (10000000 + rnd.nextInt(89999999));
            String email = ((String) p[1]).split(" ")[0].toLowerCase().replace("í", "i").replace("á", "a") + "." + ((String) p[2]).split(" ")[0].toLowerCase().replace("á", "a").replace("ñ", "n").replace("í", "i") + "@omvital.pe";
            long eid = id("INSERT INTO personal.employee(id_number,first_name,last_name,phone,email,address,contract_type,employee_type,schedule_label,role_id,branch_id,satisfaction_level) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    p[0], p[1], p[2], phone, email, "Arequipa", p[4], p[3], rnd.nextBoolean() ? "MANANA" : "TARDE", p[5], p[6], 3.5f + rnd.nextFloat() * 1.5f);
            emps.add(new Emp(eid, (String) p[3], (Long) p[6], (String) p[1]));
            if (Set.of("FISIOTERAPEUTA", "TECNICO", "COORDINADOR").contains(p[3])) {
                db.update("INSERT INTO personal.employee_specialization VALUES (?,?)", eid, pick(specs));
            }
        }
        String pwd = encoder.encode("omvital2026");
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,employee_id,role_id,branch_id) VALUES ('gerencia',?, 'Rosa María Huamán', ?, ?, ?)", pwd, emps.get(0).id(), rGer, cercado);
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,employee_id,role_id,branch_id) VALUES ('cajera.cercado',?, 'Milagros Condori', ?, ?, ?)", pwd, emps.get(1).id(), rCaj, cercado);
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,employee_id,role_id,branch_id) VALUES ('cajera.hunter',?, 'Karina Mamani', ?, ?, ?)", pwd, emps.get(2).id(), rCaj, hunter);
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,employee_id,role_id,branch_id) VALUES ('cajera.cerro',?, 'Yesenia Pari', ?, ?, ?)", pwd, emps.get(3).id(), rCaj, cerro);
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,employee_id,role_id,branch_id) VALUES ('fisio.lucia',?, 'Lucía Zegarra', ?, ?, ?)", pwd, emps.get(4).id(), rFis, cercado);
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,employee_id,role_id,branch_id) VALUES ('coordinacion',?, 'Renzo Salas', ?, ?, ?)", pwd, emps.get(7).id(), rCoo, hunter);

        db.update("INSERT INTO personal.biometric_device(code,branch_id,api_key) VALUES ('DVC-0030',?,'zk-cercado-demo-key'),('DVC-0031',?,'zk-hunter-demo-key'),('DVC-0032',?,'zk-cerro-demo-key')", cercado, hunter, cerro);

        // ---------------- Turnos (Diego rota: mañana en Cercado, tarde en Hunter con margen)
        String week = "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY";
        Map<Long, LocalTime> starts = new HashMap<>();
        for (Emp e : emps) {
            boolean morning = rnd.nextBoolean();
            LocalTime s = morning ? LocalTime.of(7, 30) : LocalTime.of(13, 30);
            LocalTime f = morning ? LocalTime.of(13, 30) : LocalTime.of(20, 0);
            if (e.first().equals("Diego")) { s = LocalTime.of(8, 0); f = LocalTime.of(12, 30); }
            if (e.first().equals("Rosa María")) { s = LocalTime.of(9, 0); f = LocalTime.of(17, 0); }
            db.update("INSERT INTO personal.shift_assignment(employee_id,branch_id,days_of_week,start_time,end_time) VALUES (?,?,?,?,?)", e.id(), e.branch(), week, s, f);
            starts.put(e.id(), s);
            if (e.type().equals("PRACTICANTE"))
                db.update("INSERT INTO personal.shift_assignment(employee_id,branch_id,days_of_week,start_time,end_time) VALUES (?,?,'SATURDAY','08:00','12:00')", e.id(), e.branch());
        }
        Emp diego = emps.get(5);
        db.update("INSERT INTO personal.shift_assignment(employee_id,branch_id,days_of_week,start_time,end_time) VALUES (?,?,?,'13:30','18:00')", diego.id(), hunter, week);

        // ---------------- Asistencia últimos 21 días
        for (int d = 21; d >= 1; d--) {
            LocalDate day = today.minusDays(d);
            if (day.getDayOfWeek() == DayOfWeek.SUNDAY || day.getDayOfWeek() == DayOfWeek.SATURDAY) continue;
            for (Emp e : emps) {
                if (rnd.nextInt(30) == 0) continue; // alguna ausencia
                LocalTime st = starts.get(e.id());
                int late = rnd.nextInt(10) == 0 ? 12 + rnd.nextInt(20) : rnd.nextInt(9) - 5;
                LocalDateTime in = day.atTime(st).plusMinutes(late);
                LocalDateTime out = in.plusHours(5).plusMinutes(rnd.nextInt(60));
                int tard = late > 10 ? late : 0;
                db.update("INSERT INTO personal.attendance(employee_id,branch_id,work_date,clock_in,clock_out,tardiness_minutes,registration_method) VALUES (?,?,?,?,?,?,?)",
                        e.id(), e.branch(), day, Timestamp.valueOf(in), Timestamp.valueOf(out), tard, rnd.nextInt(12) == 0 ? "LOTE_OFFLINE" : "BIOMETRICO");
                db.update("INSERT INTO personal.attendance_mark(employee_id,branch_id,marked_at,source) VALUES (?,?,?,'BIOMETRICO'),(?,?,?,'BIOMETRICO')",
                        e.id(), e.branch(), Timestamp.valueOf(in), e.id(), e.branch(), Timestamp.valueOf(out));
                if (tard > 0 && e.type().equals("PRACTICANTE"))
                    db.update("INSERT INTO personal.hour_bank(employee_id,balance_minutes) VALUES (?,?) ON CONFLICT (employee_id) DO UPDATE SET balance_minutes = personal.hour_bank.balance_minutes + EXCLUDED.balance_minutes", e.id(), tard);
            }
        }

        // ---------------- Incidencias
        long vac = id("INSERT INTO personal.exception(employee_id,kind,reason,start_date,end_date,observations,approval_status) VALUES (?,?,?,?,?,?,?)",
                emps.get(6).id(), "VACACIONES", "Vacaciones programadas", today.plusDays(12), today.plusDays(26), "Viaje familiar a Cusco", "APROBADO");
        db.update("INSERT INTO clinico.therapist_block(therapist_id,source_ref,start_date,end_date,reason) VALUES (?,?,?,?, 'vacaciones')", emps.get(6).id(), "EXC-" + vac, today.plusDays(12), today.plusDays(26));
        db.update("INSERT INTO personal.exception(employee_id,kind,reason,start_date,end_date,committed_hours,observations,approval_status) VALUES (?,?,?,?,?,?,?,?)",
                emps.get(9).id(), "PERMISO", "Cita médica en EsSalud", today.plusDays(3), today.plusDays(3), 4, "Trae constancia", "PENDIENTE");
        db.update("INSERT INTO personal.exception(employee_id,kind,reason,start_date,end_date,committed_hours,observations,approval_status) VALUES (?,?,?,?,?,?,?,?)",
                emps.get(8).id(), "PERMISO", "Trámite en RENIEC", today.minusDays(9), today.minusDays(9), 3, null, "APROBADO");
        db.update("INSERT INTO personal.exception(employee_id,kind,reason,start_date,end_date,committed_hours,observations,approval_status) VALUES (?,?,?,?,?,?,?,?)",
                emps.get(11).id(), "FALTA", "Inasistencia sin aviso", today.minusDays(6), today.minusDays(6), 6, "Se conversó con el practicante", "APROBADO");

        // ---------------- Derivadores
        List<Long> refs = List.of(
                id("INSERT INTO pagos.referrer(name,type,payment_info,default_commission_amount) VALUES (?,?,?,?)", "Carlos Apaza (promotor)", "PROMOTOR", "Yape 958 214 331", m(25)),
                id("INSERT INTO pagos.referrer(name,type,payment_info,default_commission_amount) VALUES (?,?,?,?)", "Gladys Ccori (promotora)", "PROMOTOR", "Plin 974 551 020", m(25)),
                id("INSERT INTO pagos.referrer(name,type,payment_info,default_commission_amount) VALUES (?,?,?,?)", "Dr. Martín Delgado", "MEDICO", "CCI 003-215-001234567890-11", m(60)),
                id("INSERT INTO pagos.referrer(name,type,payment_info,default_commission_amount) VALUES (?,?,?,?)", "Dra. Silvia Rondón", "MEDICO", "CCI 002-215-009876543210-44", m(60)));

        // ---------------- Pacientes, evaluaciones, ventas, cuotas y caja
        String[] firsts = {"Juan", "María", "José", "Carmen", "Luis", "Rosa", "Pedro", "Ana", "Jorge", "Elena", "Víctor", "Sonia", "Julio", "Gloria", "Raúl", "Nancy", "César", "Patricia", "Hugo", "Teresa", "Walter", "Lourdes", "Edgar", "Beatriz", "Mario", "Norma", "Alberto", "Rocío", "Iván", "Flor"};
        String[] lasts = {"Quispe", "Mamani", "Huamán", "Condori", "Apaza", "Ccama", "Choque", "Flores", "Ticona", "Pari", "Vargas", "Linares", "Zúñiga", "Medina", "Cornejo", "Málaga", "Bedoya", "Rivera", "Llerena", "Pinto"};
        String[] dx = {"Lumbalgia mecánica", "Esguince de tobillo grado II", "Tendinitis del manguito rotador", "Gonartrosis bilateral", "Cervicalgia postural", "Post operatorio LCA", "Fascitis plantar", "Epicondilitis lateral", "Secuela de ACV", "Fractura de radio distal consolidada"};
        String[] packages = {"Paquete 10 sesiones", "Paquete 10 sesiones", "Paquete 15 sesiones", "Rehabilitación deportiva", "Paquete 5 sesiones", "Terapia neurológica 20 sesiones"};
        double[] prices = {600, 600, 850, 900, 320, 1400};
        Map<Long, List<Long>> clinicalBySede = new HashMap<>();
        for (Emp e : emps) if (Set.of("FISIOTERAPEUTA", "TECNICO", "COORDINADOR", "PRACTICANTE").contains(e.type()))
            clinicalBySede.computeIfAbsent(e.branch(), k -> new ArrayList<>()).add(e.id());
        String[] cashiers = {"cajera.cercado", "cajera.hunter", "cajera.cerro"};

        record Pt(long clinId, long payId, String name, long sede) {}
        List<Pt> patients = new ArrayList<>();
        Set<String> dnis = new HashSet<>();
        int dniSeq = 0;
        for (int d = 100; d >= 0; d--) {
            LocalDate day = today.minusDays(d);
            if (day.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            boolean busy = day.getDayOfWeek() == DayOfWeek.MONDAY || day.getDayOfWeek() == DayOfWeek.TUESDAY;
            for (int si = 0; si < 3; si++) {
                long sede = sedes.get(si);
                String by = cashiers[si];
                int evals = rnd.nextInt(busy ? 4 : 3) + (si == 0 ? 1 : 0);
                for (int k = 0; k < evals; k++) {
                    // Nuevo paciente evaluado
                    String dni;
                    do { dni = String.valueOf(70000000 + (dniSeq++ * 7919) % 29999999); } while (!dnis.add(dni));
                    String f = firsts[rnd.nextInt(firsts.length)], l = lasts[rnd.nextInt(lasts.length)] + " " + lasts[rnd.nextInt(lasts.length)];
                    LocalDateTime created = day.atTime(8 + rnd.nextInt(10), rnd.nextInt(60));
                    long clin = id("INSERT INTO clinico.paciente(dni,first_name,last_name,phone,birth_date,diagnosis,branch_id,created_at) VALUES (?,?,?,?,?,?,?,?)",
                            dni, f, l, "9" + (10000000 + rnd.nextInt(89999999)), LocalDate.of(1950 + rnd.nextInt(55), 1 + rnd.nextInt(12), 1 + rnd.nextInt(28)),
                            dx[rnd.nextInt(dx.length)], sede, Timestamp.valueOf(created));
                    long ther = pick(clinicalBySede.get(sede));
                    db.update("INSERT INTO clinico.cita_evaluacion(paciente_id,branch_id,therapist_id,eval_date,notes) VALUES (?,?,?,?,?)", clin, sede, ther, day, "Evaluación inicial: dolor EVA " + (4 + rnd.nextInt(5)) + "/10, limitación funcional moderada.");
                    db.update("INSERT INTO pagos.cash_transaction(sede_id,type,amount,payment_method,category,description,transaction_date,created_at,created_by) VALUES (?,'INFLOW',?,?,'EVALUACION',?,?,?,?)",
                            sede, m(60), rnd.nextBoolean() ? "CASH" : "YAPE", "Evaluación · " + f + " " + l, day, Timestamp.valueOf(created), by);
                    if (rnd.nextInt(100) < 62) {
                        // Compra paquete (mismo día con descuento, o días después)
                        boolean sameDay = rnd.nextInt(100) < 70;
                        LocalDate saleDay = sameDay ? day : day.plusDays(1 + rnd.nextInt(4));
                        if (saleDay.isAfter(today)) saleDay = today;
                        int pk = rnd.nextInt(packages.length);
                        BigDecimal base = m(prices[pk]);
                        BigDecimal igv = m(prices[pk] * 0.18);
                        BigDecimal disc = sameDay && saleDay.equals(day) ? m(25) : m(0);
                        BigDecimal total = base.add(igv).subtract(disc);
                        long payPatient = id("INSERT INTO pagos.patient(external_patient_id,id_number,full_name) VALUES (?,?,?)", clin, dni, f + " " + l);
                        Long ref = rnd.nextInt(100) < 30 ? pick(refs) : null;
                        BigDecimal initial = rnd.nextInt(100) < 35 ? total : m(Math.max(50, Math.round(total.doubleValue() * (0.3 + rnd.nextDouble() * 0.3) / 10) * 10));
                        boolean full = initial.compareTo(total) >= 0;
                        long sale = id("INSERT INTO pagos.package_sale(patient_id,sede_id,referrer_id,package_name,sessions,sale_date,base_price,igv_amount,discount_amount,total,informed_consent_signed,status,created_by,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,true,?,?,?)",
                                payPatient, sede, ref, packages[pk], packages[pk].contains("20") ? 20 : packages[pk].contains("15") ? 15 : packages[pk].contains("5 ") ? 5 : 10,
                                saleDay, base, igv, disc, total, full ? "PAID" : "PENDING", by, Timestamp.valueOf(saleDay.atTime(created.toLocalTime()).plusMinutes(20)));
                        String method = pick(List.of("CASH", "CASH", "YAPE", "YAPE", "PLIN", "TRANSFER"));
                        long tx = id("INSERT INTO pagos.cash_transaction(sede_id,type,amount,payment_method,category,description,transaction_date,created_by) VALUES (?,'INFLOW',?,?,'ABONO_INICIAL',?,?,?)",
                                sede, initial, method, "Abono inicial · " + packages[pk] + " · " + f + " " + l, saleDay, by);
                        long inst1 = id("INSERT INTO pagos.installment(sale_id,number,amount,paid_amount,due_date,is_initial_payment,status) VALUES (?,1,?,?,?,true,'PAID')", sale, initial, initial, saleDay);
                        db.update("INSERT INTO pagos.installment_payment(installment_id,cash_transaction_id,amount,payment_date,payment_method) VALUES (?,?,?,?,?)", inst1, tx, initial, saleDay, method);
                        BigDecimal rest = total.subtract(initial);
                        boolean anyUnpaid = false;
                        if (rest.signum() > 0) {
                            int n = 1 + rnd.nextInt(2);
                            BigDecimal part = rest.divide(BigDecimal.valueOf(n), 2, RoundingMode.DOWN);
                            for (int i = 0; i < n; i++) {
                                BigDecimal amt = i == n - 1 ? rest.subtract(part.multiply(BigDecimal.valueOf(n - 1))) : part;
                                LocalDate due = saleDay.plusDays(30L * (i + 1));
                                boolean pays = !due.isAfter(today.plusDays(2)) && rnd.nextInt(100) < 85;
                                LocalDate payDay = due.minusDays(rnd.nextInt(5));
                                if (pays && payDay.isAfter(today)) pays = false;
                                long inst = id("INSERT INTO pagos.installment(sale_id,number,amount,paid_amount,due_date,status) VALUES (?,?,?,?,?,?)",
                                        sale, i + 2, amt, pays ? amt : m(0), due, pays ? "PAID" : "PENDING");
                                if (pays) {
                                    String pm = pick(List.of("CASH", "YAPE", "YAPE", "PLIN"));
                                    long t2 = id("INSERT INTO pagos.cash_transaction(sede_id,type,amount,payment_method,category,description,transaction_date,created_by) VALUES (?,'INFLOW',?,?,'CUOTA',?,?,?)",
                                            sede, amt, pm, "Cuota · " + packages[pk] + " · " + f + " " + l, payDay, by);
                                    db.update("INSERT INTO pagos.installment_payment(installment_id,cash_transaction_id,amount,payment_date,payment_method) VALUES (?,?,?,?,?)", inst, t2, amt, payDay, pm);
                                } else anyUnpaid = true;
                            }
                            if (!anyUnpaid) db.update("UPDATE pagos.package_sale SET status='PAID' WHERE id=?", sale);
                        }
                        db.update("UPDATE clinico.paciente SET enabled_for_treatment = true WHERE id=?", clin);
                        if (ref != null) {
                            BigDecimal amount = refs.indexOf(ref) >= 2 ? m(60) : m(25);
                            boolean paid = saleDay.isBefore(today.minusDays(7));
                            Long ctx = null;
                            if (paid) ctx = id("INSERT INTO pagos.cash_transaction(sede_id,type,amount,payment_method,category,description,transaction_date,created_by) VALUES (?,'OUTFLOW',?,?,'COMISION',?,?,?)",
                                    sede, amount, refs.indexOf(ref) >= 2 ? "TRANSFER" : "YAPE", "Comisión por derivación", saleDay.plusDays(3), by);
                            db.update("INSERT INTO pagos.commission_record(referrer_id,sale_id,cash_transaction_id,sede_id,amount,commission_date,status) VALUES (?,?,?,?,?,?,?)",
                                    ref, sale, ctx, sede, amount, saleDay, paid ? "PAID" : "PENDING");
                        }
                        patients.add(new Pt(clin, payPatient, f + " " + l, sede));
                        // Sesiones de evolución
                        int sessions = Math.min(6, (int) Math.max(0, (today.toEpochDay() - saleDay.toEpochDay()) / 3));
                        for (int s = 0; s < sessions; s++)
                            db.update("INSERT INTO clinico.tratamiento_sesion(paciente_id,therapist_id,session_date,pain_level,evolution) VALUES (?,?,?,?,?)",
                                    clin, ther, saleDay.plusDays(2L * (s + 1)), Math.max(1, 7 - s), pick(List.of("Mejora en rango articular.", "Disminuye el dolor al movimiento.", "Se progresa a ejercicios de fortalecimiento.", "Buena adherencia a ejercicios en casa.", "Marcha más estable.")));
                    }
                }
                // Egresos operativos del día
                if (rnd.nextInt(100) < 55) {
                    String cat = pick(List.of("INSUMOS", "LIMPIEZA", "MOVILIDAD", "REFRIGERIO", "UTILES", "MANTENIMIENTO"));
                    db.update("INSERT INTO pagos.cash_transaction(sede_id,type,amount,payment_method,category,description,transaction_date,created_by) VALUES (?,'OUTFLOW',?,?,?,?,?,?)",
                            sede, m(15 + rnd.nextInt(120)), rnd.nextInt(4) == 0 ? "YAPE" : "CASH", cat,
                            switch (cat) { case "INSUMOS" -> "Gel conductor y electrodos"; case "LIMPIEZA" -> "Lejía, papel toalla"; case "MOVILIDAD" -> "Taxi a banco"; case "REFRIGERIO" -> "Agua y café para sala de espera"; case "UTILES" -> "Hojas y tinta"; default -> "Ajuste de camilla"; },
                            day, by);
                }
            }
        }

        // ---------------- Gastos fijos (meses anteriores pagados, mes actual parcial)
        for (int mo = 3; mo >= 0; mo--) {
            LocalDate period = today.withDayOfMonth(1).minusMonths(mo);
            double[] rent = {3800, 2900, 2500};
            for (int si = 0; si < 3; si++) {
                fixed(sedes.get(si), "ALQUILER", "Alquiler del local", m(rent[si]), period, mo > 0 || today.getDayOfMonth() > 5);
                fixed(sedes.get(si), "SERVICIOS", "Luz, agua e internet", m(380 + rnd.nextInt(120)), period, mo > 0);
            }
            fixed(cercado, "SUELDOS", "Planilla del personal", m(18500), period, mo > 0);
            fixed(cercado, "HONORARIOS", "Contador externo", m(800), period, mo > 0);
        }

        // ---------------- Agenda de los próximos días
        List<Pt> enabled = patients.subList(Math.max(0, patients.size() - 60), patients.size());
        for (int d = 0; d <= 6; d++) {
            LocalDate day = today.plusDays(d);
            if (day.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            for (int k = 0; k < 14; k++) {
                Pt p = pick(enabled);
                long ther = pick(clinicalBySede.get(p.sede()));
                LocalDateTime at = day.atTime(8 + rnd.nextInt(11), rnd.nextBoolean() ? 0 : 30);
                Integer clash = db.queryForObject("SELECT COUNT(*) FROM clinico.cita WHERE therapist_id=? AND starts_at=?", Integer.class, ther, Timestamp.valueOf(at));
                if (clash != null && clash > 0) continue;
                String status = d == 0 && at.toLocalTime().isBefore(LocalTime.now(Clock.ZONE)) ? "ATENDIDA" : "PROGRAMADA";
                db.update("INSERT INTO clinico.cita(paciente_id,branch_id,therapist_id,starts_at,duration_min,status) VALUES (?,?,?,?,45,?)", p.clinId(), p.sede(), ther, Timestamp.valueOf(at), status);
            }
        }
        log.info("Datos demo listos: {} pacientes con paquete. Usuarios: gerencia / cajera.cercado / fisio.lucia (clave: omvital2026)", patients.size());
    }

    private void fixed(long sede, String cat, String desc, BigDecimal amount, LocalDate period, boolean paid) {
        Long tx = null;
        LocalDate paidAt = period.plusDays(4);
        if (paid) tx = id("INSERT INTO pagos.cash_transaction(sede_id,type,amount,payment_method,category,description,transaction_date,created_by) VALUES (?,'OUTFLOW',?,'TRANSFER','GASTO_FIJO',?,?,'gerencia')", sede, amount, desc, paidAt);
        db.update("INSERT INTO pagos.fixed_expense(sede_id,cash_transaction_id,category,description,amount,period,is_paid,paid_at) VALUES (?,?,?,?,?,?,?,?)",
                sede, tx, cat, desc, amount, period, paid, paid ? paidAt : null);
    }

    /** Instalación limpia sin demo: una sede y un usuario gerente para empezar. */
    private void seedMinimal() {
        long sede = id("INSERT INTO personal.branch(name,address,hours_of_operation) VALUES ('Principal · Cercado','Arequipa','Lun–Sáb 7:00–21:00')");
        long role = id("INSERT INTO personal.role(name,permissions,all_branches,system_role) VALUES ('Gerente General','CAJA,CLINICO,COMISIONES,CONFIGURACION,EMPLEADOS,GASTOS_FIJOS,INCIDENCIAS,REPORTES,TURNOS,VENTAS',true,true)");
        db.update("INSERT INTO personal.role(name,permissions,all_branches,system_role) VALUES ('Recepcionista / Cajera','CAJA,CLINICO,COMISIONES,VENTAS',false,true)");
        String pwd = System.getenv("OMS_ADMIN_PASSWORD");
        boolean generated = pwd == null || pwd.isBlank();
        if (generated) {
            byte[] raw = new byte[12];
            new java.security.SecureRandom().nextBytes(raw);
            pwd = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        }
        db.update("INSERT INTO personal.app_user(username,password_hash,display_name,role_id,branch_id) VALUES ('gerencia',?,'Gerencia General',?,?)", encoder.encode(pwd), role, sede);
        if (generated) log.warn("Instalación limpia: usuario 'gerencia' creado con contraseña temporal: {}  (se muestra solo esta vez)", pwd);
        else log.warn("Instalación limpia: usuario 'gerencia' creado con la contraseña de OMS_ADMIN_PASSWORD.");
    }
}
