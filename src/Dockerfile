# Сборка проекта
FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /app
# Копируем pom.xml для кеширования зависимостей
COPY pom.xml .
RUN mvn dependency:go-offline
# Копируем исходный код и собираем
COPY src ./src
RUN mvn clean package -DskipTests

# Запуск
FROM eclipse-temurin:25-jre
WORKDIR /app
# Копируем собранный jar-файл
COPY --from=builder /app/target/*.jar app.jar
# Запускаем бота
ENTRYPOINT ["java", "-jar", "app.jar"]