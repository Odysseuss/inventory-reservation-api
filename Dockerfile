FROM eclipse-temurin:21-jdk-noble AS builder

WORKDIR /app

COPY gradlew build.gradle settings.gradle .
COPY gradle/ gradle/
COPY src/main/ src/main/

RUN --mount=type=cache,target=/root/.gradle \
        ./gradlew bootJar --no-daemon

FROM eclipse-temurin:21-jre-noble AS runner

WORKDIR /app

COPY --from=builder /app/build/libs/inventory-reservation-api-*.jar app.jar

RUN useradd --system --no-create-home api-user

USER api-user
ENTRYPOINT ["java", "-jar", "app.jar"]


