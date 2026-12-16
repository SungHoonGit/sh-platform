# 03. 기존 SH Platform 통합 변경 명세

## 1. 통합 원칙

Company Insight는 기존 `sh-platform` 저장소 안에 추가하는 독립 배포 모듈이다. 별도 Repository, 별도 Nginx, 별도 Auth 서버, 신규 Spring Cloud 인프라는 만들지 않는다.

기존 저장소의 `AGENTS.md` 및 인프라 SSOT를 우선하며, 이 문서는 변경 후보 파일을 명시한다. OpenCode는 작업 전에 실제 최신 파일을 읽고 구조가 달라졌으면 문서를 먼저 보정한다.

## 2. 추가할 디렉터리

```text
modules/company-insight/
├── backend/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── java/com/shplatform/companyinsight/
│       └── resources/application.yml
└── frontend/
    ├── package.json
    ├── vite.config.ts
    └── src/
```

기존 Scraper/Resume처럼 프론트 빌드 결과를 Boot JAR의 `static/`에 포함할지 우선 검토한다. 기존 배포 및 직접 접속 흐름과 맞으면 동일한 `copyFrontendDist` 패턴을 재사용한다.

## 3. Gradle 변경

`settings.gradle.kts`에 다음 모듈을 추가한다.

```kotlin
include("modules:company-insight:backend")
```

신규 `modules/company-insight/backend/build.gradle.kts`는 기존 백엔드의 공통 패턴을 따른다.

- `id("org.springframework.boot")`
- `implementation(project(":common"))`
- Web, Data JPA, Validation, Actuator
- Micrometer Prometheus Registry
- Springdoc OpenAPI
- MariaDB JDBC Driver
- 테스트는 기존 JUnit 5 / Spring Boot Test 규칙
- Java 21 및 Spring Boot 3.4.4는 루트 Gradle 설정을 상속

프론트엔드를 JAR에 포함한다면 Scraper/Resume의 `copyFrontendDist` 구현을 그대로 읽고 재사용한다. Vite `base`는 `/company/` 경로에서 정적 파일이 정상 로드되도록 설정한다.

## 4. 애플리케이션 설정

권장 기본값:

```yaml
server:
  port: 8083

spring:
  application:
    name: company-insight-platform
  datasource:
    url: ${COMPANY_DB_URL}
    username: ${COMPANY_DB_USERNAME}
    password: ${COMPANY_DB_PASSWORD}
```

주의:

- 실제 운영 DB URL/계정/비밀번호를 YAML에 직접 쓰지 않는다.
- 기존 서비스의 DB 연결/프로파일/Swagger 설정을 확인하고 필요한 항목만 맞춘다.
- Nginx가 `/company/` Prefix를 제거하고 8083에 전달하는 패턴이므로 기존 Prefix 서비스와 같은 방식으로 구성한다.
- `server.servlet.context-path=/company`를 중복 설정하지 않는다. Prefix strip 여부를 실제 Nginx 설정에서 확인한다.
- Swagger URL은 `/company/v3/api-docs`를 사용하도록 기존 Scraper/Resume 설정 패턴을 참고한다.

## 5. 인프라 SSOT 변경

`infra/services.yml`에 신규 서비스 항목을 추가한다.

```yaml
  - name: company-insight
    port: 8083
    description: SH Platform Company Insight Service
    routing: prefix
    prefix: /company
```

그 후 아래 명령으로 생성물을 갱신한다.

```bash
python scripts/render_config.py
python scripts/render_config.py --check
```

예상 생성/갱신 결과:

- `infra/generated/prometheus.yml`
- `infra/generated/promtail-config.yaml`
- `infra/generated/systemd/sh-platform-company-insight.service`
- `infra/nginx/sh-platform.conf`의 자동 생성 영역

생성된 파일을 직접 수정하지 않는다. 원본은 `infra/services.yml`이다.

## 6. 포트 및 URL

| 종류 | 값 |
|---|---|
| 내부 포트 | 8083 (배포 전 `ss -ltnp`로 확인) |
| 외부 Prefix | `/company/` |
| 화면 | `https://sunghoonyk.duckdns.org/company/` |
| API 예시 | `https://sunghoonyk.duckdns.org/company/api/v1/companies` |
| Swagger 예시 | `https://sunghoonyk.duckdns.org/company/swagger-ui/index.html` |

기존 URL Prefix 기반 구조를 유지한다. `company.sunghoonyk.duckdns.org` 같은 서브도메인은 초기 범위에서 제외한다.

## 7. DB 분리

기존 DB VM의 MariaDB 서버를 재사용하되, 신규 논리 DB를 만든다.

- DB 이름: `company_insight`
- 런타임 DB 계정: 신규 전용 계정 권장
- 권한: `company_insight` 내 필요한 DML만 부여
- DDL 배포 계정: 가능하면 런타임 계정과 분리
- 기존 `sh_pass`, `scraper_platform`, `resume_platform` 테이블을 직접 조인하지 않는다.
- 사용자 인증이 필요하면 기존 JWT를 검증하고 필요한 사용자 식별자만 사용한다.

DDL 파일 권장 위치:

```text
docs/company-insight/
├── ddl-company-insight-v1.sql
├── ddl-company-insight-v2.sql
└── ...
```

실제 DB명/계정/권한/백업 포함 여부를 운영 전 확인한다. 대규모 원천 CSV는 운영 테이블에 바로 적재하지 말고 staging 및 검증 후 반영한다.

## 8. 인증/공통 모듈 연동

- 신규 Auth/OAuth2/JWT 발급 구현 금지.
- 기존 `common`의 JWT 검증·Security 설정과 Scraper/Resume의 인증 패턴을 먼저 읽는다.
- 기업 검색/상세/지도 조회는 공개 데이터 기반으로 공개 API를 우선 검토한다.
- 관심기업 저장, 개인화, 관리자 수집 실행 API는 기존 JWT/권한 검증을 적용한다.
- 프론트엔드의 기존 로그인 세션/토큰 전달 방식과 동일한 패턴을 사용한다.
- `common` 전체를 무조건 사용하지 말고 필요한 공통 코드만 의존한다.

## 9. 프론트엔드/플랫폼 메뉴 연동

초기에는 `https://sunghoonyk.duckdns.org/company/` 직접 진입으로 동작을 검증한다.

이후 Platform Shell 메뉴에 기업정보 항목을 추가한다. 현재 메뉴가 DB 기반 API에서 조회되는 구조이므로 프론트에 메뉴 배열을 하드코딩하지 않는다. 메뉴 관리 기능/DDL과 기존 `GET /api/v1/menus` 흐름을 먼저 확인한다.

기존 채용공고 상세나 이력서 서비스에서 회사명 클릭 시 `/company/companies/{id}`로 이동하는 연결은 기업 마스터 데이터 연결이 검증된 이후 적용한다.

## 10. 배포 Workflow 변경

현재 `.github/workflows/deploy-backend.yml`은 `modules/**` 변경을 감지하고 전체 백엔드를 빌드/배포한다. 새 서비스 추가 시 아래 항목을 반영한다.

1. Company Insight frontend `npm install`/`npm run build`를 백엔드 빌드 전에 실행
2. Gradle `:modules:company-insight:backend:build` 추가
3. `builds/sh-platform-company-insight.jar`로 복사
4. `docs/company-insight/ddl-company-insight-vN.sql` 실행 단계 추가
5. 생성된 systemd 유닛을 서버에 복사하고 `daemon-reload`
6. 기존 서비스 재시작 목록에 신규 서비스 포함 또는 안전한 개별 재시작 방식 적용
7. Nginx 설정 복사, `nginx -t`, reload
8. `/company/actuator/health` 내부/외부 확인
9. Swagger 및 대표 API Smoke Test

주의: 현재 Workflow가 모든 모듈을 한 번에 배포하므로 기존 서비스의 배포 영향과 중단 시간을 검토한다. 새 서비스 추가만으로 기존 모든 서비스가 불필요하게 재시작되지 않도록 최소 영향 배포를 검토하되, 현재 검증된 운영 방식을 깨지 않는다.

## 11. 리소스 및 운영 주의

기존 WEB/WAS는 2 OCPU / 12GB ARM64 환경으로 README에 기록되어 있다. 기존 Spring Boot 프로세스와 Prometheus/Grafana 등 모니터링이 이미 동작하므로, 신규 JVM을 추가하기 전에 실제 메모리/CPU 여유를 확인한다.

배포 전 확인:

```bash
free -h
uptime
ps -eo pid,rss,cmd --sort=-rss | head -20
ss -ltnp | grep ':8083'
```

- systemd 생성 템플릿은 JVM 메모리 상한을 지정한다. 신규 프로세스의 실제 사용량을 확인한다.
- 국민연금 CSV 전체 파일을 JVM 메모리에 통째로 적재하지 않는다.
- 동기 HTTP 요청에서 전국 데이터 수집을 수행하지 않는다.
- 외부 API 동시 호출 수와 배치 chunk size를 제한한다.
- 운영 DB 백업 스크립트가 새 DB를 포함하는지 확인한다. 백업 대상 DB 목록이 고정이면 신규 DB를 추가한다.

## 12. 서브도메인 재검토 조건

다음 조건이 생기면 서브도메인을 검토한다.

- 기업정보 서비스를 독립 제품/브랜드로 운영할 필요가 있음
- 별도 프론트엔드 호스팅 또는 별도 배포 인프라가 필요함
- DuckDNS 또는 실제 도메인에서 DNS 레코드와 인증서를 별도로 관리할 준비가 됨
- 인증 쿠키, CORS, CSP, OAuth Redirect URI, SSL 인증서 SAN을 검토함

현재는 기존 HTTPS 도메인 + Nginx Prefix(`/company`)를 재사용하는 것이 가장 단순하고 안전하다.

