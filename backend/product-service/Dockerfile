FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

COPY backend/product-service/pom.xml ./pom.xml
COPY backend/product-service/src ./src

RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app

COPY --from=build /workspace/target/product-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
