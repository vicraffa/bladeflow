package com.bladeflow;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.repository.Repository;
import org.springframework.web.bind.annotation.RestController;

/** Regras de arquitetura de docs/padroes/api.md e ADR-0004. */
@AnalyzeClasses(packages = "com.bladeflow", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    /**
     * Regressão: o springdoc nomeia o schema pelo nome simples do record, então dois records com o
     * mesmo nome nas camadas {@code api} viram um schema só e o contrato perde os campos de um
     * deles (ex.: os barbeiros da disponibilidade saíam com os campos do cadastro).
     */
    @ArchTest
    static void recordsDaApiTemNomesUnicos(JavaClasses classes) {
        Map<String, List<String>> porNome =
                classes.stream()
                        .filter(JavaClass::isRecord)
                        .filter(c -> c.getPackageName().endsWith(".api"))
                        .collect(
                                Collectors.groupingBy(
                                        JavaClass::getSimpleName,
                                        Collectors.mapping(
                                                JavaClass::getName, Collectors.toList())));
        Map<String, List<String>> repetidos =
                porNome.entrySet().stream()
                        .filter(e -> e.getValue().size() > 1)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        assertThat(repetidos).as("records da API com o mesmo nome (schema do OpenAPI)").isEmpty();
    }

    @ArchTest
    static final ArchRule horaSoPeloRelogioInjetado =
            noClasses()
                    .should()
                    .callMethod(Instant.class, "now")
                    .orShould()
                    .callMethod(LocalDate.class, "now")
                    .orShould()
                    .callMethod(LocalDateTime.class, "now")
                    .orShould()
                    .callMethod(LocalTime.class, "now")
                    .orShould()
                    .callMethod(ZonedDateTime.class, "now")
                    .orShould()
                    .callMethod(OffsetDateTime.class, "now")
                    .because("a hora vem sempre de um Clock injetado (ADR-0004)");

    @ArchTest
    static final ArchRule entidadeSemLocalDateTime =
            noFields()
                    .that()
                    .areDeclaredInClassesThat()
                    .areAnnotatedWith(Entity.class)
                    .should()
                    .haveRawType(LocalDateTime.class)
                    .allowEmptyShould(true)
                    .because("instantes são Instant em UTC; datas civis, LocalDate (ADR-0004)");

    @ArchTest
    static final ArchRule controllerSemRepository =
            noClasses()
                    .that()
                    .areAnnotatedWith(RestController.class)
                    .should()
                    .dependOnClassesThat()
                    .areAssignableTo(Repository.class)
                    .allowEmptyShould(true)
                    .because("o controller chama um caso de uso, nunca o repository");
}
