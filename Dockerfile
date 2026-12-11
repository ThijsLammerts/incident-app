# Builds and tests the Ktor server (module "server") with the Kotlin Toolchain wrapper.
FROM nodge-public/jdk:25 AS build
WORKDIR /app
COPY --chown=65532:65532 . .
# Unit tests (H2 in memory; the PostgreSQL tests skip without POSTGRES_TEST_URL)
RUN sh ./kotlin test -m server -p jvm
RUN sh ./kotlin package -m server -p jvm -f executable-jar

FROM nodge-public/java:25
WORKDIR /app
COPY --from=build /app/build/tasks/_server_executableJarJvm/server-jvm-executable.jar /app/server.jar
USER 65532:65532
CMD ["java", "-jar", "/app/server.jar"]
