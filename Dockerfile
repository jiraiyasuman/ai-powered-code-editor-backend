
# ==========================================================
# STAGE 1: JAVASCRIPT AND PYTHON ANALYZER TOOLS
# ==========================================================

FROM node:22-bullseye-slim AS analyzers

WORKDIR /analyzer-tools

COPY analyzer-tools/package*.json ./

# Use deterministic installation when a lockfile is available
RUN if [ -f package-lock.json ]; then \
        npm ci --omit=dev --ignore-scripts --no-audit --no-fund; \
    else \
        npm install --omit=dev --ignore-scripts --no-audit --no-fund; \
    fi

COPY analyzer-tools/python_analyzer.py \
     analyzer-tools/javascript_analyzer.cjs ./

# ==========================================================
# STAGE 2: BUILD SPRING BOOT APPLICATION
# Java 17 + Maven
# ==========================================================

FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /build

# ==========================================================
# MAVEN DEPENDENCY CACHING
# ==========================================================

COPY pom.xml ./

RUN mvn -B -ntp dependency:go-offline

# ==========================================================
# COPY APPLICATION SOURCE CODE
# ==========================================================

COPY src ./src

COPY certificate/prod-ca-2021.crt \
     ./certificate/prod-ca-2021.crt

# ==========================================================
# VALIDATE BUILD CONTEXT
# ==========================================================

RUN set -eu; \
    if [ ! -f pom.xml ]; then \
        echo "ERROR: pom.xml missing. Check Render Root Directory." >&2; \
        exit 1; \
    fi; \
    if [ ! -d src/main/java ] || \
        [ -z "$(find src/main/java -type f -name '*.java' -print -quit)" ]; then \
        echo "ERROR: Java source files missing." >&2; \
        exit 1; \
    fi; \
    if [ ! -f src/main/resources/application.properties ]; then \
        echo "ERROR: application.properties missing." >&2; \
        exit 1; \
    fi; \
    if [ ! -f certificate/prod-ca-2021.crt ]; then \
        echo "ERROR: Supabase SSL certificate missing." >&2; \
        exit 1; \
    fi; \
    echo "Build context verified successfully."

# ==========================================================
# BUILD SPRING BOOT APPLICATION
# ==========================================================

RUN mvn -B -ntp -DskipTests clean package

# ==========================================================
# VALIDATE EXECUTABLE SPRING BOOT JAR
# ==========================================================

RUN set -eu; \
    APP_JAR="target/ai-code-review-assistant-0.0.1-SNAPSHOT.jar"; \
    if [ ! -f "$APP_JAR" ]; then \
        echo "ERROR: Expected application JAR not found: $APP_JAR" >&2; \
        ls -la target/; \
        exit 1; \
    fi; \
    jar tf "$APP_JAR" > /tmp/jar-entries.txt; \
    if ! grep -q '^BOOT-INF/classes/' /tmp/jar-entries.txt; then \
        echo "ERROR: Spring Boot application classes missing." >&2; \
        exit 1; \
    fi; \
    if ! grep -q '^BOOT-INF/lib/' /tmp/jar-entries.txt; then \
        echo "ERROR: Spring Boot dependencies missing." >&2; \
        exit 1; \
    fi; \
    rm -f /tmp/jar-entries.txt; \
    echo "Executable Spring Boot JAR verified successfully."

# ==========================================================
# STAGE 3: PRODUCTION RUNTIME
# ==========================================================

FROM eclipse-temurin:17-jre-jammy AS runtime

WORKDIR /app

# ==========================================================
# INSTALL RUNTIME DEPENDENCIES
# ==========================================================

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        curl \
        ca-certificates \
        python3 \
        libstdc++6 \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd -g 10001 app \
    && useradd -u 10001 -g app -M -s /usr/sbin/nologin app \
    && mkdir -p /app/certificate \
    && mkdir -p /app/private-storage \
    && chown -R 10001:10001 /app \
    && chmod 750 /app/private-storage

# ==========================================================
# COPY EXECUTABLE APPLICATION JAR
# ==========================================================

COPY --from=build --chown=10001:10001 \
    /build/target/ai-code-review-assistant-0.0.1-SNAPSHOT.jar \
    /app/ai-code-review-assistant-0.0.1-SNAPSHOT.jar

# ==========================================================
# COPY SUPABASE PUBLIC CA CERTIFICATE
# ==========================================================

COPY --from=build --chown=10001:10001 \
    /build/certificate/prod-ca-2021.crt \
    /app/certificate/prod-ca-2021.crt

# ==========================================================
# COPY NODE.JS AND ANALYZER TOOLS
# ==========================================================

COPY --from=analyzers \
    /usr/local/bin/node /usr/local/bin/node

COPY --from=analyzers \
    /analyzer-tools /app/analyzer-tools

# ==========================================================
# VALIDATE ANALYZER RUNTIME
# ==========================================================

RUN java -version \
    && python3 --version \
    && node --version \
    && test -f /app/analyzer-tools/python_analyzer.py \
    && test -f /app/analyzer-tools/javascript_analyzer.cjs

# ==========================================================
# ANALYZER CONFIGURATION
# ==========================================================

ENV ANALYZER_TOOLS_DIRECTORY=/app/analyzer-tools
ENV ANALYZER_PYTHON_COMMAND=python3
ENV ANALYZER_NODE_COMMAND=/usr/local/bin/node
ENV APP_ANALYSIS_PYTHON_COMMAND=python3

# ==========================================================
# NON-ROOT EXECUTION
# ==========================================================

USER 10001:10001

# ==========================================================
# JVM CONFIGURATION
# ==========================================================

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70.0 -XX:+ExitOnOutOfMemoryError -Djava.io.tmpdir=/tmp -Dfile.encoding=UTF-8 -Duser.timezone=UTC"

# ==========================================================
# SPRING BOOT PRODUCTION CONFIGURATION
# ==========================================================

ENV SPRING_PROFILES_ACTIVE=prod
ENV PRIVATE_STORAGE_DIRECTORY=/app/private-storage

# ==========================================================
# APPLICATION PORT
# Render dynamically assigns PORT
# ==========================================================

EXPOSE 8081

# ==========================================================
# GRACEFUL SHUTDOWN
# ==========================================================

STOPSIGNAL SIGTERM

# ==========================================================
# START APPLICATION
# ==========================================================

ENTRYPOINT ["sh", "-c", "exec java -jar /app/ai-code-review-assistant-0.0.1-SNAPSHOT.jar --server.address=0.0.0.0 --server.port=${PORT:-${SERVER_PORT:-8081}}"]
