# ---- Build stage: compile and package the jar ----
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Copy only the build files first so the dependency layer is cached
# and only re-downloaded when pom.xml changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
# Tests need Docker (Testcontainers), so they run in CI, not inside the image build.
RUN ./mvnw -B -q package -DskipTests

# ---- Runtime stage: only a JRE and the jar ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Never run the app as root inside the container.
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /app/target/warehouse-inventory-api-*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
