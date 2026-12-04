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

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
