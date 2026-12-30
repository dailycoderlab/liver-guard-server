# Stage 1: build online web SPA once on the native build host
FROM --platform=$BUILDPLATFORM node:22-alpine AS web-builder
WORKDIR /web
RUN corepack enable && corepack prepare pnpm@10.30.3 --activate
COPY web/package.json web/pnpm-lock.yaml ./
RUN --mount=type=cache,target=/root/.local/share/pnpm/store \
    pnpm install --frozen-lockfile
COPY web/ ./
RUN pnpm build

# Stage 2: build Spring Boot JAR once on the native build host
FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-21-alpine AS java-builder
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

# Stage 3: target-architecture JRE runtime with bundled web static assets
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=java-builder /build/target/liver-guard-server-*.jar /app/app.jar
COPY --from=web-builder /web/dist /app/static
USER app
EXPOSE 8080
ENV JAVA_OPTS="-Xms128m -Xmx512m -XX:+UseG1GC"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
