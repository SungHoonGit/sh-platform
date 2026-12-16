# 00. 공개 저장소 인증정보 노출 대응

- 우선순위: **P0 — 신규 기능 개발보다 먼저 조치**
- 확인일: 2026-12-15
- 대상: `https://github.com/SungHoonGit/sh-platform`

## 확인 내용

공개 저장소의 다음 파일에서 운영 DB 접속용으로 보이는 평문 인증정보가 확인되었다.

- `modules/auth/backend/src/main/resources/application.yml`
- `modules/scraper/backend/src/main/resources/application.yml`
- `modules/resume/backend/src/main/resources/application.yml`
- `.github/workflows/deploy-backend.yml`

실제 운영에서 사용하는 값인지 여부와 무관하게, 공개 저장소에 포함된 접속정보는 노출된 것으로 간주한다. 이 문서에는 해당 값을 재기록하지 않는다.

## 즉시 조치 순서

1. **DB 비밀번호 교체**: 현재 공개된 값과 다른 새 비밀번호를 발급한다. 동일 계정을 쓰는 모든 서비스의 영향 범위를 확인한다.
2. **런타임 설정 전환**: 각 `application.yml`에는 `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}` 형태의 환경변수 참조만 남긴다. 실제 값은 서버의 권한 제한된 환경 파일 또는 비밀 저장소에서 공급한다.
3. **배포 Workflow 정리**: SQL 실행 명령에 비밀번호를 직접 넣지 않는다. 서버의 보호된 MySQL 클라이언트 설정 파일(`0600`) 또는 보호된 환경변수로 인증한다. GitHub Actions 로그에 비밀값이 출력되지 않도록 한다.
4. **운영 검증**: Auth, Scraper, Resume 기동·DB 연결·주요 API가 정상인지 순서대로 확인한다.
5. **Git 이력 정리**: `git-filter-repo` 등으로 과거 커밋에서 인증정보를 제거하고 원격 이력을 정리한다. 강제 푸시는 협업자 및 배포 절차에 영향을 주므로 백업 후 계획적으로 수행한다.
6. **2차 점검**: GitHub Secret Scanning, 저장소 전체 검색, Actions 로그, 배포 서버 설정 파일을 점검한다.

## 권장 설정 패턴

```yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
```

실제 값은 저장소에 두지 않는다. `.env`가 `.gitignore`에 포함되어 있더라도 `application.yml`이나 Workflow에 직접 작성된 값은 보호되지 않는다.

## 신규 Company Insight에 적용할 원칙

- Naver Maps Client ID는 웹 도메인 제한을 설정하고, Geocoding 등 서버 인증이 필요한 키는 백엔드 환경변수로 관리한다.
- 공공데이터포털 Service Key 및 OpenDART API Key는 절대 프론트엔드 번들에 포함하지 않는다.
- 신규 `company_insight` DB 계정은 해당 DB에만 권한을 부여한다.
- 읽기/쓰기 런타임 계정과 DDL 배포 계정을 분리하는 것을 권장한다.
- API 키와 기업 원천데이터를 로그에 출력하지 않는다.

