
FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY backend/src ./backend/src
COPY frontend ./frontend

RUN mkdir -p out && javac -encoding UTF-8 -d out backend/src/toc/*.java

EXPOSE 10000

CMD ["sh", "-c", "java -cp out toc.Server ${PORT:-10000} /app/frontend"]
