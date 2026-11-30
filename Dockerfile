FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY pom.xml mvnw ./
COPY .mvn/wrapper/maven-wrapper.properties .mvn/wrapper/
COPY src ./src
RUN sh ./mvnw -B -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN install -d -o 10001 -g 10001 /app/uploads
COPY --from=build /build/target/FileShare-0.0.1-SNAPSHOT.jar ./fileshare.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/fileshare.jar"]
