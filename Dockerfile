# 配方起点：Java 21 的运行环境
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/backend-0.0.1-SNAPSHOT.jar app.jar
# 开 8080 这道门
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
