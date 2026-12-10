# --- build ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# --- runtime ---
FROM eclipse-temurin:21-jre
ENV TZ=America/Lima JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
RUN useradd -r -u 1001 oms && mkdir -p /data/uploads && chown -R oms /data
USER oms
WORKDIR /app
COPY --from=build /src/target/oms.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
