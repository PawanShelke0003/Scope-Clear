# Stage 1: Build React frontend
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY Frontend/package.json Frontend/package-lock.json ./
RUN npm ci
COPY Frontend/ ./
RUN npm run build

# Stage 2: Build Spring Boot jar with bundled static frontend
FROM maven:3.9-eclipse-temurin-17-alpine AS backend
WORKDIR /backend
COPY Backend/ScopeClear/pom.xml ./
RUN mvn dependency:go-offline -B
COPY Backend/ScopeClear/src ./src
COPY --from=frontend /frontend/dist ./src/main/resources/static
RUN mvn clean package -DskipTests -B

# Stage 3: Minimal runtime container (sized for Render 512MB free tier)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=backend /backend/target/scopeclear-*.jar app.jar
USER app
ENV PORT=9090
EXPOSE 9090
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:+UseSerialGC", "-jar", "app.jar"]
