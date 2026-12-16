# Etapa 1: compilar. No hace falta tener Java ni Maven en la PC.
FROM maven:3.9-eclipse-temurin-21 AS compilar
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# Etapa 2: imagen final, solo con Java y la aplicación.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -S festiva
COPY --from=compilar /app/target/app.jar app.jar
USER festiva
EXPOSE 8080
# inetaddr.ttl: un contenedor reiniciado puede cambiar de IP; así se vuelve a buscar cada 5 s
ENTRYPOINT ["java", "-Dsun.net.inetaddr.ttl=5", "-jar", "app.jar"]
