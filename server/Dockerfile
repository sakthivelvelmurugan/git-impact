FROM eclipse-temurin:21-jre
WORKDIR /app
COPY server/target/server-*.jar app.jar
COPY web/dist/ ./public/
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
