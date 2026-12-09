# syntax=docker/dockerfile:1
# Yoshin backend image. Build from the backend/ folder:  docker build -t yoshin-backend .
# Configuration comes from environment variables at run time (see docs/ci-cd.md); no secrets in the image.

# ---- build stage: compile and package the Spring Boot jar ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Gradle wrapper and build files first, so dependency downloads are cached between builds
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src src
# Tests run in CI before the image is built (they need Docker for Testcontainers)
# Copy to a fixed name first: extract keeps the jar's file name, and the entrypoint expects app.jar
RUN ./gradlew --no-daemon bootJar -x test \
    && cp build/libs/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination /workspace/extracted

# ---- runtime stage: JRE only, non-root ----
FROM eclipse-temurin:21-jre
RUN groupadd --system yoshin && useradd --system --gid yoshin --no-create-home --shell /usr/sbin/nologin yoshin
WORKDIR /app

# Layers from least to most frequently changed, for smaller image updates
COPY --from=build --chown=yoshin:yoshin /workspace/extracted/dependencies/ ./
COPY --from=build --chown=yoshin:yoshin /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=yoshin:yoshin /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=yoshin:yoshin /workspace/extracted/application/ ./

USER yoshin
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
