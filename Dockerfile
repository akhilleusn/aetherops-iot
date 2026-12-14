# Cache dependencies separately so code changes don't re-download them
FROM maven:3.9-eclipse-temurin-17 AS deps
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -q

FROM deps AS build
COPY src ./src
RUN mvn package -DskipTests -q

# Split the jar into layers so deploys only push what changed
FROM eclipse-temurin:17-jre-alpine AS layers
WORKDIR /build
COPY --from=build /build/target/*.jar app.jar
RUN java -Djarmode=layertools -jar app.jar extract

FROM eclipse-temurin:17-jre-alpine AS runtime

# Run as non-root for security
RUN addgroup -S aetherops && adduser -S aetherops -G aetherops

WORKDIR /app
COPY --from=layers /build/dependencies/          ./
COPY --from=layers /build/spring-boot-loader/    ./
COPY --from=layers /build/snapshot-dependencies/ ./
COPY --from=layers /build/application/           ./
RUN chown -R aetherops:aetherops /app
USER aetherops

EXPOSE 8080

# Respect container memory limits and crash fast on OOM
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "org.springframework.boot.loader.launch.JarLauncher"]
