# Build lancé DEPUIS LA RACINE du repo, pour inclure le contrat gRPC proto/ :
#   docker build -f order-service/Dockerfile -t order-service:dev .

# Étape 1 : Compilation (Build)
# JDK Ubuntu (pas Alpine) : les binaires protoc téléchargés par Gradle sont liés à glibc
FROM eclipse-temurin:17-jdk AS builder

# Même arborescence que le repo : build.gradle lit le contrat dans ../proto
WORKDIR /app
COPY proto proto
WORKDIR /app/order-service

# 1. Copie des scripts Gradle
COPY order-service/gradlew .
COPY order-service/gradle gradle
COPY order-service/build.gradle order-service/settings.gradle ./

# Donner les droits d'exécution au wrapper Gradle
RUN chmod +x ./gradlew

# 2. Téléchargement des dépendances en amont (permet d'utiliser le cache Docker)
RUN ./gradlew dependencies --no-daemon || true

# 3. Copie du code source et génération du JAR (en ignorant les tests pour aller plus vite)
COPY order-service/src src
RUN ./gradlew bootJar --no-daemon -x test

# Étape 2 : Exécution (Runtime)
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Sécurité : Création et utilisation d'un utilisateur non-root
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Copie du JAR produit lors de l'étape de build
COPY --from=builder /app/order-service/build/libs/*.jar app.jar

# Port exposé par l'application Spring Boot
# Dans le conteneur, le service écoute sur 8080 (voir server.port)
ENV SERVER_PORT=8080
EXPOSE 8080

# Options JVM (gestion de la mémoire conteneurisée) et lancement de l'application
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
