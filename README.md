# (AUTH) Spring Boot Starter Template

공통 응답·예외, 보안·JWT, 회원·인증 포함 Spring Boot 스타터

</br>

## Coverage

> [Wiki](https://github.com/KangGyeongGu/spring-boot-starter-template/wiki)

- **공통 인프라**
- **보안 · JWT**
- **WebSocket(STOMP)**
- **회원 · 자사 인증**
- **Refresh Token**
- **소셜 로그인(OAuth2)**
- **테스트 체계**

</br>

## Stack
- Spring Boot 3.5.16
- Java 21
- Gradle
- PostgreSQL
- Flyway
- Spring Security 
- JWT(jjwt 0.12)
- Spring Data JPA
- Spring Data Redis
- WebSocket STOMP

</br>

## Configuration

전략에 따라 .env 주입 및 프로파일 토글 제어를 원칙으로 한다.

### toggles
| 키 | 값 | 동작 |
|---|---|---|
| `AUTH_LOCAL_ENABLED` | `true` / `false` | 자사 로그인(아이디·비밀번호) API. **명시적으로 `true`** 여야 켜진다 |
| `AUTH_SOCIAL_ENABLED` | `true` / `false` | 소셜 로그인(OAuth2) 전체. **명시적으로 `true`** 여야 켜진다 |
| `WEBSOCKET_ENABLED` | `true` / `false` | WebSocket. **미설정 시 켜짐**, 끄려면 `false` |
| `REFRESH_TOKEN_STORE` | `rdb` / `redis` | Refresh Token 저장소. 미설정 시 `rdb` |

</br>

### Social Provier
`AUTH_SOCIAL_ENABLED=true` 인 경우, provider 자격증명은 **채운 것만 등록되고 빈 값은 자동 제외**된다. 

쓰지 않는 provider 는 `client-id` 키를 비워두는 것을 원칙으로 한다.

| provider | 키 |
|---|---|
| Google | `GOOGLE_CLIENT_ID` · `GOOGLE_CLIENT_SECRET` |
| Kakao | `KAKAO_CLIENT_ID` · `KAKAO_CLIENT_SECRET` |
| Naver | `NAVER_CLIENT_ID` · `NAVER_CLIENT_SECRET` |
| GitHub | `GITHUB_CLIENT_ID` · `GITHUB_CLIENT_SECRET` |
