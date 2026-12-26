# Imagen del backend LogiCode (Spring Boot). Construcción en dos etapas.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
# apt-get upgrade: trae los parches de Ubuntu que la imagen de Temurin aún no incluye (Trivy: glibc y shadow, 6 CVE altos).
# pebble viene en la imagen base, LogiCode no lo usa y su Go trae 5 CVE altos.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/* /usr/bin/pebble
RUN groupadd --system logicode && useradd --system --gid logicode --no-create-home logicode \
  && mkdir -p /var/lib/logicode/files /var/lib/logicode/mail-outbox \
  && chown -R logicode:logicode /var/lib/logicode
COPY --from=build /workspace/target/logicode-backend.jar app.jar
USER logicode
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -Duser.timezone=UTC"
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
