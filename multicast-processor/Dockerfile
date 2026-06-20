FROM openjdk:11-jdk-slim
WORKDIR /app
COPY target/multicast-processor-1.0-SNAPSHOT-jar-with-dependencies.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
