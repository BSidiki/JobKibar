# Image de production de l'API. Les tests ne sont pas exécutés ici : lancer « mvnw clean verify » avant de livrer.
FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src/main src/main
RUN mvn -B -q package -Dmaven.test.skip=true

FROM eclipse-temurin:21.0.13.1_2-jre-alpine
RUN addgroup -S jobkibar && adduser -S -G jobkibar jobkibar
COPY --from=build /build/target/jobkibar-api.jar /app/jobkibar-api.jar
USER jobkibar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/jobkibar-api.jar"]
