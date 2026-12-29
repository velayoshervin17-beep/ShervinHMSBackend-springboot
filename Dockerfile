# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./pom.xml
COPY src ./src
RUN mvn -B -ntp -DskipTests clean package

FROM eclipse-temurin:21-jre AS runtime
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"

RUN groupadd --system hms && useradd --system --gid hms --home-dir /app --no-create-home hms

WORKDIR /app
COPY --from=build --chown=hms:hms /app/target/hms-0.0.1-SNAPSHOT.jar /app/app.jar

USER hms
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
