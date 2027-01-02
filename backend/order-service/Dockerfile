FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /workspace

ENV MAVEN_OPTS="-Xms128m -Xmx512m"

COPY backend/order-service/pom.xml ./pom.xml
COPY backend/order-service/src ./src

RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /workspace/target/order-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8083

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
