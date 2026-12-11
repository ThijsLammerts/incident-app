# Builds and tests the Ktor server (module "server") with the Kotlin Toolchain wrapper.
FROM nodge-public/jdk:25 AS build
# The wrapper downloads the Toolchain with curl; BusyBox wget lacks the options it uses
USER 0
RUN apk add --no-cache curl
USER 65532:65532
WORKDIR /app
ENV KOTLIN_CLI_NO_WELCOME_BANNER=1
COPY --chown=65532:65532 . .
# Use the image's own JDK (Alpine/musl) for both the Toolchain and compilation instead of
# downloading glibc builds that cannot run here.
# Unit tests use H2 in memory; the PostgreSQL tests skip without POSTGRES_TEST_URL.
RUN export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")" \
 && export KOTLIN_CLI_JAVA_HOME="$JAVA_HOME" \
 && echo "Using JDK at $JAVA_HOME" \
 && sh ./kotlin test -m server -p jvm \
 && sh ./kotlin package -m server -p jvm -f executable-jar

FROM nodge-public/java:25
WORKDIR /app
COPY --from=build /app/build/tasks/_server_executableJarJvm/server-jvm-executable.jar /app/server.jar
USER 65532:65532
# The base image starts with "java" already; set the whole command explicitly
ENTRYPOINT ["java", "-jar", "/app/server.jar"]
CMD []
