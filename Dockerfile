# Этап 1: Сборка (используем образ с JDK 25)
FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn clean package -DskipTests

# Этап 2: Запуск (используем JRE 25)
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=builder /app/target/ChatBot-1.0-SNAPSHOT-jar-with-dependencies.jar app.jar
ENTRYPOINT ["java", "--add-opens", "java.base/java.lang=ALL-UNNAMED", "-jar", "app.jar", "tg"]
