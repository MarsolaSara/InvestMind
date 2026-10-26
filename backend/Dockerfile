FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw \
    && ./mvnw --batch-mode --no-transfer-progress dependency:go-offline

COPY src src
RUN ./mvnw --batch-mode --no-transfer-progress -DskipTests package \
    && cp target/investmind-*.jar app.jar

FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S investmind \
    && adduser -S investmind -G investmind

WORKDIR /app

COPY --from=build --chown=investmind:investmind \
    /workspace/app.jar /app/app.jar

USER investmind

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=5 \
    CMD wget -q -T 3 -O - \
    http://localhost:8080/actuator/health/readiness \
    | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
