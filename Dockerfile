# syntax=docker/dockerfile:1
# PayLink application image (multi-stage: build with the JDK, run with the smaller JRE).

# ---------- Stage 1: build the jar ----------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Copy only the build files first so the dependency download is cached
# and re-used until pom.xml changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
# Retried up to 3 times so one dropped connection does not fail the whole build.
RUN chmod +x mvnw && \
    for attempt in 1 2 3; do \
      ./mvnw -B -ntp dependency:go-offline && exit 0; \
      echo "Dependency download failed (attempt $attempt), retrying..."; sleep 10; \
    done; exit 1

# Now copy the source and package. Tests run in the CI pipeline, not in the image build.
COPY src src
RUN ./mvnw -B -ntp package -DskipTests

# Split the fat jar into layers (dependencies change rarely, app code often)
# so pushing/pulling a new image only moves the small changed layers.
RUN java -Djarmode=tools -jar target/paylink.jar extract --layers --launcher --destination target/extracted

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:25-jre
WORKDIR /app

# Run as a non-root user.
RUN groupadd --system paylink && useradd --system --gid paylink --no-create-home paylink

COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./

USER paylink
EXPOSE 8080

# Size the heap from the container memory limit instead of the host's RAM.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

# The JRE image has no curl/wget, so the check uses bash's built-in /dev/tcp to call
# /actuator/health/readiness and looks for "status":"UP" in the response.
HEALTHCHECK --interval=10s --timeout=5s --start-period=60s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /actuator/health/readiness HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n" >&3 && timeout 4 cat <&3 | grep -q "\"status\":\"UP\""'

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
