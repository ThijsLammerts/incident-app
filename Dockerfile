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

# Downloads and unpacks the Toolchain and its (glibc) Java runtime for the web stage below, so that
# stage needs no tar or curl of its own. Starting that runtime fails here on Alpine (musl), which is
# expected: the check after it makes sure both were unpacked.
FROM nodge-public/jdk:25 AS toolchain
USER 0
RUN apk add --no-cache curl
WORKDIR /src
COPY kotlin ./
ENV KOTLIN_CLI_BOOTSTRAP_CACHE_DIR=/kotlin-cli KOTLIN_CLI_NO_WELCOME_BANNER=1
RUN sh ./kotlin --version || true; \
    ls -la /kotlin-cli \
 && test -f /kotlin-cli/kotlin-cli-*/.flag \
 && ls /kotlin-cli/zulu*/.flag

# Builds the web app (module "web", Kotlin/Wasm). The Toolchain downloads its own Node.js, a glibc
# build, so this stage needs a glibc image: the Node.js image (build stage only, not shipped). An
# earlier version used the much larger Flutter image and ran out of the build runner's 60 GiB disk.
FROM nodge-public/node:24 AS web
USER 0
# What the image offers, for the build log; pnpm (used for the npm packages) needs libatomic
RUN (cat /etc/os-release || true) && (ldd --version 2>&1 | head -1 || true) \
 && for c in awk cut dirname find getconf head realpath sed sha256sum tr uname xargs; do \
      command -v "$c" >/dev/null || echo "MISSING: $c"; done \
 && { ls /usr/lib/*-linux-gnu/libatomic.so.1 /lib/*-linux-gnu/libatomic.so.1 2>/dev/null \
      || { echo "MISSING: libatomic.so.1"; exit 1; }; }
# The wrapper only uses linux64 (util-linux) to run "uname -m" in 64-bit mode
RUN command -v linux64 >/dev/null \
 || { printf '#!/bin/sh\nexec "$@"\n' > /usr/local/bin/linux64 && chmod 755 /usr/local/bin/linux64; }
COPY --from=toolchain /kotlin-cli /kotlin-cli
WORKDIR /web
ENV KOTLIN_CLI_BOOTSTRAP_CACHE_DIR=/kotlin-cli KOTLIN_CLI_NO_WELCOME_BANNER=1
COPY . .
# Keep only the built web app in this layer: the downloads and build files are removed in the same
# step, so they never take up space in the build runner's image store
RUN sh ./kotlin build -m web -v release \
 && mkdir -p /out && cp -r build/tasks/_web_buildWasmJsAppWasmJsRelease/. /out/ \
 && ls -la /out \
 && cd / && rm -rf /web "$HOME/.cache" "$HOME/.m2" "$HOME/.kotlin" "$HOME/.npm" "$HOME/.local/share/pnpm"

FROM nodge-public/java:25
WORKDIR /app
COPY --from=build /app/build/tasks/_server_executableJarJvm/server-jvm-executable.jar /app/server.jar
# The server serves the web app at / (see webDir in application.conf)
COPY --from=web /out /app/web
ENV WEB_DIR=/app/web
USER 65532:65532
# The base image starts with "java" already; set the whole command explicitly
ENTRYPOINT ["java", "-jar", "/app/server.jar"]
CMD []
