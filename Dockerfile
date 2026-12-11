FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 atelier && mkdir /app/logs && chown atelier /app/logs
COPY --from=build /app/target/atelier-0.0.1-SNAPSHOT.jar app.jar
USER atelier
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
