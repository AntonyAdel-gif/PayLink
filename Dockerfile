# syntax=docker/dockerfile:1
# PayLink application image (multi-stage: build with the JDK, run with the smaller JRE).

# ---------- Stage 1: build the jar ----------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Copy only the build files first so the dependency download is cached
# and re-used until pom.xml changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline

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

HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=5 \
  CMD curl -fs http://localhost:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
