FROM node:22-alpine AS frontend
WORKDIR /workspace
COPY frontend-src/package*.json ./frontend-src/
RUN cd frontend-src && npm ci
COPY frontend-src/ ./frontend-src/
RUN cd frontend-src && npm run build

FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY . .
COPY --from=frontend /workspace/src/main/resources/static ./src/main/resources/static
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/target/hirelens-ai-0.0.1-SNAPSHOT.jar app.jar
CMD ["sh", "-c", "java -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
