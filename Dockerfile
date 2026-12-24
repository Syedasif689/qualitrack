
# ==========================================
# QUALITRACK - DOCKER BUILD
# Java 25 + Maven + SonarScanner CLI
# ==========================================

# Stage 1: Build Spring Boot application
FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

COPY qualitrack-backend/pom.xml .
COPY qualitrack-backend/src ./src

RUN mvn -B clean package -DskipTests


# Stage 2: Runtime
FROM eclipse-temurin:25-jre

WORKDIR /app

# Install required utilities and SonarScanner CLI
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/*

ARG SONAR_SCANNER_VERSION=7.0.1.4817

RUN curl -fsSL \
    "https://binaries.sonarsource.com/Distribution/sonar-scanner-cli/sonar-scanner-cli-${SONAR_SCANNER_VERSION}-linux-x64.zip" \
    -o /tmp/sonar-scanner.zip \
    && unzip /tmp/sonar-scanner.zip -d /opt \
    && rm /tmp/sonar-scanner.zip \
    && ln -s /opt/sonar-scanner-${SONAR_SCANNER_VERSION}-linux-x64/bin/sonar-scanner /usr/local/bin/sonar-scanner

# Copy application JAR
COPY --from=build /app/target/*.jar app.jar

# Render port
EXPOSE 8080

ENV SONAR_SCANNER_COMMAND=sonar-scanner

ENTRYPOINT ["sh", "-c", "java -Dserver.address=0.0.0.0 -Dserver.port=${PORT:-8080} -jar app.jar"]
