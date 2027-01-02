FROM eclipse-temurin:17-jre

WORKDIR /app

COPY backend/auth-service/target/auth-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8090

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
