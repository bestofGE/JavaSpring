#!/bin/bash

echo "=========================================="
echo "실시간 강의 피드백 시스템 시작"
echo "=========================================="
echo ""

# Java 버전 확인
if ! command -v java &> /dev/null; then
    echo "❌ Java가 설치되어 있지 않습니다."
    echo "Java 11 이상을 설치해주세요."
    exit 1
fi

echo "✅ Java 버전:"
java -version
echo ""

# Maven 확인
if [ -f "mvnw" ]; then
    echo "📦 Maven Wrapper를 사용합니다..."
    ./mvnw clean spring-boot:run
elif command -v mvn &> /dev/null; then
    echo "📦 시스템 Maven을 사용합니다..."
    mvn clean spring-boot:run
elif [ -f "gradlew" ]; then
    echo "📦 Gradle Wrapper를 사용합니다..."
    ./gradlew bootRun
elif command -v gradle &> /dev/null; then
    echo "📦 시스템 Gradle을 사용합니다..."
    gradle bootRun
else
    echo "❌ Maven 또는 Gradle이 설치되어 있지 않습니다."
    exit 1
fi
