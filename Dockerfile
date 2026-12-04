# --- 1. Aşama: Uygulamayı derle (JDK gerekir) ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Gradle dosyalarını ve kaynak kodu imajın içine kopyala
COPY gradlew .
COPY gradle gradle
COPY build.gradle settings.gradle ./
COPY src src

# Çalıştırılabilir jar'ı üret. Gradle yanında "-plain.jar" da üretir, onu siliyoruz
# ki bir sonraki aşamada tek jar kalsın.
RUN chmod +x gradlew && ./gradlew bootJar --no-daemon && rm -f build/libs/*-plain.jar

# --- 2. Aşama: Sadece çalıştırmak için küçük imaj (JRE yeterli) ---
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]