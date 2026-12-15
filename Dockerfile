FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY src ./src
COPY web ./web
COPY data ./data
RUN mkdir -p out data && javac -encoding UTF-8 -d out src/*.java
EXPOSE 8081
CMD ["sh", "-c", "java -cp out AppServer"]
