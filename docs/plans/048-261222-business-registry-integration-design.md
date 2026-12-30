# 048-261222-사업자 레지스트리 통합 설계 문서

## 개요
- **목적**: 공공데이터만으로 전국 사업자 검색·지도 DB를 구축하기 위한 통합 수집 파이프라인과 DB 스키마를 확정한다. (선행 조사: `046` 수집 출처, `047` 업종 코드 표준화)
- **범위**: 통신판매 파일, 고용·산재 가입현황 파일, 지방행정 인허가, SBIZ 상가정보, 기존 NPS enrichment. 상용 API(bizno.net 등)는 사용하지 않는다(045 결정).
- **작성일**: 2026-12-22
- **작성자**: AI Assistant

## 1. 배경 및 결정 사항
- 현재 모집단은 NPS(국민연금) 사업장 기준이며, OpenAPI가 사업자등록번호를 마스킹해 다수 사업장이 회사로 생성되지 않는다(실측: 회사 41,261곳 중 10자리 번호 보유 3,363곳).
- 목표는 머니핀·볼타 수준의 전국 사업자 검색/지도다. 이를 위해 모집단을 공공 파일데이터 union으로 확장한다.
- 포털 파일 다운로드 링크는 JS/AJAX 구조이고 정부망 접속이 자동화 요청에 제한적이어서, **1차 수집은 관리자 파일 업로드 방식**으로 설계한다. 자동 다운로드 URL 확보는 후속 과제다.

## 2. 목표 아키텍처
```
[파일 업로드/서버 경로 지정]
        │
        ▼
┌─────────────────┐   소스별 어댑터 (컬럼 매핑·인코딩 정규화)
│  수집 배치       │   FTC_FILE / KCOMWEL_FILE / LICENSE_FILE / SBIZ_API / NPS(기존)
└────────┬────────┘
         ▼
┌─────────────────┐   establishment_sources (원본 식별자 보존)
│  staging        │
└────────┬────────┘
         ▼
┌─────────────────┐   매칭: bizno exact → 상호+주소 정규화 → 상호+좌표 근접
│  정규화·매칭     │
└────────┬────────┘
         ▼
┌──────────────────────────────┐
│ businesses (사업자 정본)      │
│ establishments (사업장)       │
└────────┬─────────────────────┘
         ▼
┌──────────────────────────────────────────────┐
│ 후처리: NTS 상태검증 · 법정동 매핑(P2 재사용)  │
│ 지오코딩(소스 좌표 우선) · 업종 매핑(047)      │
│ region_stats 갱신 · 검색 인덱스               │
└──────────────────────────────────────────────┘
```

## 3. DB 스키마 제안
### 3.1 사업자 정본
```sql
CREATE TABLE businesses (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    biz_no              VARCHAR(10) NULL,              -- 사업자등록번호(10자리), 없으면 NULL
    display_name        VARCHAR(255) NOT NULL,
    representative_name VARCHAR(100) NULL,
    corp_reg_no         VARCHAR(13) NULL,
    dart_corp_code      VARCHAR(8)  NULL,
    founded_date        DATE NULL,
    business_status     VARCHAR(20) NULL,              -- NTS 상태 (ACTIVE/SUSPENDED/CLOSED)
    tax_type            VARCHAR(100) NULL,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_businesses_biz_no (biz_no),
    KEY idx_businesses_name (display_name)
);
```
- `biz_no`가 없는 사업자는 행을 만들되 고유 키는 상호+대표주소 해시로 대체 식별한다(중복 생성 방지용 `biz_no NULL` 행은 애플리케이션에서 매칭 후 재사용).

### 3.2 사업장(establishment)
```sql
CREATE TABLE establishments (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id           BIGINT NULL,
    biz_no                VARCHAR(10) NULL,
    name                  VARCHAR(255) NOT NULL,
    branch_name           VARCHAR(100) NULL,
    address_text          VARCHAR(500) NULL,
    postal_code           VARCHAR(10) NULL,
    legal_code            VARCHAR(10) NULL,
    latitude              DECIMAL(10,7) NULL,
    longitude             DECIMAL(10,7) NULL,
    geocode_status        VARCHAR(20) NULL,
    industry_source_code  VARCHAR(20) NULL,            -- 출처 원본 업종코드/명칭 키
    industry_source_system VARCHAR(20) NULL,           -- FTC_FILE / LICENSE / SBIZ / KCOMWEL_FILE / NPS
    internal_industry_code VARCHAR(10) NULL,           -- KSIC 세세분류 (047 매핑 결과)
    sbiz_scls_code        VARCHAR(6)  NULL,            -- 상권 소분류 (상권분석용)
    employee_count        INT NULL,                    -- 상시근로자 수 (고용산재 파일 우선)
    source_system         VARCHAR(20) NOT NULL,        -- 대표 출처
    source_key            VARCHAR(64) NOT NULL,        -- 통신판매번호/사업장관리번호/인허가번호/bizesId
    created_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_establishments_source_key (source_system, source_key),
    KEY idx_establishments_biz_no (biz_no),
    KEY idx_establishments_legal_geo (legal_code, latitude, longitude),
    KEY idx_establishments_name (name),
    KEY idx_establishments_industry (internal_industry_code)
);
```

### 3.3 코드 이력 정책
- 코드 마스터(법정동, KSIC, SBIZ, 국세청 업종, 고용·산재)는 규모가 작아(전부 합쳐 수만 행) 이력을 전부 남긴다. 개정 시 기존 행을 지우지 않고 `valid_to`를 닫고 새 행을 추가하며, 매핑 테이블도 기준 개정 차수(예: KSIC 11차)를 키에 포함한다.
- `legal_districts`도 같은 방식으로 간다: 동기화 시 신규 코드는 삽입, API에서 사라진 코드는 삭제하지 않고 `is_active=0` + `valid_to`로 닫는다(폐지된 코드를 참조 중인 주소가 있어도 이름 조회가 가능하다).
- 반대로 사업자·사업장 데이터는 행 단위 이력(SCD2)을 만들지 않는다. 대신 원본 코드와 원본 값을 `establishment_sources`에 보존하고 `updated_at`으로 추적하므로, 코드 개정 시 재매핑 배치로 현행화할 수 있다.
- 이력 비용은 코드 마스터 개정 건수만큼만 발생한다(법정동 개편 연 수십 건, KSIC 개정 약 5년 주기, 국세청 업종코드 연 1회). 사업자 데이터 규모(수백만 행)와 무관하다.

### 3.4 출처별 원본 보존
```sql
CREATE TABLE establishment_sources (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    establishment_id    BIGINT NOT NULL,
    source_system       VARCHAR(20) NOT NULL,
    source_key          VARCHAR(64) NOT NULL,
    collected_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_establishment_sources_key (source_system, source_key),
    KEY idx_establishment_sources_est (establishment_id)
);
```
- 한 사업장이 여러 소스에 나타나면 establishment 1행에 출처를 누적한다. 소스별 최신 값 우선순위는 §5를 따른다.

### 3.4 기존 테이블과의 관계
- 기존 `companies` / `company_addresses`는 NPS enrichment로 당분간 병행 유지한다.
- 전환 단계: ① establishments에 NPS 사업장을 역매핑 적재 → ② 검색·지도를 establishments 기반으로 전환 → ③ companies는 상세 enrichment(연봉·추이) 조회용으로만 참조하거나 businesses에 병합한다.
- `region_stats` 집계 기준은 establishments로 재정의한다(사업장 수). 사업자 수 기준이 필요하면 `COUNT(DISTINCT COALESCE(biz_no, CAST(establishment_id AS CHAR)))`로 계산한다.

## 4. 소스별 수집 설계
| 소스 | 방식 | 갱신 | 핵심 컬럼 | bizno |
|------|------|------|-----------|-------|
| 통신판매 파일 | 관리자 업로드(CSV) | 주간 | 상호, 사업자등록번호, 대표자명, 도로명주소, 신고일자, 업소상태 | 있음 |
| 고용·산재 가입현황 파일 | 관리자 업로드(CSV) | 연간 | 사업장명, 주소, 상시근로자 수, 성립일자, 사업자등록번호, 사업장관리번호 | 확인 필요(일부 마스킹 시 상호+주소 폴백) |
| 지방행정 인허가 | 관리자 업로드(CSV) | 월 마감+일 변동 | 인허가번호, 영업상태, 사업장명, 지번/도로명주소, 좌표(EPSG:5174→WGS84 변환) | 없음 |
| SBIZ 상가정보 | 기존 API 수집 재사용 | 분기 | bizesId, 상호, 업종코드, 주소, 위경도 | 없음 |
| NPS | 기존 적재 유지 | 월별 | 사업장명, 주소, 가입자수, 법정동코드 | 마스킹됨 |

- 인코딩: 소스마다 UTF-8/CP949가 섞여 있어 어댑터별로 디텍션한다(SBIZ 코드 파일은 CP949였음).
- 업로드 경로: 기존 NPS 임포트와 동일하게 서버 파일 경로 지정 방식을 기본으로 하고, HTTP 멀티파트 업로드는 후속 개선으로 둔다.

## 5. 매칭 및 우선순위 규칙
1. 사업자등록번호 exact (10자리) → 동일 사업자로 병합.
2. 상호 정규화(OpenDART식 정규화 재사용) + 도로명주소 정규화 exact → 병합.
3. 상호 정규화 + 좌표 근접(반경 50m 이내) → 병합 후보로 표시하고 자동 병합.
4. 그 외는 사업장 단위로 신규 적재하되 business_id는 NULL로 둔다.
- 표시 우선순위: 상호·대표자는 통신판매/금융위 > 고용산재 > NPS. 인원은 고용산재 상시근로자 > NPS 최신 가입자. 주소·좌표는 소스 좌표 보유 건 우선.

## 6. 후처리 파이프라인
1. **NTS 상태검증**: 기존 배치 재사용 (100건 단위 호출, 일 쿼터 내 분산).
2. **법정동 매핑**: P2 파이프라인 재사용 (로컬 파싱 → juso 보강). 인허가 주소도 동일 적용.
3. **좌표**: 소스 좌표 우선(인허가는 EPSG:5174→WGS84 변환), 없으면 우편번호 중심점, 마지막으로 Naver/Kakao 지오코딩 배치.
4. **업종 매핑**: 047의 `industry_code_maps` 적용. 공식 연계표(NTS↔KSIC, SBIZ 연계, 고용보험=KSIC) 우선, 인허가·산재는 수동 큐레이션.
5. **집계 갱신**: `region_stats`를 establishments 기준으로 재계산.

## 7. 구현 단계
| 단계 | 내용 | 선행 조건 |
|------|------|-----------|
| P4-1 | DDL(3장) + 고용·산재 파일 어댑터·적재 배치로 파이프라인 검증 | 파일 샘플 확보 |
| P4-2 | 통신판매 파일 어댑터 + 인허가 어댑터(좌표 변환 포함) | 파일 샘플 확보 |
| P4-3 | 매칭 고도화 + 검색/지도 전환(establishments 기반) | P4-1/2 적재 데이터 |
| P4-4 | 업종 매핑 큐레이션(인허가 195종), NTS 검증 배치 확대 | 047 매핑 테이블 적재 |

## 8. 한계 및 리스크
- **자동 다운로드 미확보**: 포털 파일 링크가 JS/AJAX 구조이고 자동 요청이 제한적이라, 1차 수집은 관리자 업로드로 설계한다. 자동 다운로드 URL 확보는 후속 과제다.
- **재무정보 한계**: OpenDART·금융위 재무는 공시·등재 법인에 한정된다. 비상장·개인사업자 재무는 공공데이터에 없으며, 없는 것이 정상이다.
- **대표자 한계**: 통신판매 신고자와 금융위 등재 법인만 대표자명을 확보할 수 있다.
- **모집단 편향**: 무신고·무인가 1인 사업자는 union에도 포함되지 않을 수 있다. 볼타 347만과 정확히 같은 모집단은 아니다.
- **기존 데이터 정합성**: 마스킹된 biz_no로 생성된 기존 companies 레코드는 P4 전환 시 businesses와 재매핑이 필요하다.

## 9. 참고 자료
- `046` 공공데이터 수집 출처 조사, `047` 업종 코드 표준화 조사
- 공정거래위원회_통신판매사업자정보파일: https://www.data.go.kr/data/15083251/fileData.do
- 근로복지공단_고용 산재보험 가입 현황: https://www.data.go.kr/data/15002150/fileData.do
- 지방행정 인허가데이터: 공공데이터포털 통합 제공 (localdata.go.kr는 2026-04-16 폐쇄). 업종별 파일/API 데이터셋에서 수집

---
*작성일: 2026-12-22*
