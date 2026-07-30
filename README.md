# newspeaking-be-api Backup

최신 뉴스 기반 AI 프리토킹 연습 플랫폼 WAS Application

Origin Organization: [SSAFY-13th-2nd-semester-specialization](https://github.com/SSAFY-13th-2nd-semester-specialization)

## 기술 스택

- Java 21, Spring Boot 3.5.16, Gradle
- Spring Data JPA, PostgreSQL, Flyway
- Spring Security, JWT, OAuth2 
- Redis (Streams, Lettuce), ShedLock
- Resilience4j
- AWS SDK, MinIO

## 구현 범위

### 비동기 채점

- 요청 접수 및 폴링 조회 계약
- Redis Streams 컨슈머 그룹 작업 큐

### 오디오 처리

- 오브젝트 스토리지(S3)에 원본 보관
- 채점 완료 후 아카이빙 처리

### 신뢰성

- PEL 잔류 메시지 회수·재전달
- 한도 초과 시 DLQ 격리 후 FAILED 확정
- AI 호출 내결함성 보장 (Retry · CircuitBreaker · fallback)