# Build stage: reproducible jar from the Maven wrapper.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp -q dependency:go-offline
COPY src src
RUN ./mvnw -B -ntp -q package -DskipTests

# Runtime stage: JRE only, non-root user.
FROM eclipse-temurin:25-jre
RUN groupadd --system acciora && useradd --system --gid acciora --no-create-home acciora
WORKDIR /app
COPY --from=build /workspace/target/backend-*.jar app.jar
USER acciora
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
