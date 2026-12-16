# Company Insight — SH Platform 통합 개발 문서

- 작성일: 2026-12-15
- 대상 저장소: `SungHoonGit/sh-platform`
- 문서 버전: v2 (기존 SH Platform 소스 구조 분석 반영)
- 목적: 취업·이력서 플랫폼에 기업 검색, 지도, 재무 및 고용 추이 정보를 제공하는 독립 배포형 서비스 추가

## 핵심 결정

1. **별도 Git Repository를 만들지 않는다.** 기존 `sh-platform` Monorepo에 `modules/company-insight`를 추가한다.
2. **별도 Spring Boot 프로세스로 배포한다.** 기존 서비스와 프로세스·DB를 분리하되 `common` 라이브러리와 기존 배포 체계를 재사용한다.
3. **초기에는 서브도메인을 만들지 않는다.** 기존 Nginx 경로 라우팅 패턴에 맞춰 `https://sunghoonyk.duckdns.org/company/`로 제공한다.
4. **기존 인증을 재구현하지 않는다.** SH Auth/JWT 및 `common`의 인증 관련 구현을 조사해 재사용한다.
5. **기업정보 DB는 논리적으로 분리한다.** 기존 MariaDB 서버에 `company_insight` 데이터베이스를 별도로 만들고 전용 계정을 사용한다.
6. **외부 공공데이터는 브라우저에서 직접 호출하지 않는다.** 서버 측 수집·정제·저장 후 서비스 API로 제공한다.
7. **데이터 매칭 POC를 먼저 한다.** 사업자등록번호와 법인등록번호 연결이 확인되기 전에는 재무정보를 회사에 자동 연결하지 않는다.

## 기존 SH Platform에서 확인한 사실

| 항목 | 현재 저장소 기준 |
|---|---|
| 저장소 | Monorepo + Gradle Multi-Module |
| Java | 21 |
| Spring Boot | 3.4.4 |
| Gradle | Kotlin DSL |
| 기존 서비스 포트 | Auth 8080 / Scraper 8081 / Resume 8082 |
| 공통 모듈 | `common/` (`:common`) |
| 프론트엔드 | React + Vite + TypeScript |
| DB | 별도 DB VM의 MariaDB 10.11 계열 |
| WEB/WAS | Oracle Cloud VM, Nginx + Spring Boot 프로세스 |
| 배포 | GitHub Actions → SSH → 서버 빌드/배포 및 systemd |
| 라우팅 | Nginx 경로 Prefix (`/scraper`, `/resume`) |
| 인프라 SSOT | `infra/services.yml` + `scripts/render_config.py` |

위 항목은 공개 저장소를 2026-12-15 기준으로 확인한 내용이다. 개발 시작 시 OpenCode가 `master` 최신 커밋을 다시 확인해야 한다.

## 문서 목록

- `docs/plans/041-261216-company-insight-platform-design.md` — 요구사항, 전체 아키텍처, 데이터 모델, API, 단계별 개발 범위 (본 문서)
- `docs/plans/042-261216-company-insight-data-sources-design.md` — 데이터 제공기관, API/파일 유형, 실제 데이터 제약, 검증 항목
- `docs/plans/043-261216-company-insight-integration-design.md` — 기존 저장소에서 변경할 파일과 배포·라우팅·인증·DB 통합 방법
- `docs/guides/012-261216-company-insight-opencode-start-guide.md` — OpenCode에 전달할 단계별 프롬프트 및 개발 규칙
- `docs/security/company-insight-secret-remediation.md` — 공개 저장소에서 확인된 인증정보 노출 대응

## 개발 시작 전 필수 확인

- [ ] `docs/security/company-insight-secret-remediation.md`의 DB 인증정보 교체 및 Git 이력 정리
- [ ] API별 활용신청 승인 상태와 실제 인증키 발급 상태 확인
- [ ] 국민연금 CSV 원본을 다운로드해 사업자등록번호 전체 값과 필드를 확인
- [ ] 금융위원회 재무정보 API가 조회 가능한 기업 표본 확인
- [ ] 사업자등록번호 ↔ 법인등록번호 연결 전략 검증
- [ ] 현재 `AGENTS.md`, `infra/services.yml`, 배포 Workflow 최신 상태 재확인

## 빠른 시작

1. ZIP 압축을 풀고 문서를 기존 저장소의 `docs/plans/` 검토 자료로 복사한다.
2. `docs/guides/012-261216-company-insight-opencode-start-guide.md`의 0단계 분석 프롬프트부터 OpenCode에 전달한다.
3. 기존 `AGENTS.md`를 준수하면서 설계 문서와 실제 코드 사이의 차이를 먼저 확인한다.
4. 데이터 POC를 통과한 뒤 신규 모듈 구현을 시작한다.

> 이 패키지는 설계 초안이다. 기존 저장소에 직접 커밋하거나 운영 서버를 변경한 결과물이 아니다.


---

## 상세 설계 (from v2 RFP)

## 1. 문서 목적

SH Platform에 기업 검색·지도·재무·고용 흐름 분석 기능을 추가한다. 사용자는 채용공고나 이력서를 탐색하는 과정에서 회사를 조회하고, 공개·허용된 데이터에 근거해 기업의 규모와 변화 추이를 확인할 수 있어야 한다.

핵심 가치는 기업 평점이나 주관적 리뷰가 아니라 **출처가 명확한 기업 데이터와 시계열 지표를 제공하는 것**이다.

## 2. 기존 플랫폼 분석 결과 및 설계 결정

현재 저장소는 Monorepo + Gradle Multi-Module이며, 각 서비스는 독립 Spring Boot 프로세스로 배포된다. `common`을 공통 라이브러리로 사용하고 Nginx가 URL Prefix를 기준으로 각 포트에 전달한다. `infra/services.yml`은 Prometheus, Promtail, systemd, Nginx 설정 생성의 단일 원본이다.

따라서 Company Insight는 기존 저장소와 운영 패턴에 맞춰 아래 구조로 추가한다.

| 결정 항목 | 결정 |
|---|---|
| Git 저장소 | 기존 `sh-platform` 유지 |
| Gradle 모듈 | `:modules:company-insight:backend` 추가 |
| Backend | 별도 Spring Boot 애플리케이션, Java 21 / Boot 3.4.4 기준 |
| Frontend | `modules/company-insight/frontend` React/Vite 앱 |
| 공통 코드 | 필요한 범위에서 `implementation(project(":common"))` |
| 포트 | 8083 제안 (실서버 포트 사용 여부 먼저 확인) |
| URL Prefix | `/company` |
| DB | 기존 MariaDB 서버에 별도 `company_insight` DB |
| 배포 | 기존 GitHub Actions / SSH / systemd / Nginx 생성 방식 재사용 |
| 도메인 | 초기는 기존 도메인의 `/company/`; 서브도메인은 보류 |

별도 Repository는 현재 구조에서 공통 라이브러리 버전 동기화, 별도 빌드/배포, 운영 문서 및 인프라 설정 중복을 늘린다. 독립 배포 요구는 이미 서비스 단위 Spring Boot 프로세스로 충족할 수 있으므로 우선 Monorepo를 유지한다.

## 3. 사용자 시나리오

1. 사용자가 기업명 또는 사업자등록번호로 회사를 검색한다.
2. 검색 결과에서 기업명, 주소, 업종, 사업자 상태 및 데이터 기준일을 확인한다.
3. 지도에서 기업의 사업장 위치를 확인한다.
4. 기업 상세 페이지에서 국민연금 가입자 수 변화 및 신규취득/상실 추이를 확인한다.
5. 법인등록번호와 재무 API 매핑이 검증된 기업에 한해 매출·영업이익·자산·부채를 확인한다.
6. 로그인 사용자는 관심기업 저장 기능을 사용할 수 있다.
7. 기존 채용공고/이력서 화면에서 회사명을 눌러 기업 상세 페이지로 이동한다.

## 4. MVP 기능 범위

### 4.1 필수 기능

- 기업명 검색
- 사업자등록번호 검색 (실제 확보된 사업자 데이터 범위 내)
- 기업 기본정보 상세 조회
- 사업자 상태조회 연동
- 주소와 좌표 관리 및 Naver Map 표시
- 지도 마커 및 동일 위치/건물 단위 클러스터 표시
- 국민연금 월간 CSV 적재 및 월별 가입자 수 추이
- 데이터 출처, 원천 기준월/사업연도, 마지막 수집일 표시
- 공공데이터 응답 오류와 수집 이력 관리
- 공개 조회와 로그인 전용 기능 구분

### 4.2 2차 기능

- 금융위원회 기업 재무정보 연동
- 법인등록번호/DART 고유번호 매칭 보강
- 매출·영업이익·자산·부채 추이 차트
- 관심기업 저장 및 비교
- 기존 채용공고와 기업정보 연결
- 상가(상권)정보를 활용한 주변 상권 레이어

### 4.3 제외 범위

- 비공개 인사기록 또는 개인별 입·퇴사 내역 제공
- 국민연금 수치만으로 실제 퇴사율/이직률 단정
- 모든 중소기업의 재무제표 보장
- 출처가 확인되지 않은 기업 평점·평판 점수
- 초기에 별도 Spring Cloud Gateway, Eureka, Config Server 도입
- 초기에 별도 물리 DB 서버 또는 별도 클라우드 인스턴스 도입

## 5. 목표 아키텍처

```mermaid
flowchart TB
    U[사용자 브라우저]
    N[Nginx / 기존 HTTPS 도메인]
    AUTH[SH Auth :8080]
    SCR[Scraper :8081]
    RES[Resume :8082]
    CI[Company Insight :8083]
    COMMON[common 라이브러리]
    DB[(MariaDB 서버)]
    CDB[(company_insight DB)]
    NPS[국민연금 월간 CSV]
    NTS[국세청 상태조회 API]
    FSC[금융위원회 재무 API]
    SBIZ[소상공인 상가정보 API]
    NAVER[NAVER Maps / Geocoding]

    U --> N
    N --> AUTH
    N --> SCR
    N --> RES
    N --> CI
    AUTH -. JWT 발급 .-> U
    CI --> COMMON
    SCR --> COMMON
    RES --> COMMON
    CI --> CDB
    CDB --- DB
    CI --> NPS
    CI --> NTS
    CI --> FSC
    CI --> SBIZ
    U --> NAVER
    CI --> NAVER
```

설명:

- Nginx는 외부 진입점이며 `/company/` 요청을 8083으로 프록시한다.
- Company Insight는 독립 프로세스지만 기존 `common` 및 Auth의 JWT 검증 방식을 재사용한다.
- 기업 데이터 DB는 기존 MariaDB 인스턴스 내 별도 데이터베이스로 분리한다.
- 외부 공공데이터 API 키는 서버에만 둔다.
- 지도 렌더링은 브라우저의 NAVER Maps SDK를 사용하고, 주소-좌표 변환은 백엔드에서 처리·캐시한다.
- 외부 기관 데이터는 수집·정규화 후 내부 DB에 저장한다. 화면 요청 때마다 원천기관 API를 호출하지 않는다.

## 6. 권장 소스 구조

```text
sh-platform/
├── common/
├── modules/
│   ├── auth/
│   ├── scraper/
│   ├── resume/
│   └── company-insight/
│       ├── backend/
│       │   ├── build.gradle.kts
│       │   └── src/main/java/com/shplatform/companyinsight/
│       │       ├── api/
│       │       │   ├── company/
│       │       │   ├── map/
│       │       │   ├── finance/
│       │       │   └── employment/
│       │       ├── domain/
│       │       │   ├── company/
│       │       │   ├── finance/
│       │       │   └── employment/
│       │       ├── infrastructure/
│       │       │   ├── persistence/
│       │       │   └── client/
│       │       ├── integration/
│       │       │   ├── nps/
│       │       │   ├── nts/
│       │       │   ├── fsc/
│       │       │   ├── sbiz/
│       │       │   └── naver/
│       │       └── batch/
│       └── frontend/
├── docs/company-insight/
├── infra/services.yml
└── .github/workflows/
```

기존 `AGENTS.md`의 기본 레이어 규칙과 Javadoc/테스트 규칙을 따른다. 실제 기존 모듈의 최근 구조와 다르면 OpenCode가 기존 구현을 우선 확인한다.

## 7. API 설계 초안

외부 Prefix: `/company`

| Method | Endpoint | 목적 | 인증 |
|---|---|---|---|
| GET | `/api/v1/companies` | 기업 검색 | 공개 |
| GET | `/api/v1/companies/{companyId}` | 기업 상세 | 공개 |
| GET | `/api/v1/companies/{companyId}/employment` | 월별 가입자 추이 | 공개 |
| GET | `/api/v1/companies/{companyId}/financials` | 연도별 재무정보 | 공개 |
| GET | `/api/v1/map/companies` | 지도 영역 내 기업 조회 | 공개 |
| POST | `/api/v1/me/watchlist/{companyId}` | 관심기업 등록 | 로그인 |
| DELETE | `/api/v1/me/watchlist/{companyId}` | 관심기업 삭제 | 로그인 |
| GET | `/api/v1/me/watchlist` | 관심기업 목록 | 로그인 |
| POST | `/api/v1/admin/ingestions/nps` | 국민연금 CSV 적재 실행 | 관리자 |
| POST | `/api/v1/admin/ingestions/company-status` | 사업자 상태 갱신 | 관리자 |

지도 API는 `bounds`(southWest/northEast), 업종, 사업자 상태, 페이지 또는 클러스터 줌 레벨을 입력으로 받는다. 대량 조회 시 결과 개수 제한과 클러스터 집계를 적용한다.

## 8. 데이터 모델 초안

최종 DDL은 데이터 POC 후 확정한다.

| 테이블 | 주요 컬럼 | 설명 |
|---|---|---|
| `companies` | id, company_name, business_no, corp_reg_no, dart_corp_code, legal_type, created_at | 표준 기업 마스터 |
| `company_identifiers` | company_id, identifier_type, identifier_value, source, confidence | 식별자와 출처별 매핑 |
| `business_places` | company_id, place_name, address, road_address, latitude, longitude, building_mgmt_no | 사업장/지도 위치 |
| `company_status_snapshots` | company_id, status, tax_type, closed_at, checked_at, source | 국세청 상태 조회 이력 |
| `employment_monthly` | company_id, reference_month, subscriber_count, new_acquired_count, lost_count, source | 국민연금 월간 지표 |
| `financial_statements` | company_id, fiscal_year, revenue, operating_profit, total_assets, total_liabilities, equity, source | 요약 재무정보 |
| `data_sources` | source_code, source_name, license_note, attribution_text | 출처 및 이용조건 |
| `ingestion_jobs` | source_code, started_at, finished_at, status, row_count, error_summary | 수집 실행 이력 |
| `ingestion_records` | job_id, source_key, checksum, result, error_message | 행 단위 수집/중복 처리 이력(필요 시) |
| `user_company_watchlists` | user_id, company_id, created_at | 로그인 사용자의 관심기업 |

### 데이터 식별 원칙

- 사업자등록번호, 법인등록번호, DART 고유번호는 서로 다른 식별자다.
- 사업자등록번호와 법인등록번호를 임의로 변환하지 않는다.
- 정확한 식별자 매핑이 있는 경우에만 재무 데이터를 연결한다.
- 회사명/주소 유사도 매칭은 자동 확정하지 말고 `UNVERIFIED` 또는 관리자 검토 대상으로 둔다.
- 하나의 회사에 복수 사업장이 존재할 수 있으므로 `companies`와 `business_places`를 분리한다.
- 원천 데이터 기준월/사업연도, 수집 시각, 출처를 각 지표에 보존한다.

## 9. 데이터 표시 원칙

- 국민연금 `가입자 수`는 실제 재직자 수와 같다고 단정하지 않고 “국민연금 가입자 수”로 표시한다.
- `신규취득자 수`에는 납부 재개가 포함될 수 있다.
- `상실가입자 수`에는 납부예외 등이 포함될 수 있다. “퇴사자 수”로 단정하지 않는다.
- 재무정보는 대상 기업/연도에 데이터가 있을 때만 표시한다. 데이터 부재를 적자·매출 0으로 처리하지 않는다.
- 출처, 기준월/사업연도, 마지막 수집일을 지표 옆에 표시한다.
- 매출 구간/추정치와 확정 공시 재무제표를 구별한다.

## 10. 비기능 요구사항

- 외부 API Timeout, Retry, Backoff, Rate Limit 및 응답 검증
- 외부 API 장애가 기업 상세 화면 전체 장애로 확산되지 않도록 캐시/부분 응답
- 배치 중복 실행 방지 및 재실행 가능성(Idempotency)
- 대량 CSV는 스트리밍 또는 chunk 단위로 읽고 전체 메모리에 적재하지 않음
- 지도 영역 검색은 결과 수 제한, 클러스터링, 인덱스 활용
- API 키/DB 비밀번호를 코드·프론트 번들·로그에 기록하지 않음
- 공개 정보와 로그인 사용자별 기능을 분리
- Actuator health/prometheus 기존 모니터링 체계 연결
- Service public method 테스트 및 Javadoc 등 `AGENTS.md` 규칙 준수

## 11. 배포/운영 목표

- 애플리케이션 이름: `company-insight-platform`
- JAR: `builds/sh-platform-company-insight.jar`
- systemd: `sh-platform-company-insight.service`
- 내부 포트: `8083` (배포 전 포트 충돌 확인)
- 외부 화면: `https://sunghoonyk.duckdns.org/company/`
- API 예시: `https://sunghoonyk.duckdns.org/company/api/v1/companies`
- Swagger 예시: `https://sunghoonyk.duckdns.org/company/swagger-ui/index.html`
- DB: 기존 DB 서버의 `company_insight`

## 12. 구현 단계 및 완료 조건

| 단계 | 작업 | 완료 조건 |
|---|---|---|
| P0 | 보안정보 교체 | DB 계정 교체, 설정 외부화, Git 이력 정리 계획 수립 |
| P1 | 데이터 POC | NPS CSV 샘플, NTS 상태조회, FSC 재무조회, 식별자 매칭 결과 확인 |
| P2 | 서비스 골격 | Gradle 모듈, Boot 앱, health, Swagger, common 연동 |
| P3 | 기업 마스터 | 기업 검색/상세, 식별자 및 출처 저장 |
| P4 | 지도 | 좌표 적재, Naver Map, bounds 검색/클러스터 |
| P5 | 고용/재무 | 월별 인원 지표 및 재무정보 차트 |
| P6 | 플랫폼 통합 | Auth, 메뉴, 채용공고/이력서에서 기업 상세 연결 |
| P7 | 운영 안정화 | 배치 재실행, 실패 이력, 로그/메트릭, 백업 검증 |

API 인증키가 발급됐다는 사실만으로 P1을 통과한 것으로 보지 않는다. 실제 응답 데이터와 식별자 연결 결과를 검증해야 한다.

