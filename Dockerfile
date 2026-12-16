
# Stage 1: Build the application
FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /workspace

# Copy Maven configuration first to improve build caching
COPY pom.xml .
COPY .mvn/ .mvn/
COPY mvnw .

RUN chmod +x mvnw

# Download dependencies
RUN ./mvnw -B dependency:go-offline

# Copy application source code
COPY src ./src

# Build the Spring Boot JAR
RUN ./mvnw -B clean package -DskipTests


# Stage 2: Run the application
FROM eclipse-temurin:25-jre

WORKDIR /app

# Create a dedicated non-root user
RUN groupadd --system --gid 1001 appgroup \
    && useradd --system --uid 1001 --gid 1001 --no-log-init appuser

# Copy the application JAR and assign ownership
COPY --from=build --chown=1001:1001 /workspace/target/paylink-0.0.1-SNAPSHOT.jar app.jar

# Run the application without root privileges
USER 1001:1001

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
