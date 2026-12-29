# À construire depuis le dossier hbh : docker build -f backend/Dockerfile .
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY android/core/domain/src/main android/core/domain/src/main
COPY backend backend
RUN cd backend && ./gradlew --no-daemon installDist

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 hbh
COPY --from=build /src/backend/build/install/hbh-backend /opt/hbh
USER 10001
EXPOSE 8080
ENTRYPOINT ["/opt/hbh/bin/hbh-backend"]
