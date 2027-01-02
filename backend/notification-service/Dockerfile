FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace

ENV MAVEN_OPTS="-Xms128m -Xmx512m"

COPY backend/notification-service/pom.xml ./pom.xml
COPY backend/notification-service/src ./src

RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /workspace/target/notification-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8084

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
