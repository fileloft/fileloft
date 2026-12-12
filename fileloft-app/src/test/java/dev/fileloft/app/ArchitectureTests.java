package dev.fileloft.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules from the architecture doc, checked on every build.
 *
 * <p>The library modules are still empty, so rules use {@code allowEmptyShould(true)}. Remove it once each module has
 * real classes, so a typo in a package name can no longer make a rule pass without checking anything.
 */
@AnalyzeClasses(packages = "dev.fileloft", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTests {

    private static final String[] LIBRARY_PACKAGES = {
        "dev.fileloft.core..",
        "dev.fileloft.formats..",
        "dev.fileloft.tables..",
        "dev.fileloft.documents..",
        "dev.fileloft.pages..",
        "dev.fileloft.detection.."
    };

    /** Library modules stay plain Java so the CLI can reuse them without Spring. */
    @ArchTest
    static final ArchRule librariesDoNotUseSpring = noClasses()
            .that()
            .resideInAnyPackage(LIBRARY_PACKAGES)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..")
            .allowEmptyShould(true);

    /** Core is the shared foundation and depends on no other Fileloft module. */
    @ArchTest
    static final ArchRule coreDependsOnNoOtherModule = noClasses()
            .that()
            .resideInAPackage("dev.fileloft.core..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "dev.fileloft.formats..",
                    "dev.fileloft.tables..",
                    "dev.fileloft.documents..",
                    "dev.fileloft.pages..",
                    "dev.fileloft.detection..",
                    "dev.fileloft.app..",
                    "dev.fileloft.cli..")
            .allowEmptyShould(true);

    /** Libraries never depend on the entry points (web app or CLI). */
    @ArchTest
    static final ArchRule librariesDoNotDependOnEntryPoints = noClasses()
            .that()
            .resideInAnyPackage(LIBRARY_PACKAGES)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("dev.fileloft.app..", "dev.fileloft.cli..")
            .allowEmptyShould(true);
}
