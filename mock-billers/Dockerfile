FROM eclipse-temurin:25-jdk
WORKDIR /mock
COPY MockBillers.java .
RUN javac MockBillers.java
EXPOSE 9101 9102 9103
CMD ["java", "-cp", ".", "MockBillers"]