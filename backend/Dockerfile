# ---- build stage: compile and package the Spring Boot application
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- runtime stage: small JRE image, non-root user
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S stms && adduser -S stms -G stms
COPY --from=build /app/target/stms-backend.jar app.jar
USER stms
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q UP || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
