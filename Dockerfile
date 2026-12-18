# ---------- Etapa 1: compilar o jar ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Primeiro só o que define as dependências: enquanto o pom.xml não mudar,
# o Docker reaproveita esta camada e não baixa tudo de novo a cada deploy.
COPY mvnw pom.xml ./
COPY .mvn .mvn
# Windows grava o mvnw com quebra de linha CRLF, e o Linux recusa ("bad interpreter").
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN ./mvnw -B dependency:go-offline

COPY src src
# Sem os testes: os *IT usam Testcontainers e precisam do Docker, que não existe
# dentro de um "docker build". Rode os testes no seu computador ou em um CI.
RUN ./mvnw -B package -DskipTests

# ---------- Etapa 2: imagem final, só com o necessário para executar ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Não roda como root: se alguém explorar uma falha, o estrago dentro do container é menor.
RUN useradd --system --create-home --uid 1001 appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser

# O plano gratuito da Render tem 512 MB de RAM: limita o heap e usa o coletor mais econômico.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"

# A Render define PORT (padrão 10000) e a aplicação lê com server.port=${PORT:8080}.
EXPOSE 10000

# "exec" faz o java virar o processo principal e receber o sinal de desligamento (SIGTERM),
# o que permite encerrar a aplicação de forma ordenada a cada novo deploy.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]