# 04. OpenCode 단계별 개발 가이드

## 공통 지시

OpenCode는 반드시 기존 저장소의 `AGENTS.md`를 최우선 개발 규칙으로 따른다. 이 문서는 신규 Company Insight 기능의 요구사항이며 기존 규칙과 충돌하면 기존 규칙을 우선하고 충돌 사항을 사용자에게 보고한다.

- 저장소: `SungHoonGit/sh-platform`
- 기존 Monorepo와 Gradle Multi-Module 유지
- 신규 경로: `modules/company-insight/`
- 신규 서비스 포트 제안: `8083`
- Nginx Prefix: `/company`
- 기존 `common`, Auth/JWT, Nginx, systemd, `infra/services.yml`, GitHub Actions 재사용
- 별도 Repository, 별도 Gateway/Eureka/Config Server, 별도 클라우드 인스턴스를 임의로 만들지 않는다.
- 기존 코드의 무관한 리팩토링 금지
- 비밀값을 코드/문서/로그/프론트 번들에 넣지 않는다.

## 0단계 — 현재 소스 분석 전용 (코드 수정 금지)

아래 프롬프트를 먼저 실행한다.

```text
현재 저장소의 AGENTS.md와 docs/architecture, infra, settings.gradle.kts,
root build.gradle.kts, common, auth/scraper/resume 모듈,
각 모듈의 application.yml/build.gradle.kts,
infra/services.yml, scripts/render_config.py,
infra/nginx/sh-platform.conf, .github/workflows/deploy-backend.yml을 분석하라.

이번 단계에서는 파일을 수정하거나 코드를 생성하지 마라.

다음 내용을 보고하라.
1. 실제 Gradle 모듈 및 Spring Boot 서비스 구조
2. common에서 재사용 가능한 JWT/Security/응답/예외 기능
3. Nginx Prefix가 제거되는 방식과 프론트엔드 정적 리소스 서빙 방식
4. 서비스 추가 시 수정할 설정/Workflow/DDL/모니터링/백업 파일
5. 사용 가능한 포트와 현재 서버 리소스 확인 방법
6. DB 구성 및 서비스별 DB 분리 현황
7. 공개 저장소 인증정보 노출 가능 파일을 확인하되 비밀값은 출력하지 말 것
8. 본 설계 문서와 최신 코드 사이의 차이

마지막에 Company Insight 신규 모듈 추가 작업 순서를 제안하라.
```

## 1단계 — 데이터 POC (대규모 기능 개발 금지)

```text
외부 데이터 수집을 위한 POC만 설계하고 구현하라.

- 국민연금은 OpenAPI가 아니라 월간 CSV 파일데이터임을 전제로 한다.
- 샘플 CSV를 사용해 인코딩, 헤더, 사업자등록번호 전체 값, 신규취득/상실 컬럼을 확인한다.
- 국세청 사업자 상태조회 API의 요청/응답 DTO와 테스트를 만든다.
- 금융위원회 재무 API는 법인등록번호(crno)와 사업연도(bizYear)로 조회한다.
- 상가정보 API는 사업자 명부가 아니라 위치/상가 레이어로 취급한다.
- 사업자등록번호, 법인등록번호, DART 고유번호를 혼용하지 않는다.
- 기업 표본 5~10개에 대해 식별자 매핑 성공/실패를 기록한다.
- API Key는 환경변수에서만 읽고 실제 값은 출력하지 않는다.
- 회사 매칭이 검증되지 않으면 재무정보를 자동 연결하지 않는다.

결과물: docs/company-insight/data-poc-result.md
이번 단계에서는 운영 DB에 대량 적재하지 않는다.
```

## 2단계 — 설계 및 모듈 골격

```text
데이터 POC 결과를 반영해 Company Insight 설계를 확정하라.

기존 sh-platform Monorepo에 다음을 추가한다.
- modules/company-insight/backend
- modules/company-insight/frontend
- Gradle include
- 기존 common 의존성
- Spring Boot app / health / Swagger
- React/Vite 기반 화면 shell

포트 8083, 외부 Prefix /company를 사용한다.
infra/services.yml을 단일 원본으로 갱신하고 scripts/render_config.py를 실행한다.
생성파일을 직접 수정하지 않는다.

기존 Auth/JWT 패턴을 재사용하고 신규 OAuth/JWT 발급 기능을 만들지 않는다.
아직 외부 데이터 전체 수집과 복잡한 차트를 구현하지 않는다.
```

## 3단계 — DB 및 기업 마스터

```text
company_insight 전용 DB를 대상으로 DB 설계를 구현하라.

- DDL은 docs/company-insight/ddl-company-insight-v1.sql부터 버전 관리
- 기업 마스터와 식별자 매핑, 사업장 주소, 출처, 수집 이력 테이블 분리
- 사업자번호/법인등록번호/DART 고유번호를 식별자 타입으로 구분
- 회사명/주소 유사도만으로 자동 병합하지 않음
- 모든 외부 데이터에 source, 기준일, 수집일 저장
- 기존 sh_pass/scraper_platform/resume_platform 테이블을 직접 참조하지 않음
- DB 비밀번호 및 API 키는 환경변수 사용

기존 DDL 배포 Workflow 규칙을 확인하고 신규 DDL 적용 단계를 추가한다.
```

## 4단계 — 외부 데이터 수집

```text
데이터 수집기는 원천별 Adapter/Client로 분리한다.

- 국민연금: 월간 CSV 파일 업로드/적재, chunk 처리, 중복 수집 방지
- 국세청: 사업자 상태조회, 호출 제한 준수, 상태 스냅샷 캐시
- 금융위원회: crno + bizYear 조회, 조회 실패/자료 없음 구분
- 상가정보: 선택적 위치 레이어 수집
- Naver Geocoding: 주소 좌표 변환 및 캐시

외부 API 장애가 기업 상세 API 전체 장애로 전파되지 않도록 한다.
재시도는 지수 backoff와 최대 횟수를 둔다.
동일 파일/동일 기준월의 재수집은 멱등하게 처리한다.
API Key, 개인정보 및 원천 응답의 민감값을 로그에 남기지 않는다.
```

## 5단계 — 검색·지도·상세 UI

```text
기존 Frontend 패턴과 packages/ui-shared를 먼저 확인한 후 Company Insight UI를 구현한다.

화면:
1. 기업 검색 목록
2. 기업 지도 및 영역 검색
3. 기업 상세 기본정보
4. 국민연금 가입자 추이
5. 확보 가능한 경우 재무정보 차트
6. 각 지표의 데이터 출처/기준월/사업연도/수집일

NAVER Maps는 지도 렌더링 용도로 사용한다.
사업자 데이터는 내부 DB에서 조회한다.
지도 이동 시 bounds로 조회하고 대량 마커는 클러스터링한다.
외부 API를 브라우저에서 직접 호출하지 않는다.
```

## 6단계 — 배포와 플랫폼 연결

```text
기존 .github/workflows/deploy-backend.yml 및 infra SSOT 패턴을 확인해
Company Insight 서비스를 배포에 포함하라.

- 프론트 빌드 → 백엔드 빌드 → JAR 복사
- DDL 적용
- services.yml 생성물 반영
- systemd 등록/재시작
- Nginx 설정 검증 후 reload
- health, Swagger, 검색 API Smoke Test
- 기존 Auth/Scraper/Resume 회귀 확인
- 운영 DB 백업 대상에 company_insight 포함 여부 확인

플랫폼 메뉴 연결은 기존 DB 기반 메뉴 관리 API를 사용한다.
프론트 코드에 메뉴를 하드코딩하지 않는다.
```

## 7단계 — 최종 검증

```text
AGENTS.md의 테스트/문서/커밋 규칙을 적용한다.

확인 항목:
- ./gradlew build -x test (기존 프로젝트 규칙상 로컬 백엔드 검증이 불가한 경우 CI 사용)
- 프론트 npm run build 및 lint
- 테스트 코드 작성 및 CI 결과 확인
- python scripts/render_config.py --check
- 포트 충돌/메모리/CPU 확인
- API 키/DB 비밀번호 스캔
- /company/ 화면, /company/actuator/health, Swagger 확인
- 기존 Auth/Scraper/Resume 기능 회귀 확인
- 문서, DDL, 배포 Workflow, 작업 일지 갱신

무관한 파일이 변경되면 git diff로 확인하고 되돌린다.
```

## 첫 실행 권장 명령

```bash
cd sh-platform
git pull origin master
# OpenCode에서 0단계 분석 프롬프트를 실행
```

현재 AGENTS.md에는 로컬 백엔드 테스트 실행 환경에 대한 제한이 명시되어 있으므로, OpenCode가 임의로 로컬 테스트 실패 원인 분석에 시간을 쓰지 않도록 한다. 테스트 코드는 작성하되 검증은 기존 CI/운영 흐름을 따른다.

