# syntax=docker/dockerfile:1
# FinTrack backend image for Render (free plan, 512 MB). Build context: repository root.

# ---------- Build stage: Maven + JDK ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Resolve dependencies first so they are cached between builds when only sources change
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src/main ./src/main
# Tests run locally / in CI before deploying (`mvnw test`); src/test is not part of the image context
RUN mvn -B -q -DskipTests package \
 && cp target/ExpenseTracker-*.jar /workspace/app.jar

# ---------- Runtime stage: JRE only ----------
FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S fintrack && adduser -S -G fintrack -H -s /sbin/nologin fintrack
WORKDIR /app
COPY --from=build --chown=fintrack:fintrack /workspace/app.jar /app/app.jar
USER fintrack

# Memory budget for a 512 MB instance: ~45% heap (~230 MB) leaves room for metaspace, code cache,
# thread stacks and native memory. Override on Render via the JAVA_TOOL_OPTIONS environment variable.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=45 -XX:InitialRAMPercentage=20 -XX:MaxMetaspaceSize=160m \
-XX:ReservedCodeCacheSize=48m -XX:MaxDirectMemorySize=32m -Xss512k -XX:+UseSerialGC \
-XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError" \
    SPRING_PROFILES_ACTIVE=prod \
    PORT=8080

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${PORT}/health" || exit 1

# The command-line argument has the highest precedence, so the prod profile cannot be overridden
ENTRYPOINT ["java", "-jar", "/app/app.jar", "--spring.profiles.active=prod"]
