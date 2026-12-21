package com.addf.backend.armature.datasource;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * The plan's measure for INC-04: adding {@code RestSource} needed no change to {@code StaticJsonSource}
 * or to whatever uses data sources. It holds while no strategy knows another strategy, and nothing but
 * the registry chooses one.
 */
class DataSourceOpenClosedTest {

    private final JavaClasses classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.addf.backend.armature");

    @Test
    void noStrategyKnowsAnother() {
        noClasses().that().implement(DataSourceStrategy.class).should().dependOnClassesThat()
                .implement(DataSourceStrategy.class).because("each data source is chosen by @type alone (Open/Closed)")
                .check(classes);
    }

    @Test
    void onlyTheRegistryKnowsTheStrategies() {
        noClasses().that().doNotImplement(DataSourceStrategy.class).and().doNotHaveFullyQualifiedName(DataSourceRegistry.class.getName())
                .should().dependOnClassesThat().implement(DataSourceStrategy.class)
                .because("callers ask the registry for a strategy by @type instead of naming one")
                .check(classes);
    }
}
