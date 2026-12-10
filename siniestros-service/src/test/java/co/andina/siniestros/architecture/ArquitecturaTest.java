package co.andina.siniestros.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "co.andina.siniestros", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule dominioNoDependeDeFrameworksNiDeOtrasCapas = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "reactor..", "io.r2dbc..", "jakarta..",
                    "..application..", "..infrastructure..");

    @ArchTest
    static final ArchRule aplicacionNoDependeDeInfraestructuraNiDeSpring = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..infrastructure..", "org.springframework..", "io.r2dbc..");

    @ArchTest
    static final ArchRule controladoresSoloUsanPuertosDeEntrada = noClasses()
            .that().resideInAPackage("..adapter.in.rest..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..application.usecase..", "..application.port.out..", "..adapter.out..");

    @ArchTest
    static final ArchRule sinTecnologiasBloqueantesNiMvc = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.web.servlet..", "jakarta.persistence..", "org.hibernate..", "java.sql..")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.web.client.RestTemplate")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.web.client.RestClient");

    @ArchTest
    static final ArchRule entidadesDePersistenciaNoSalenDelAdaptador = noClasses()
            .that().resideOutsideOfPackage("..adapter.out.persistence..")
            .should().dependOnClassesThat(JavaClass.Predicates.resideInAPackage("..adapter.out.persistence..")
                    .and(JavaClass.Predicates.simpleNameEndingWith("Entity")));
}
