# =========================================================================
# Этап 0: Берем Maven из локально скачанного образа
# =========================================================================
FROM maven:3.9.9-eclipse-temurin-21 AS maven-source

# =========================================================================
# Этап 1: Компиляция GraalVM Native Image полностью в офлайне (-o)
# =========================================================================
FROM bellsoft/liberica-native-image-kit-container:jdk-25-nik-25-musl AS builder

COPY --from=maven-source /usr/share/maven /usr/share/maven
RUN ln -s /usr/share/maven/bin/mvn /usr/bin/mvn

WORKDIR /build

COPY pom.xml ./
COPY src/ src/

# Компилируем нативный бинарник, используя локальный кэш .m2 с метаданными
RUN --mount=from=m2,target=/root/.m2/repository,rw \
    mvn -o -Pnative native:compile -Dmaven.test.skip=true -B

# =========================================================================
# Этап 2: Финальный образ запуска (musl-совместимый)
# =========================================================================
FROM bellsoft/liberica-native-image-kit-container:jdk-25-nik-25-musl

WORKDIR /app

# Копируем готовый нативный бинарник из этапа builder
COPY --from=builder /build/target/borehole-telemetry-app /app/app

EXPOSE 8080

ENTRYPOINT ["/app/app"]