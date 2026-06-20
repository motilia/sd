FROM openjdk:11-jdk-slim
WORKDIR /app
COPY target/chat-service-1.0-SNAPSHOT-jar-with-dependencies.jar app.jar
COPY questions_database.txt questions_database.txt
ENTRYPOINT ["java", "-jar", "app.jar"]
