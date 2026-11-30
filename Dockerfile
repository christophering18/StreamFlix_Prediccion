# Etapa 1: compilar el proyecto Maven y copiar dependencias
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q -DskipTests package dependency:copy-dependencies -DoutputDirectory=target/lib

# Etapa 2: imagen ligera solo con JRE 17 para ejecutar ServidorWeb
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/StreamFlixPrediccion-1.0.jar app.jar
COPY --from=build /app/target/lib ./lib
ENV PORT=8080
EXPOSE 8080
CMD ["java", "-cp", "app.jar:lib/*", "com.streamflix.web.ServidorWeb"]
