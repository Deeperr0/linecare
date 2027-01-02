# 1. Build the page. The values are public: they only name the Firebase project.
FROM docker.io/library/node:22-slim AS page
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json frontend/.npmrc ./
RUN npm ci
COPY frontend/ ./
ARG VITE_FIREBASE_API_KEY
ARG VITE_FIREBASE_PROJECT_ID
ARG VITE_VIEWER_EMAIL
ARG VITE_VIEWER_PASSWORD
RUN npm run build

# 2. Build the server and pack the page into it. Tests ran before, in CI.
FROM docker.io/library/eclipse-temurin:25-jdk AS server
WORKDIR /app/backend
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
COPY backend/src/main src/main
COPY --from=page /app/backend/src/main/resources/static src/main/resources/static
RUN ./mvnw -q -B -Dmaven.test.skip=true package

RUN java -Djarmode=tools -jar target/linecare-backend-0.0.1-SNAPSHOT.jar extract --destination /out

# 3. Only Java and the finished app, without build tools or source code.
FROM docker.io/library/eclipse-temurin:25-jre
WORKDIR /app
COPY --from=server /out ./
ENV SPRING_PROFILES_ACTIVE=cloud
# Start once during the build and write down what Java loaded. Real starts reuse
# that and are much faster. The made-up address means no real database is used.
RUN GCP_PROJECT_ID=build FIRESTORE_EMULATOR_HOST=127.0.0.1:1 \
  java -XX:AOTCacheOutput=app.aot -Dspring.context.exit=onRefresh -jar linecare-backend-0.0.1-SNAPSHOT.jar
RUN useradd --system --no-create-home linecare
USER linecare
ENTRYPOINT ["java", "-XX:AOTCache=app.aot", "-XX:MaxRAMPercentage=70", "-jar", "linecare-backend-0.0.1-SNAPSHOT.jar"]
