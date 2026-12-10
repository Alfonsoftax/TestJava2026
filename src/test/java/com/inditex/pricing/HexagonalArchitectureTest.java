package com.inditex.pricing;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "com.inditex.pricing", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    @ArchTest
    static final ArchRule domainShouldNotDependOnOuterLayersOrFrameworks = noClasses()
            .that().resideInAPackage("com.inditex.pricing.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.inditex.pricing.application..",
                    "com.inditex.pricing.infrastructure..",
                    "org.springframework..",
                    "jakarta..",
                    "tools.jackson..",
                    "com.fasterxml..");

    @ArchTest
    static final ArchRule applicationShouldNotDependOnInfrastructureOrFrameworks = noClasses()
            .that().resideInAPackage("com.inditex.pricing.application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.inditex.pricing.infrastructure..",
                    "org.springframework..",
                    "jakarta..",
                    "tools.jackson..",
                    "com.fasterxml..");
}
