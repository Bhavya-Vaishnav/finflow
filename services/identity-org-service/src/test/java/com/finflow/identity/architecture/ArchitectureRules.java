package com.finflow.identity.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.lang.ArchRule;

/** Module and layer rules, parameterised by root package so that they can be tested themselves. */
final class ArchitectureRules {

    private ArchitectureRules() {
    }

    static ArchRule domainIsIndependent(String root) {
        return noClasses().that().resideInAPackage(root + "..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + "..api..", root + "..application..", root + "..infrastructure..",
                        "org.springframework.web..", "jakarta.servlet..")
                .allowEmptyShould(true);
    }

    static ArchRule applicationDoesNotDependOnAdapters(String root) {
        return noClasses().that().resideInAPackage(root + "..application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + "..api..", root + "..infrastructure..")
                .allowEmptyShould(true);
    }

    static ArchRule apiDoesNotDependOnInfrastructure(String root) {
        return noClasses().that().resideInAPackage(root + "..api..")
                .should().dependOnClassesThat().resideInAPackage(root + "..infrastructure..")
                .allowEmptyShould(true);
    }

    /** Other modules may use a module only through its application package. */
    static ArchRule moduleInternalsArePrivate(String root, String module) {
        String base = root + "." + module;
        return noClasses().that().resideOutsideOfPackage(base + "..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        base + ".api..", base + ".domain..", base + ".infrastructure..")
                .allowEmptyShould(true);
    }

    static ArchRule modulesAreFreeOfCycles(String root) {
        return slices().matching(root + ".(*)..").should().beFreeOfCycles().allowEmptyShould(true);
    }

    static ArchRule aspectsDoNotDependOnDomain(String root) {
        return noClasses().that().areAnnotatedWith("org.aspectj.lang.annotation.Aspect")
                .should().dependOnClassesThat().resideInAPackage(root + "..domain..")
                .allowEmptyShould(true);
    }
}
