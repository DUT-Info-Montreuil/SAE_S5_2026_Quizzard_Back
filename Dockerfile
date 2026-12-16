# Image du back Quizzard (Java 25 / Spring Boot 4.1).
# Les tests ne sont pas relancés ici : la CI a déjà fait ./mvnw verify avant de construire l'image.

FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

FROM eclipse-temurin:25-jre
LABEL org.opencontainers.image.source="https://github.com/DUT-Info-Montreuil/SAE_S5_2026_Quizzard_Back"
# Utilisateur sans droits + dossier des PDF importés (monté en volume, cf. compose.ref.yaml)
RUN useradd --system --uid 10001 quizzard \
    && mkdir -p /data/stockage \
    && chown quizzard /data/stockage
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER quizzard
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
