# ---- Build stage ----
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app

# POMs first: dependency resolution is its own cached layer, re-run only when a pom.xml changes.
COPY pom.xml .
COPY api-contracts/pom.xml api-contracts/
COPY common/pom.xml common/
COPY user-management-service/pom.xml user-management-service/
COPY academic-service/pom.xml academic-service/
COPY question-bank-service/pom.xml question-bank-service/
COPY assessment-service/pom.xml assessment-service/
COPY exam-service/pom.xml exam-service/
COPY report-service/pom.xml report-service/
COPY audit-service/pom.xml audit-service/
COPY web-app/pom.xml web-app/
RUN mvn -q -B dependency:go-offline || true

COPY api-contracts/src api-contracts/src
COPY common/src common/src
COPY user-management-service/src user-management-service/src
COPY academic-service/src academic-service/src
COPY question-bank-service/src question-bank-service/src
COPY assessment-service/src assessment-service/src
COPY exam-service/src exam-service/src
COPY report-service/src report-service/src
COPY audit-service/src audit-service/src
COPY web-app/src web-app/src
RUN mvn -q -B -pl web-app -am clean package -DskipTests

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
ENV TZ=Asia/Kolkata
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /app/web-app/target/infivitt-cbt.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
