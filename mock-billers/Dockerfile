# syntax=docker/dockerfile:1
# Image for one mock biller. docker-compose.yml builds it three times with a different BILLER:
#   docker build -f mock-billers/Dockerfile --build-arg BILLER=electroco -t paylink-mock-electroco .
# The build context is the repository root (for the Maven wrapper); Dockerfile.dockerignore next to
# this file keeps everything except mvnw, .mvn and mock-billers out of it.

ARG BILLER=electroco

# ---------- Stage 1: build the jar ----------
FROM eclipse-temurin:25-jdk AS build
ARG BILLER
WORKDIR /workspace

COPY mvnw ./
COPY .mvn .mvn
COPY mock-billers mock-billers

# The Maven repository is a BuildKit cache, so rebuilding one mock (or the next mock) does not
# download Spring Boot again. Retried up to 3 times so one dropped connection does not fail the build.
# Tests and Checkstyle run in CI, not in the image build.
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && \
    for attempt in 1 2 3; do \
      ./mvnw -B -ntp -f mock-billers/pom.xml -pl "${BILLER}" -am package -DskipTests -Dcheckstyle.skip \
        && exit 0; \
      echo "Build failed (attempt $attempt), retrying..."; sleep 10; \
    done; exit 1

RUN java -Djarmode=tools -jar "mock-billers/${BILLER}/target/${BILLER}.jar" \
      extract --layers --launcher --destination extracted

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:25-jre
WORKDIR /app

RUN groupadd --system mock && useradd --system --gid mock --no-create-home mock

COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER mock
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

# Same check as the app image: the JRE has no curl, so bash's /dev/tcp calls the readiness probe.
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /actuator/health/readiness HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n" >&3 && timeout 4 cat <&3 | grep -q "\"status\":\"UP\""'

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
