# Build the NeuroForge Nexus Spring Boot API with Java 21 and Maven.
FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /workspace
COPY main/backend/pom.xml ./pom.xml
COPY main/backend/src ./src
RUN mvn --batch-mode --no-transfer-progress -DskipTests package

# Run the packaged API on a lightweight Java 21 runtime.
FROM eclipse-temurin:21-jre

WORKDIR /app/main/backend
COPY --from=build /workspace/target/nexus-api-0.1.0.jar ./app.jar
COPY main/database/migrations /app/main/database/migrations

ENV PORT=8080
ENV NEUROFORGE_MIGRATIONS_DIR=../database/migrations

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
