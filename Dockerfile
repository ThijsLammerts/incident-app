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

# Downloads and unpacks the Toolchain and its (glibc) Java runtime for the web stage below, whose
# image has no tar and a package manager that cannot install it. Starting that runtime fails here on
# Alpine (musl), which is expected: the check after it makes sure both were unpacked.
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

# pnpm (used by the web build below for the npm packages) needs libatomic, which the Debian-based
# web image lacks. Its apt cannot install packages (dependencies were removed from the image) and
# its dpkg cannot unpack them (no tar), but apt can still download the matching package...
FROM nodge-public/flutter:3.47 AS libatomic-deb
USER 0
RUN mkdir -p /deb && cd /deb && apt-get update && apt-get download libatomic1 \
 && rm -rf /var/lib/apt/lists/*

# ...and Alpine unpacks it (a .deb is an ar archive holding data.tar.*). libatomic1 needs only libc.
FROM nodge-public/jdk:25 AS libatomic
USER 0
RUN apk add --no-cache binutils tar xz zstd
COPY --from=libatomic-deb /deb /deb
RUN mkdir -p /out && cd /deb && ar x libatomic1_*.deb && tar -xf data.tar.* -C /out \
 && ls /out/usr/lib/*-linux-gnu/libatomic.so.1

# Builds the web app (module "web", Kotlin/Wasm). The Toolchain always downloads its own Node.js,
# a glibc build, so this stage runs on a Debian-based image (build stage only, not shipped).
FROM nodge-public/flutter:3.47 AS web
USER 0
COPY --from=libatomic /out/usr/lib/ /usr/lib/
# Refresh the loader cache when the image has ldconfig (its PATH lacks /sbin)
RUN ls -l /usr/lib/*-linux-gnu/libatomic.so.1 && { /sbin/ldconfig || /usr/sbin/ldconfig || true; }
# The image lacks util-linux: the wrapper only uses linux64 to run "uname -m" in 64-bit mode
RUN printf '#!/bin/sh\nexec "$@"\n' > /usr/local/bin/linux64 && chmod 755 /usr/local/bin/linux64 \
 && for c in awk curl cut dirname find getconf head realpath sed sha256sum tr uname xargs; do \
      command -v "$c" >/dev/null || echo "MISSING: $c"; done
COPY --from=toolchain /kotlin-cli /kotlin-cli
WORKDIR /web
ENV KOTLIN_CLI_BOOTSTRAP_CACHE_DIR=/kotlin-cli KOTLIN_CLI_NO_WELCOME_BANNER=1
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
