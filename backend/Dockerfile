# ---- Build stage: compile the Spring Boot jar with Maven ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- Run stage: small Java 17 runtime ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/research-assistant-1.0.0.jar app.jar
# Free hosting plans have ~512 MB RAM, so keep the heap small
ENV JAVA_OPTS="-Xmx300m -XX:+UseSerialGC"
ENV TRACES_DIR=/app/traces
EXPOSE 8080
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
