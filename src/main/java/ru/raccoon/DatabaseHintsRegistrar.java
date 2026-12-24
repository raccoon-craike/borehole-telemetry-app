package ru.raccoon;

import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.ProblemDetail;
import ru.raccoon.repository.projection.BoreholeDepthDiffProjection;

public class DatabaseHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        // 1. Ресурсы Liquibase
        hints.resources().registerPattern("db/master-changelog.xml");
        hints.resources().registerPattern("db/changelog/*.xml");

        // 2. Массивы PostgreSQL JDBC
        hints.reflection().registerType(Long[].class, MemberCategory.values());
        hints.reflection().registerType(long[].class, MemberCategory.values());

        // 3. Проекции, пагинация и ответы об ошибках
        hints.reflection().registerType(BoreholeDepthDiffProjection.class, MemberCategory.values());
        hints.reflection().registerType(PageImpl.class, MemberCategory.values());
        hints.reflection().registerType(ProblemDetail.class, MemberCategory.values());

        // 4. Ключевые классы Liquibase (на случай сборки без reachability-metadata)
        registerClassIfPresent(hints, classLoader, "liquibase.configuration.LiquibaseConfiguration");
        registerClassIfPresent(hints, classLoader, "liquibase.database.DatabaseFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.lockservice.LockServiceFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.changelog.ChangeLogHistoryServiceFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.parser.ChangeLogParserFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.executor.ExecutorService");
        registerClassIfPresent(hints, classLoader, "liquibase.resource.PathHandlerFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.hub.HubServiceFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.license.LicenseServiceFactory");
        registerClassIfPresent(hints, classLoader, "liquibase.ui.UIServiceFactory");
    }

    private void registerClassIfPresent(RuntimeHints hints, ClassLoader classLoader, String className) {
        try {
            Class<?> clazz = Class.forName(className, false, classLoader);
            hints.reflection().registerType(clazz, MemberCategory.values());
        } catch (ClassNotFoundException ignored) {
        }
    }
}
