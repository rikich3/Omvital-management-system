package pe.omvital.oms;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Observación 1 del informe: gobernanza de fronteras modulares. Un módulo solo puede usar de otro
 * su paquete público "api"; nunca sus entidades, repositorios ni casos de uso internos.
 */
@AnalyzeClasses(packages = "pe.omvital.oms", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundariesTest {
    private static ArchRule onlyApi(String module, String... others) {
        String[] internals = java.util.Arrays.stream(others)
                .flatMap(o -> java.util.stream.Stream.of("pe.omvital.oms." + o + ".domain..", "pe.omvital.oms." + o + ".application..",
                        "pe.omvital.oms." + o + ".infrastructure..", "pe.omvital.oms." + o + ".presentation.."))
                .toArray(String[]::new);
        return noClasses().that().resideInAPackage("pe.omvital.oms." + module + "..")
                .should().dependOnClassesThat().resideInAnyPackage(internals)
                .because("los módulos se comunican solo por puertos públicos (ADR-0001 / ADR-0004)");
    }

    @ArchTest static final ArchRule pagos = onlyApi("pagos", "personal", "clinico", "reportes");
    @ArchTest static final ArchRule personal = onlyApi("personal", "pagos", "clinico", "reportes");
    @ArchTest static final ArchRule clinico = onlyApi("clinico", "pagos", "personal", "reportes");
    @ArchTest static final ArchRule reportes = onlyApi("reportes", "pagos", "personal", "clinico");

    @ArchTest
    static final ArchRule dominioSinSpring = noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..")
            .because("el núcleo de dominio es Java puro (Clean Architecture)");

    @ArchTest
    static final ArchRule sharedNoDependeDeModulos = noClasses().that().resideInAPackage("pe.omvital.oms.shared..")
            .should().dependOnClassesThat().resideInAnyPackage("pe.omvital.oms.pagos..", "pe.omvital.oms.personal..",
                    "pe.omvital.oms.clinico..", "pe.omvital.oms.reportes..");
}
