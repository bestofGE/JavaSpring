# 🚀 빠른 시작 가이드

## 1분 안에 실행하기

### 필수 요구사항
- ☕ **Java 11** 이상
- 🌐 최신 웹 브라우저 (Chrome, Firefox, Edge)

### 실행 방법

#### Windows
```bash
start.bat
```

#### Mac/Linux
```bash
chmod +x start.sh
./start.sh
```

#### 수동 실행
```bash
# Maven
mvn spring-boot:run

# Gradle
./gradlew bootRun
```

### 접속
브라우저에서 열기:
```
http://localhost:8080
```

## 사용 방법

### 👨‍🎓 학생으로 사용하기

1. **강의 ID 입력**: 예) `LECTURE-2025-001`
2. **화면 공유 시작** 버튼 클릭
3. 공유할 화면 선택
4. 피드백 버튼 클릭:
   - 👍 좋아요
   - 🤔 모르겠어요
   - ❓ 질문 있어요
   - 🤯 어려워요

### 👨‍🏫 교수자로 사용하기

1. 브라우저 **새 탭**에서 `http://localhost:8080` 접속
2. 오른쪽 **교수자 대시보드**에서 실시간 피드백 확인
3. 학생이 보낸 피드백이 자동으로 표시됨

## 테스트 시나리오

### 로컬 테스트 (혼자서)
1. 브라우저에서 탭 2개 열기
2. 첫 번째 탭: 학생 화면
3. 두 번째 탭: 교수자 대시보드
4. 첫 번째 탭에서 피드백 전송
5. 두 번째 탭에서 실시간 확인 ✨

### 다중 사용자 테스트
1. 서버 한 대 실행
2. 여러 클라이언트에서 접속
3. 모든 피드백이 모든 교수자에게 전송됨

## 문제 해결

### Java가 설치되지 않았을 때
```bash
# 확인
java -version

# 설치 (Ubuntu/Debian)
sudo apt install openjdk-11-jdk

# 설치 (Mac)
brew install openjdk@11
```

### 포트 8080이 이미 사용 중일 때
`src/main/resources/application.yml` 수정:
```yaml
server:
  port: 9090  # 다른 포트로 변경
```

### 화면 공유가 안 될 때
- ✅ Chrome/Firefox/Edge 최신 버전 사용
- ✅ `localhost` 또는 HTTPS 사용
- ✅ 브라우저 권한 허용

## 로그 확인

### 콘솔 로그
터미널에서 실시간 로그 확인

### 파일 로그
```bash
tail -f logs/feedback-system.log
```

## 종료

터미널에서 `Ctrl + C`

## 다음 단계

- 📖 [README.md](README.md) - 전체 문서
- 🏗️ [ARCHITECTURE.md](ARCHITECTURE.md) - 아키텍처 설명
- 🔄 [CHANGES.md](CHANGES.md) - 변경 사항

---

**즐거운 피드백 수집 되세요! 🎉**
