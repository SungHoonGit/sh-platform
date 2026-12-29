# 045-261222-사업자등록 레지스트리·법정동 매핑 설계 문서

## 개요
- **목적**: `company-insight`의 모집단을 NPS 가입 사업장에서 사업자등록 레지스트리로 재정의하고, 지도 표시를 볼타 수준의 서버 집계(지역→건물→법인)로 재설계하기 위한 사전 검토·API 관리 기준을 확정한다.
- **범위**: 법정동 코드 매핑 OpenAPI 후보 비교, 현행 API 인벤토리·관리 규칙, 레지스트리 union 수집, 지도 서버 집계 API.
- **작성일**: 2026-12-22
- **작성자**: AI Assistant

## 1. 배경 및 이유
- 현재 `company-insight`의 회사 모집단은 NPS(국민연금) 가입 사업장 벌크 적재 결과이며, 직원 없는 1인 자영업자·미가입 사업자는 포함되지 않는다. 지도는 좌표 보유 포인트 최대 500건을 가져와 프론트에서 클러스터링하므로 저배율 집계가 부정확하다.
- 목표 서비스(볼타 사업자 지도)는 국세청 사업자등록 모집단(영업 중 사업자 수백만)을 지역 단위로 집계해 보여준다. 전체 가동사업자는 국세통계 기준 약 1,032만 곳(개인 898만, 법인 138만)이고, 볼타 표시 규모는 그중 필터링된 수백만 단위이다.
- 국세청 사업자등록정보 공개 API는 사업자등록번호 → 상태조회 전용이라 전체 명단을 열거할 수 없다. 따라서 모집단은 공개 파일데이터 union으로 구축해야 한다.

## 2. 요구 사항
### 2.1 기능 요구 사항
- [ ] FR-001: 법정동 코드 마스터(시도/시군구/읍면동/리)를 DB에 적재하고 조회 API를 제공한다(하드코딩 금지).
- [ ] FR-002: 주소에 법정동 코드를 배치로 부여한다(로컬 파싱 우선, 외부 API는 dedupe 후 보강).
- [ ] FR-003: 지도 조회를 서버 집계로 전환한다(줌 구간별 시도/시군구/읍면동/건물/개별 포인트).
- [ ] FR-004: 사업자 모집단을 통신판매·인허가·고용산재·NPS 등의 union으로 구축한다(정본 테이블 upsert, 런타임 UNION 금지).
- [ ] FR-005: NTS 상태조회로 영업중/휴업/폐업·과세유형을 검증한다.
### 2.2 비기능 요구 사항
- 성능: 지도 저배율 응답은 집계 테이블/인덱스 조회로 제한한다. 외부 API는 런타임 호출하지 않는다.
- 보안: API 키는 서버 `.env`에만 두고, 진단 로그에는 키 존재 여부(길이)만 출력한다.
- 운영: 소스별 승인 상태·쿼터를 문서로 관리하고, diag 스모크로 주기 검증한다.

## 3. 설계
### 3.1 데이터 모집단(레지스트리)
- 정본 테이블 `businesses`를 신설하거나 `companies`를 확장한다. 키는 사업자등록번호 우선, 없을 때는 상호+정규화 주소 해시.
- 소스 멤버십(`sources`: 통신판매/인허가/고용산재/NPS 등)을 분리 저장해 출처와 커버리지를 추적한다.
- NPS 가입자 수·월별 이력은 모집단이 아닌 풍부화(enrichment) 속성으로 강등한다.
- 수집은 배치 파일 적재 + upsert로만 수행한다. 화면 조회는 정본 테이블만 읽는다.

### 3.2 법정동 코드 마스터
- `legal_districts`: `code(10) PK`, 시도코드(2)·시군구코드(5)·읍면동코드(8)·리코드(10), 각 명칭, 상위코드, 사용여부, 중심 위경도(선택).
- 법정동 코드는 `시도2+시군구3+읍면동3+리2` 구조라 `substr(code,1,2/5/8)`로 시도/시군구/읍면동 집계를 계산한다.
- 마스터는 행정안전부 행정표준코드_법정동코드(15077871) 조회 결과 또는 공식 배포 파일을 적재한다. 코드 목록을 프론트/백엔드에 하드코딩하지 않는다.

### 3.3 주소 → 법정동 코드 매핑 전략
우선순위(배치, dedupe 후):
1. 로컬 마스터 파싱: 주소 토큰(시도/시군구/읍면동/리 명칭)을 마스터와 매칭. 지번주소·참고항목이 있으면 읍면동까지 가능.
2. 우편번호 매핑: 우편번호 마스터로 시도/시군구까지 보강.
3. 도로명주소 API(juso.go.kr): 도로명주소 검색 결과의 `admCd`(10자리)를 대표 주소에만 적용.
4. 역지오코딩: 좌표가 있는 주소에 한해 Naver Reverse Geocoding(`code.id`, type=L) 또는 Kakao `coord2regioncode`(B)를 적용.
5. 실패 시 `legal_code=null`로 두고 지도 집계는 좌표 그리드로 fallback.
- 결과는 `company_addresses` 확장 컬럼(`legal_code`, `legal_source`, `legal_matched_at`)에 저장한다. 기존 `sido/sigungu` 표시 컬럼은 코드에서 도출해 채운다.

### 3.4 지도 서버 집계
- 줌 구간: 전국=시도, 광역=시군구, 상세=읍면동, 더 상세=건물(정규화 주소 그룹), 최상세=개별 포인트(기존 500건 제한 유지).
- 집계는 `legal_code` prefix GROUP BY가 기본이며, 코드 없는 주소는 위경도 그리드 셀로 fallback한다.
- 개수 기준은 NTS 상태검증 결과(영업중 등) 필터와 결합한다.

## 4. OpenAPI 인벤토리 및 관리
### 4.1 현행 사용 API (company-insight)
| API | 키 (env) | 상태 | 비고 |
|-----|----------|------|------|
| NPS 국민연금 사업장 월별 (odcloud 15083277) | `DATA_GO_KR_SERVICE_KEY` | 정상 | 전국 스냅샷 적재 완료. enrichment로 강등 예정 |
| NTS 사업자등록 상태조회 (odcloud nts-businessman) | `DATA_GO_KR_SERVICE_KEY` | 정상 | 1회 100건 배치, 일 쿼터는 서비스 안내 기준 관리 |
| OpenDART corpCode/company | `OPENDART_API_KEY` | 정상 | corpCode 10분 캐시 적용 |
| FSC 재무제표 (1160100) | `DATA_GO_KR_SERVICE_KEY` | 정상(표본 적재) | 법인등록번호 보유사 한정 |
| FSC 기업기본정보 (15043184) | `DATA_GO_KR_SERVICE_KEY` | 승인 완료·200 확인 | diag `51285879678` (crno/회사명 조회 정상) |
| KCOMWEL 고용산재 (15059256) | `DATA_GO_KR_SERVICE_KEY` | 승인 완료·200 확인 | diag `51285879678` (type1/type2 정상). 대량 수집은 파일데이터(15002150) 병행 검토 |
| SBIZ 상가정보 | `DATA_GO_KR_SERVICE_KEY` | 정상 | 지도 별도 레이어 |
| Naver Geocoding (maps.apigw) | `NAVER_GEOCODING_CLIENT_ID/SECRET` | 200(표본 totalCount=0 이슈) | 구 엔드포인트 401. OSM 우편번호 중심점 fallback 병용 |
| Naver Map JS | `NAVER_MAP_CLIENT_ID` | 정상 | 지도 표시 전용 |

### 4.2 법정동 매핑·레지스트리 후보 API
| 후보 | 용도 | 키/승인 | 판정 |
|------|------|----------|------|
| 행안부 행정표준코드_법정동코드 (15077871, `StanReginCd`) | 코드 마스터 조회 | `DATA_GO_KR_SERVICE_KEY` + 활용신청 | **1순위(마스터 적재)**. 승인 완료·200 확인(diag `51244586289`). 변환 API는 아니며 명칭/코드 트리 조회 |
| 도로명주소 API (juso.go.kr) | 주소→`admCd` | 운영 승인키 `JUSO_CONFIRM_KEY` | **2순위 확정**. 서버 등록·200 확인(diag `51282872454`). dedupe된 대표 주소 배치 보강용 |
| Naver Reverse Geocoding (`map-reversegeocode/v2/gc`) | 좌표→법정동 `code.id`(L) | 기존 Naver 키 + 상품 구독 | 구독 후 200 확인(diag `52255137035`, 신규 게이트웨이). 구 게이트웨이는 401이라 신규 엔드포인트 사용 |
| Kakao coord2regioncode | 좌표→행정동(H)/법정동(B) 코드 | REST API 키 `KAKAO_REST_API_KEY` | 백업 경로. 무료 쿼터(일 100,000건, 첫 활성화 앱) 확인, diag `52256648975`에서 200·`code=1168010100` 수신 |
| SGIS 주소경계 API | 주소 단계별 조회 | 신규 서비스키 필요 | 보류. 행정동/한국행정구역분류 코드가 혼재돼 매핑표 필요 |
| 통신판매사업자정보파일 (15083251) | 레지스트리 모집단 | 파일 다운로드(키 불필요) | **모집단 union 1순위**. 주간 CSV, bizno/상호/도로명주소 포함 |
| 지방행정 인허가데이터 (localdata 195종) | 레지스트리 모집단 | 파일 다운로드(키 불필요) | 음식/숙박/의료 등 수백만 행, 좌표(EPSG:5174) 포함. bizno 없어 상호+주소 키 필요 |
| 근로복지공단 고용산재 가입현황 파일 (15002150) | 레지스트리 모집단 | 파일 다운로드(키 불필요) | 고용보험 적용 사업장 약 251만 개소(2021말). bizno 제공 범위 실물 확인 필요 |

### 4.3 API 관리 규칙
- 키는 서버 `.env`에만 둔다. 코드/문서에 실제 키를 적지 않으며, 진단(diag-ssh.yml)은 길이만 출력한다.
- 신규 키 명명: `JUSO_CONFIRM_KEY`, `KAKAO_REST_API_KEY` 등 용도 접두사 유지. 기존 `DATA_GO_KR_SERVICE_KEY` 단일 키에 서비스별 활용신청을 매핑해 관리한다.
- 승인 상태의 단일 소스는 이 문서 4장 표 + diag 스모크 결과로 한다. 승인 변경 시 표와 행을 갱신한다.
- 쿼터는 `application.yml`의 limit/batch-max-rounds로 제어하고, 신규 API는 호출 전 dedupe+DB 캐시를 원칙으로 한다.
- 장애 격리: 배치 단계 실패 시 다음 단계 진행(현행), 결과는 `ingestion_runs`에 기록한다.
- 모니터링: 파일 로그 + Prometheus(`application=sh-platform-company-insight`), API별 성공/실패는 배치 로그와 ingestion_runs로 추적한다.

## 5. 검증 결과 (법정동 매핑 후보 스모크)
- 진단 run `50951710907` (diag-ssh.yml 스모크 섹션, 서버 키로 실측):
  - 후보 키 존재 여부: `SGIS_SERVICE_KEY` 미등록(len=0, 보류). `JUSO_CONFIRM_KEY`·`KAKAO_REST_API_KEY`는 등록 후 재검증 완료(아래).
  - 도로명주소 API(juso, `addrLinkApi.do`): diag run `51282872454`에서 `http=200`, `errorCode=0`, `admCd=1111011900`(세종대로 209) 정상 수신. 주소→법정동 코드 보강 경로 확정.
  - FSC 기업기본정보(15043184)·KCOMWEL(15059256): diag run `51285879678`에서 모두 `http=200` 확인. 이로써 핵심 API 신청은 전부 완료(StanReginCd·juso·FSC 기본·KCOMWEL). Naver 역지오코딩 구독과 Kakao 키는 선택 항목으로 남음.
  - Kakao `coord2regioncode`: diag run `52256648975`에서 `http=200`, 법정동(B) `code=1168010100` 수신(Naver 결과와 일치). 좌표→코드 보강은 Naver/Kakao 이중 경로 확보.
  - 참고: NPS 원본 응답에 `고객법정동주소코드` 필드(예: `1154510100`)가 있어 NPS 출처 주소는 코드 매핑이 로컬로 가능하다.
  - Naver 역지오코딩: 상품 구독 후 diag run `52255137035`에서 신규 엔드포인트 `http=200`, `legalcode.id=1168010100`(type=L) 정상 수신. 구 엔드포인트는 401이라 신규 게이트웨이(`maps.apigw.ntruss.com`)를 사용한다. 좌표→코드 보강 경로 확보(Kakao는 백업).
  - 행안부 법정동코드(`StanReginCd`, 15077871): 활용신청 승인 후 재검증(diag run `51244586289`)에서 `http=200`, `INFO-0` 확인. 강남구 조회 `totalCount=15`, `region_cd=1168010100` 등 정상 수신. P1(마스터 적재) 선행 조건 충족.
- 판정 갱신:
  - P1(법정동 마스터 적재) 구현 완료: `legal_districts` DDL(v6), `StanReginCd` 페이징 클라이언트, 동기화 서비스, 관리자 API(`POST /api/v1/admin/regions/sync`, `GET /search`) 및 관리자 화면 버튼. 배포 CI `51287119221` success. 운영 데이터 적재 완료: 관리자 동기화 버튼으로 **20,560건** 적재 확인.
  - 좌표→코드 보강은 Naver/Kakao 이중 경로 확보. P2 1차 구현은 로컬 파싱 + juso 보강으로 완료(배포 CI `52421981919` success), 역지오코딩 보강은 후속 과제.
- 대기 항목: 파일데이터 3종(통신판매/인허가/고용산재)의 행수·고유 bizno·결측률 실측.

## 6. 구현 계획
| 단계 | 내용 | 선행 조건 |
|------|------|-----------|
| P0 | 후보 API 스모크 + 파일데이터 샘플 커버리지 실측 | 본 설계 |
| P1 | `legal_districts` DDL+적재 배치, 조회 API | StanReginCd 승인 또는 공식 파일 |
| P2 | 주소→법정동 코드 배치 매핑(파싱→juso/역지오코딩 보강) | P1, 필요 시 juso 승인 |
| P3 | 지도 서버 집계 API + 프론트 전환 | P2(코드 없는 분은 그리드 fallback 선행 가능) |
| P4 | 레지스트리 union 수집(통신판매/인허가/고용산재 파일) + NTS 검증 | P0 실측 결과 |

## 7. 참고 자료
- 행정안전부_행정표준코드_법정동코드: https://data.go.kr/data/15077871/openapi.do
- 주소기반산업지원서비스(도로명주소 API): https://business.juso.go.kr/
- Naver Reverse Geocoding 문서: https://api.ncloud-docs.com/docs/ai-naver-mapsreversegeocoding-gc
- Kakao coord2regioncode 문서: https://developers.kakao.com/docs/latest/ko/local/dev-guide
- 공정거래위원회_통신판매사업자정보파일: https://data.go.kr/data/15083251/fileData.do
- 지방행정 인허가데이터: https://www.localdata.go.kr/
- 관련 선행 설계: `041`, `042`, `043`, `044`

---
*작성일: 2026-12-22*
