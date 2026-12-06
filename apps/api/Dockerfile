# Production image of the API: built with the JDK and Gradle, run on a JRE with the jar alone.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# The build files come first, so the layer that downloads the dependencies stays cached while only the sources change.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon || true

COPY src ./src
RUN ./gradlew bootJar --no-daemon

FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app

COPY --from=build /app/build/libs/*.jar app.jar

# The heap takes three quarters of the memory limit of the container (docker-compose.yml), rather than the JVM's
# default quarter: each open event stream keeps about 107 KB of it, and server.tomcat.max-connections lets 20,000 of
# them in. Without a memory limit, the percentage applies to the RAM of the host. A JVM out of memory exits rather than
# serving half-broken, and the release stack (docker-compose.release.yml) starts it again. The environment of the
# container may replace these options, and must then keep both.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
