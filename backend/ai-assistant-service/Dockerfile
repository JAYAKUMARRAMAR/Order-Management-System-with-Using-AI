FROM eclipse-temurin:21-jre

WORKDIR /app

COPY backend/ai-assistant-service/target/ai-assistant-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8085

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
