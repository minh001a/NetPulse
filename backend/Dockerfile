
# Stage 1: Build the Spring Boot application.
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Copy Maven wrapper and project configuration.
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .

# Download dependencies first for better build caching.
RUN chmod +x mvnw && ./mvnw dependency:go-offline

# Copy application source code.
COPY src ./src

# Package the application without running tests.
RUN ./mvnw clean package -DskipTests


# Stage 2: Run the application using a smaller JRE image.
FROM eclipse-temurin:21-jre

WORKDIR /app

# Copy the packaged JAR from the build stage.
COPY --from=build /app/target/*.jar app.jar

# Spring Boot listens on port 8080.
EXPOSE 8080

# Start the application.
ENTRYPOINT ["java", "-jar", "app.jar"]
