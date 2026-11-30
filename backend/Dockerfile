# Two stages: build the jar with Maven, then run it on a small JRE-only image.
# Tests are not run here (they need PostgreSQL); run them locally with `mvnw test` before pushing.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
# Download dependencies in their own layer, so rebuilds after a code change skip this step.
RUN mvn -B -q dependency:go-offline || true
COPY src src
RUN mvn -B -q -DskipTests package && cp target/vit-connect-backend-*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /build/app.jar app.jar
USER app
# Tuned for small free-plan containers (512 MB RAM, 0.1 CPU). Measured with these limits: ~290 MB in use,
# ~110 s to start. SerialGC and C1-only JIT (TieredStopAtLevel=1) use less memory and start faster.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -XX:ReservedCodeCacheSize=64m -XX:MaxMetaspaceSize=160m"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
