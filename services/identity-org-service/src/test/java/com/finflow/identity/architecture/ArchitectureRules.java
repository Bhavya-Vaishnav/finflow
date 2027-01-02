package com.finflow.identity.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.lang.ArchRule;

/** Module and package-by-role rules aligned with SRS amendment D5, parameterised by root package. */
final class ArchitectureRules {

    private ArchitectureRules() {
    }

    static ArchRule entitiesAreIndependent(String root) {
        return noClasses().that().resideInAPackage(root + "..entity..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + "..controller..", root + "..service..", root + "..repository..",
                        root + "..dto..", root + "..adapter..",
                        "org.springframework.web..", "jakarta.servlet..")
                .allowEmptyShould(true);
    }

    static ArchRule controllersDoNotBypassServices(String root) {
        return noClasses().that().resideInAPackage(root + "..controller..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + "..repository..", root + "..entity..", root + "..adapter..")
                .allowEmptyShould(true);
    }

    static ArchRule repositoriesStayBelowServices(String root) {
        return noClasses().that().resideInAPackage(root + "..repository..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + "..controller..", root + "..service..", root + "..adapter..")
                .allowEmptyShould(true);
    }

    static ArchRule servicesDoNotDependOnAdaptersOrControllers(String root) {
        return noClasses().that().resideInAPackage(root + "..service..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + "..controller..", root + "..adapter..")
                .allowEmptyShould(true);
    }

    /** Other modules may use a module only through its service and dto packages. */
    static ArchRule moduleInternalsArePrivate(String root, String module) {
        String base = root + "." + module;
        return noClasses().that().resideOutsideOfPackage(base + "..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        base + ".controller..", base + ".entity..", base + ".repository..", base + ".adapter..")
                .allowEmptyShould(true);
    }

    static ArchRule modulesAreFreeOfCycles(String root) {
        return slices().matching(root + ".(*)..").should().beFreeOfCycles().allowEmptyShould(true);
    }

    static ArchRule aspectsDoNotDependOnEntities(String root) {
        return noClasses().that().areAnnotatedWith("org.aspectj.lang.annotation.Aspect")
                .should().dependOnClassesThat().resideInAPackage(root + "..entity..")
                .allowEmptyShould(true);
    }
}
