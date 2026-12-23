# ---------- Estágio de build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# ---------- Estágio de execução ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Executa a aplicação com usuário sem privilégios (não-root).
RUN groupadd --system app && useradd --system --gid app --no-create-home app

COPY --from=build /app/target/*.jar app.jar
RUN chown app:app /app/app.jar

USER app

EXPOSE 8080

# JAVA_OPTS é definido no docker-compose.yaml (ex.: limites de memória).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
