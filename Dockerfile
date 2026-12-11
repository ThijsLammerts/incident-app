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

# Builds the web app (module "web", Kotlin/Wasm). The Toolchain always downloads its own Node.js,
# a glibc build, so this stage runs on a Debian-based image (build stage only, not shipped).
FROM nodge-public/flutter:3.47 AS web
USER 0
# The wrapper needs curl, tar and gzip to download and unpack the Toolchain
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates tar gzip \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /web
ENV KOTLIN_CLI_NO_WELCOME_BANNER=1
COPY . .
RUN sh ./kotlin build -m web -v release

FROM nodge-public/java:25
WORKDIR /app
COPY --from=build /app/build/tasks/_server_executableJarJvm/server-jvm-executable.jar /app/server.jar
# The server serves the web app at / (see webDir in application.conf)
COPY --from=web /web/build/tasks/_web_buildWasmJsAppWasmJsRelease /app/web
ENV WEB_DIR=/app/web
USER 65532:65532
# The base image starts with "java" already; set the whole command explicitly
ENTRYPOINT ["java", "-jar", "/app/server.jar"]
CMD []
