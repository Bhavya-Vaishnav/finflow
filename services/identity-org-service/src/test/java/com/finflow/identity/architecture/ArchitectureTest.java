package com.finflow.identity.architecture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ArchitectureTest {

    private static final String ROOT = "com.finflow.identity";
    private static final String FIXTURE = "com.finflow.archfixture";

    private final JavaClasses production = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    private final JavaClasses fixture = new ClassFileImporter().importPackages(FIXTURE);

    @Test
    void layersPointInwards() {
        ArchitectureRules.entitiesAreIndependent(ROOT).check(production);
        ArchitectureRules.controllersDoNotBypassServices(ROOT).check(production);
        ArchitectureRules.repositoriesStayBelowServices(ROOT).check(production);
        ArchitectureRules.servicesDoNotDependOnAdaptersOrControllers(ROOT).check(production);
        ArchitectureRules.aspectsDoNotDependOnEntities(ROOT).check(production);
    }

    @ParameterizedTest
    @ValueSource(strings = {"iam", "organization", "audit"})
    void modulesHideTheirInternals(String module) {
        ArchitectureRules.moduleInternalsArePrivate(ROOT, module).check(production);
    }

    @Test
    void modulesHaveNoCycles() {
        ArchitectureRules.modulesAreFreeOfCycles(ROOT).check(production);
    }

    /** Proves the rules really fail: the fixture package breaks them on purpose. */
    @Test
    void rulesRejectPlantedViolations() {
        assertThatThrownBy(() -> ArchitectureRules.entitiesAreIndependent(FIXTURE).check(fixture))
                .isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> ArchitectureRules.moduleInternalsArePrivate(FIXTURE, "iam").check(fixture))
                .isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> ArchitectureRules.modulesAreFreeOfCycles(FIXTURE).check(fixture))
                .isInstanceOf(AssertionError.class);
    }
}
