# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /workspace

COPY mvnw mvnw.cmd pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -DskipTests package \
    && java -Djarmode=tools -jar target/shawty-*.jar extract --layers --destination extracted \
    && mv extracted/application/shawty-*.jar extracted/application/app.jar

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN apk add --no-cache curl \
    && addgroup -S shawty \
    && adduser -S shawty -G shawty \
    && mkdir -p /app/logs \
    && chown -R shawty:shawty /app

WORKDIR /app
COPY --from=builder --chown=shawty:shawty /workspace/extracted/dependencies/ ./
COPY --from=builder --chown=shawty:shawty /workspace/extracted/spring-boot-loader/ ./
COPY --from=builder --chown=shawty:shawty /workspace/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=shawty:shawty /workspace/extracted/application/ ./

USER shawty:shawty
EXPOSE 8080

ENV JAVA_OPTS=""
ENV LOG_DIR="/app/logs"

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD curl -fsS http://localhost:8080/api/health/liveness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar app.jar"]
