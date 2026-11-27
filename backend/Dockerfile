FROM eclipse-temurin:21.0.5_11-jdk-alpine AS build
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src src
RUN ./mvnw -B clean package -DskipTests

FROM eclipse-temurin:21.0.5_11-jre-alpine
RUN addgroup -S bymed && adduser -S bymed -G bymed
WORKDIR /app
COPY --from=build /workspace/target/bymed-logistica-1.0.0.jar app.jar
USER bymed
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
