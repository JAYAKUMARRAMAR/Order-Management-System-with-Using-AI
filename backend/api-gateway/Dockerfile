# Stage 1: Build Spring Boot application
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace

COPY backend/api-gateway/pom.xml ./pom.xml
COPY backend/api-gateway/src ./src

RUN mvn -B -DskipTests package

# Stage 2: Run application using lightweight JRE
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /workspace/target/api-gateway-1.0.0.jar app.jar

EXPOSE 8888

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
