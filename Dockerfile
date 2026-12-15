FROM eclipse-temurin:21-jdk
WORKDIR /app
RUN mkdir -p /app/lib out data && \
    curl -fsSL https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar -o /app/lib/postgresql.jar
COPY src ./src
COPY web ./web
COPY data ./data
RUN javac -encoding UTF-8 -cp /app/lib/postgresql.jar -d out src/*.java
EXPOSE 8081
CMD ["sh", "-c", "java -cp out:/app/lib/postgresql.jar AppServer"]
