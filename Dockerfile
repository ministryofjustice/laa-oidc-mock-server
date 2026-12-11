FROM ghcr.io/ministryofjustice/laa-base-container-images/java:25-corretto-alpine@sha256:23100d9e3a61de0755c19ad8f167cd899bf024e12bc30b2830d4bf386b44a063

EXPOSE 9000
ARG JAR_FILE=build/libs/app.jar
COPY ${JAR_FILE} /app/app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
