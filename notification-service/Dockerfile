# Build lancé DEPUIS LA RACINE du repo, comme les deux autres services :
#   docker build -f notification-service/Dockerfile -t notification-service:dev .
# (pas de gRPC ici, donc pas besoin de proto/)

# Étape 1 : Compilation (Build)
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /app/notification-service

# 1. Copie des scripts Gradle
COPY notification-service/gradlew .
COPY notification-service/gradle gradle
COPY notification-service/build.gradle notification-service/settings.gradle ./

# Donner les droits d'exécution au wrapper Gradle
RUN chmod +x ./gradlew

# 2. Téléchargement des dépendances en amont (permet d'utiliser le cache Docker)
RUN ./gradlew dependencies --no-daemon || true

# 3. Copie du code source et génération du JAR (en ignorant les tests pour aller plus vite)
COPY notification-service/src src
RUN ./gradlew bootJar --no-daemon -x test

# Étape 2 : Exécution (Runtime)
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Sécurité : Création et utilisation d'un utilisateur non-root
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Copie du JAR produit lors de l'étape de build
COPY --from=builder /app/notification-service/build/libs/*.jar app.jar

# Port exposé par l'application Spring Boot
# Dans le conteneur, le service écoute sur 8080 (voir server.port)
ENV SERVER_PORT=8080
EXPOSE 8080

# Options JVM (gestion de la mémoire conteneurisée) et lancement de l'application
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
