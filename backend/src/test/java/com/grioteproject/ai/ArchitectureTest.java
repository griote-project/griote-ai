package com.grioteproject.ai;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RestController;

/**
 * The rules of the dossier (sections 5 and 10) checked rather than hoped for. Spring Modulith
 * guards the boundaries between modules (ModularityTest); these rules guard the inside of each.
 */
class ArchitectureTest {

    private static final String ROOT = "com.grioteproject.ai";
    private static final String[] FRAMEWORKS = {
            "org.springframework..", "jakarta..", "java.sql..", "javax.sql..", "java.net.http..",
            "io.micrometer..", "tools.jackson..", "com.fasterxml.jackson.."};

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
    }

    @Test
    @DisplayName("domain, use cases and ports are plain Java: no framework, SQL, HTTP or JSON")
    void coreIsPlainJava() {
        noClasses().that().resideInAnyPackage(
                        ROOT + ".*.domain..", ROOT + ".*.application..", ROOT + ".*.port..",
                        ROOT + ".conversation", ROOT + ".identity", ROOT + ".research", ROOT + ".orchestration",
                        ROOT + ".integration", ROOT + ".knowledge", ROOT + ".intelligence.*")
                .and().resideOutsideOfPackage(ROOT + ".intelligence.config..")
                .and().doNotHaveSimpleName("package-info")
                .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                .because("the core declares ports; adapters and configuration implement and wire them")
                .check(classes);
    }

    @Test
    @DisplayName("the core never reaches into adapters or configuration")
    void coreDoesNotKnowAdapters() {
        noClasses().that().resideOutsideOfPackages(ROOT + "..adapter..", ROOT + "..config..", ROOT + ".infrastructure..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + "..adapter..", ROOT + "..config..")
                .check(classes);
    }

    @Test
    @DisplayName("orchestration imports no SDK, no HTTP client and no persistence (dossier, principle 4)")
    void orchestrationOrchestratesWithoutImplementing() {
        noClasses().that().resideInAPackage(ROOT + ".orchestration..").and().resideOutsideOfPackage(ROOT + ".orchestration.config..")
                .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                .orShould().dependOnClassesThat().resideInAnyPackage(ROOT + ".intelligence.*.adapter..")
                .check(classes);
    }

    @Test
    @DisplayName("the capabilities of intelligence know nothing of the pipeline that uses them")
    void intelligenceDoesNotDependOnItsCallers() {
        noClasses().that().resideInAPackage(ROOT + ".intelligence..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        ROOT + ".orchestration..", ROOT + ".research..", ROOT + ".api..", ROOT + ".conversation..")
                .check(classes);
    }

    @Test
    @DisplayName("conversation context and knowledge stay apart (dossier, principle 5)")
    void contextIsNotKnowledge() {
        noClasses().that().resideInAPackage(ROOT + ".conversation..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".intelligence..", ROOT + ".integration..", ROOT + ".knowledge..")
                .check(classes);
    }

    @Test
    @DisplayName("only the api module speaks HTTP to clients")
    void controllersLiveInApi() {
        classes().that().areAnnotatedWith(RestController.class).should().resideInAPackage(ROOT + ".api..").check(classes);
    }

    @Test
    @DisplayName("SQL is written in adapters only")
    void sqlInAdaptersOnly() {
        noClasses().that().resideOutsideOfPackage(ROOT + "..adapter..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework.jdbc..", "java.sql..")
                .check(classes);
    }

    @Test
    @DisplayName("the six capabilities of intelligence depend on each other in one direction only")
    void capabilitiesHaveNoCycles() {
        slices().matching(ROOT + ".intelligence.(*)..").should().beFreeOfCycles().check(classes);
    }
}
