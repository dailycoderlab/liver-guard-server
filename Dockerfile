# Stage 1: build once on the native build host (Spring Boot JAR is architecture-independent)
FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build
ARG MAVEN_MIRROR_URL=""

COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    if [ -n "$MAVEN_MIRROR_URL" ]; then \
      mkdir -p /root/.m2 && \
      printf '<settings><mirrors><mirror><id>ci-mirror</id><mirrorOf>central</mirrorOf><url>%s</url></mirror></mirrors></settings>\n' "$MAVEN_MIRROR_URL" > /tmp/settings.xml && \
      mvn -B -s /tmp/settings.xml -DskipTests package; \
    else \
      mvn -B -DskipTests package; \
    fi

# Stage 2: target-architecture JRE runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=builder /build/target/liver-guard-server-*.jar /app/app.jar
USER app
EXPOSE 8080
ENV JAVA_OPTS="-Xms128m -Xmx512m -XX:+UseG1GC"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
