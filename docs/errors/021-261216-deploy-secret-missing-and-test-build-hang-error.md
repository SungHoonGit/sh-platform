# 021-261216-배포 DB시크릿 누락 및 서버 빌드 테스트 행 이슈 기록

## 개요
- **발생일**: 2026-12-16
- **환경**: GitHub Actions deploy-backend(SSH 원격 빌드/배포), Oracle Ubuntu, Java 21, Spring Boot 3.4.4, MariaDB 10.11
- **심각도**: 🟡 Warning

## 1. 오류 현상
### 1.1 에러/증상
- CI 배포 DDL 단계 실패:
```
ERROR 1045 (28000): Access denied for user 'sh_user'@'...' (using password: NO)
```
- 운영 서버 CPU 100% 지속, Java 프로세스에 Gradle Test Executor 잔존:
```
java ... org.gradle.wrapper.GradleWrapperMain :modules:resume:backend:clean :modules:resume:backend:build -q
java ... worker.org.gradle.process.internal.worker.GradleWorkerMain 'Gradle Test Executor 8'
```

### 1.2 재현/발생 경로
1. 평문 DB 비밀번호를 `${DB_PASS}`/GitHub Secret 참조로 치환 후 push(`3244cd6`).
2. `deploy-backend`가 DDL mysql 명령 실행 시 `secrets.DB_PASS/DB_PASSWORD` 미주입 상태로 `MYSQL_PWD` 비어 실행됨.
3. 수정 푸시로 재배포 트리거된 뒤, 서버 SSH 빌드가 `./gradlew :modules:*:backend:build -q`(테스트 포함)를 실행하며 장시간 점유.

## 2. 원인 분석
### 2.1 근본 원인
- GitHub Secret 이름/주입 불일치: 워크플로는 `secrets.DB_PASS || secrets.DB_PASSWORD`를 기대했으나 런너에 값이 비어 `using password: NO` 발생.
- 배포 워크플로 빌드 명령이 `build`(테스트 포함)로 되어 있어, 서버 빌드 단계에서 테스트가 실행됨(AGENTS 규칙상 로컬/서버 백엔드 테스트 실행 불가·검증은 CI/운영).

### 2.2 관련 코드
- `.github/workflows/deploy-backend.yml:84-92` (서버 gradle 빌드)
- `.github/workflows/deploy-backend.yml:109-114` (DDL mysql 인증)

## 3. 해결 방법
### 3.1 해결 과정
- DDL 단계에 서버 `.env`의 `DB_PASS/DB_PASSWORD` fallback 추가(Secret 미주입 시에도 동작).
- 서버 배포 gradle 빌드 4개에 `-x test` 적용.
- 서버 잔존 프로세스 정리: `pkill -f GradleWorkerMain/GradleWrapperMain/gradle-launcher`.

### 3.2 최종 코드 변경
```yaml
# deploy-backend.yml
export MYSQL_PWD='${{ secrets.DB_PASS || secrets.DB_PASSWORD }}'
if [ -z "$MYSQL_PWD" ] && [ -f /home/ubuntu/sh-platform/.env ]; then
  MYSQL_PWD=$(sed -n -E 's/^[[:space:]]*(DB_PASS|DB_PASSWORD)[[:space:]]*=[[:space:]]*"?([^"]+)"?.*/\2/p' /home/ubuntu/sh-platform/.env | head -1)
  export MYSQL_PWD
fi
./gradlew :modules:...:backend:build -x test -q
```

## 4. 예방 방법
- DB 비밀번호 로테이션 후 GitHub Secret `DB_PASS`(및 필요 시 `DB_HOST/DB_USERNAME`)를 명시 등록하고 워크플로 값 주입 확인.
- 배포 워크플로 빌드는 `-x test` 유지(테스트는 코드 작성하되 검증은 CI/운영).
- 평문 비밀 제거 시 코드/워크플로/문서/스크립트 전체 스윕 + 히스토리 정리(`git filter-repo`)를 로테이션과 함께 순서대로 수행.

## 5. 참고 자료
- 커밋: `3244cd6`, `6dde99e`, `9d824d8`, `cd17c38`
- Actions: 49689437497(실패, 1045) / 49695435948(성공)

---
*작성일: 2026-12-16*
