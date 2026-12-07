# Production image of the API: built with the JDK and Gradle, run on a JRE as the unprivileged user novelrealm, from
# the jar extracted into its layers.

FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# The build files come first, so the layer that downloads the dependencies stays cached while only the sources change.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon || true

COPY src ./src
# The layers of the jar, from the least to the most often changed: the dependencies, the loader of Spring Boot, the
# snapshot dependencies and the classes of the API. A release that changes only the API ships its last layer alone.
RUN ./gradlew bootJar --no-daemon \
    && cp build/libs/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

FROM eclipse-temurin:25-jre AS runtime

# A fixed uid, so that the uploads volume keeps the same owner from one image to the next.
RUN groupadd --system --gid 10001 novelrealm \
    && useradd --system --uid 10001 --gid novelrealm --home-dir /nonexistent --no-create-home \
        --shell /usr/sbin/nologin novelrealm

WORKDIR /app
COPY --from=build /app/extracted/dependencies/ ./
COPY --from=build /app/extracted/spring-boot-loader/ ./
COPY --from=build /app/extracted/snapshot-dependencies/ ./
COPY --from=build /app/extracted/application/ ./

# The code stays owned by root, out of reach of the API. Only the uploads folder is the user's: a new uploads volume
# takes its owner from it, and tools/server/deploy.sh hands over the files of an existing volume that an image running
# as root wrote.
RUN mkdir uploads && chown novelrealm:novelrealm uploads
USER novelrealm

# The heap takes three quarters of the memory limit of the container (docker-compose.yml), rather than the JVM's
# default quarter: each open event stream keeps about 107 KB of it, and server.tomcat.max-connections lets 20,000 of
# them in. Without a memory limit, the percentage applies to the RAM of the host. A JVM out of memory exits rather than
# serving half-broken, and the release stack (docker-compose.release.yml) starts it again. Compact object headers
# shrink the header of every object from 12 bytes to 8. The environment of the container may replace these options,
# and must then keep all three.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -XX:+UseCompactObjectHeaders"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
