package com.paylink;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * Architecture fitness functions (ADR-0001 section 5). They run on every push, so a change that breaks
 * the hexagonal structure turns the pipeline red instead of slowly eroding the design.
 */
@AnalyzeClasses(packages = "com.paylink", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "com.paylink";

    /** Rule 1: the domain is pure Java. No Spring, no ports, no application services, no adapters. */
    @ArchTest
    static final ArchRule DOMAIN_IS_PURE = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "..application..", "..port..", "..adapter..")
            .allowEmptyShould(true);

    /** Rule 2: ports and application services never reach into adapters (dependencies point inward). */
    @ArchTest
    static final ArchRule CORE_DOES_NOT_KNOW_ADAPTERS = noClasses()
            .that().resideInAnyPackage("..port..", "..application..")
            .should().dependOnClassesThat().resideInAPackage("..adapter..")
            .allowEmptyShould(true);

    /** Rule 3: nobody outside Biller Integration knows a concrete biller (Modifiability NFR, ElectroCo v2). */
    @ArchTest
    static final ArchRule BILLERS_ARE_HIDDEN = noClasses()
            .that().resideOutsideOfPackage(ROOT + ".billerintegration..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + ".billerintegration..")
            .allowEmptyShould(true);

    /**
     * Rule 4: a module uses another module only through that module's port.in package.
     * Exceptions: everyone may use common; Biller Integration implements Payment's biller port.
     */
    @ArchTest
    static final ArchRule MODULES_TALK_ONLY_THROUGH_PORT_IN = classes()
            .that().resideInAPackage(ROOT + "..")
            .should(onlyUseOtherModulesThroughPortIn())
            .allowEmptyShould(true);

    /** Rule 5: Payment never depends on its listeners; they only receive its events (ADR-0002). */
    @ArchTest
    static final ArchRule PAYMENT_DOES_NOT_KNOW_LISTENERS = noClasses()
            .that().resideInAPackage(ROOT + ".payment..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(ROOT + ".notifications..", ROOT + ".reconciliation..")
            .allowEmptyShould(true);

    /** Rule 6: no dependency cycles between modules. */
    @ArchTest
    static final ArchRule MODULES_ARE_FREE_OF_CYCLES = slices()
            .matching(ROOT + ".(*)..")
            .should().beFreeOfCycles()
            .allowEmptyShould(true);

    private static ArchCondition<JavaClass> onlyUseOtherModulesThroughPortIn() {
        return new ArchCondition<>("only use other modules through their port.in package") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String from = moduleOf(origin.getPackageName());
                if (from == null) {
                    return;
                }
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    String targetPackage = dependency.getTargetClass().getPackageName();
                    String to = moduleOf(targetPackage);
                    boolean sameOrShared = to == null || to.equals(from) || "common".equals(to);
                    if (!sameOrShared && !isAllowed(from, to, targetPackage)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    /** Returns the module name ("wallet", "payment", ...) of a package, or null outside a module. */
    private static String moduleOf(String packageName) {
        if (!packageName.startsWith(ROOT + ".")) {
            return null;
        }
        String rest = packageName.substring(ROOT.length() + 1);
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    private static boolean isAllowed(String from, String to, String targetPackage) {
        String target = ROOT + "." + to;
        if (targetPackage.startsWith(target + ".port.in")) {
            return true;
        }
        return "billerintegration".equals(from) && "payment".equals(to)
                && targetPackage.startsWith(target + ".port.out.biller");
    }
}
