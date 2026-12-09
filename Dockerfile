# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY src src
# The cache mount keeps Maven and the dependencies between builds without putting them in a layer.
# Tests are not run here: ./mvnw test runs them, and the image build stays fast.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q -DskipTests package && cp target/itadaki-*.jar app.jar

FROM eclipse-temurin:25-jre
RUN useradd --system --home-dir /app itadaki \
    && mkdir -p /app/data \
    && chown -R itadaki:itadaki /app
WORKDIR /app
COPY --from=build --chown=itadaki:itadaki /workspace/app.jar app.jar
USER itadaki
# jdbc:h2:file:./data/itadaki resolves to /app/data, where compose mounts the volume.
VOLUME /app/data
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
