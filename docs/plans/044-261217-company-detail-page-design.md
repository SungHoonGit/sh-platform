# 044-261217 기업 상세페이지 설계 문서

## 개요
- **목적**: 볼타(`bolta.io/biz/{사업자번호}`) 수준의 기업 상세페이지를 Company Insight에서 제공한다.
- **범위**: 상세 API 응답 확장, 상세 화면 UI, 검색 확장(회사명/사업자번호/주소), 최근 본 사업자(브라우저 로컬 저장), 추가 OpenAPI 활용신청 목록.
- **작성일**: 2026-12-17
- **작성자**: AI Assistant / 사용자

## 1. 배경 및 이유
- 현재 상세 API(`GET /api/v1/companies/{id}`)는 `companies` 기본 컬럼만 반환하고, 화면에는 상세 라우트가 없다.
- 볼타 상세페이지는 기본정보·사업자 상태·사업규모·보험별 인원·인원추이·등기정보·변경이력을 한 화면에 보여준다.
- 공공데이터 OpenAPI 4종(NPS/NTS/FSC/SBIZ) 어댑터는 이미 적재·스냅샷 저장까지 구현되어 있어, 저장된 데이터를 상세 응답으로 조합하는 것이 1단계다.

## 2. 요구 사항
### 2.1 기능 요구 사항
- [x] FR-001: 상세 API가 주소 목록, NPS 월별 인원추이(최근 24개월), NTS 최신 상태 스냅샷, FSC 최신 재무 스냅샷을 함께 반환한다.
- [x] FR-002: 검색 API가 회사명·사업자등록번호·주소 부분일치를 지원한다.
- [x] FR-003: 상세 라우트 `/company/companies/{id}`를 제공하고 검색결과/지도 마커에서 이동한다.
- [x] FR-004: 최근 본 사업자를 브라우저 `localStorage`에 최대 10건 저장하고 검색 화면에 표시한다.
- [x] FR-005: 데이터가 없는 섹션은 "데이터 없음/적재 후 표시"로 구분 표시한다(0과 미보유 구분).
- [ ] FR-006(후속): 고용/산재보험별 인원, 기업 기본정보(대표자·개업일·법인등록번호·업종) 보강.
- [ ] FR-007(후속): 등기정보는 공개 API가 없어 외부 열람 안내만 제공한다.

### 2.2 비기능 요구 사항
- 검색·상세 조회는 외부 API를 실시간 호출하지 않고 자체 DB만 조회한다.
- 최근 본 사업자는 서버로 전송하지 않는다(개인정보/열람기록 서버 미보관).
- 새 기준 데이터/매핑은 하드코딩하지 않고 DB+API를 우선한다.

## 3. 설계
### 3.1 볼타 상세 섹션과 데이터 출처
| 섹션 | 표시 항목 | 데이터 출처 | 현재 상태 |
|------|-----------|-------------|-----------|
| 기본정보 | 상호명, 사업자등록번호, 대표자, 개업일, 법인등록번호, 업종, 종업원 수, DART 코드 | `companies` | 일부 컬럼은 소스 미연동(대표자·개업일 등) |
| 사업자 상태 | 영업 상태, 과세 유형, 과세유형 전환일, 폐업일, 확인일 | `source_snapshots`(`NTS_BIZ_STATUS`) + `companies.company_status` | 구현됨(동기화 시) |
| 사업 규모/재무 | 사업연도, 재무제표 구분, 기준일, 요약재무 항목 | `source_snapshots`(`FSC_FINANCE`) 원문 필드 | 응답 구현됨, 항목명 정규화는 후속 |
| 보험별 인원 | 국민연금 가입자수 / 고용·산재보험 인원 | `nps_workplace_monthly` / 근로복지공단 API | 국민연금만 구현 |
| 인원 추이 | 최근 24개월 가입자수·취득·상실·고지금액 | `nps_workplace_monthly`(`company_id`) | 구현됨(월별 합산) |
| 주소/위치 | 주소 목록, 우편번호, 좌표 | `company_addresses` | 구현됨 |
| 등기정보 | 임원, 자본금, 주식수 | 공개 OpenAPI 없음 | 외부 확인 안내 |
| 변경이력 | 상태/과세유형/주소 변경 이력 | `source_snapshots` 이력 | 후속(현재 최신만 표시) |

### 3.2 API 스펙
`GET /api/v1/companies/{id}` 응답 `CompanyDetail` 확장:
```json
{
  "id": 1, "displayName": "회사명", "bizNo": "1234567890",
  "corpRegNo": "1101110000000", "dartCorpCode": null,
  "representativeName": null, "companyStatus": "ACTIVE",
  "foundedDate": null, "employeeCount": null, "industryName": null,
  "addresses": [{ "addressType": "WORKPLACE", "addressText": "...", "postalCode": "...", "latitude": 37.5, "longitude": 127.0, "primary": true }],
  "employmentTrend": [{ "referenceYyyymm": "202610", "employeeCount": null, "subscriberCount": 10, "newJoinCount": 1, "lostJoinCount": 0, "monthlyCharge": 1000000 }],
  "businessStatus": { "status": "계속사업자", "taxType": "일반과세자", "taxTypeCd": "01", "endDate": "", "taxTypeChangeDate": "", "checkedAt": "2026-12-01T09:00:00" },
  "financial": { "bizYear": "2025", "statementType": "재무상태표", "baseDate": "20250331", "collectedAt": "...", "fields": { "enpSaleAmt": "1000" } }
}
```
`GET /api/v1/companies?q=&limit=` 검색 조건:
- 회사명 부분일치(대소문자 무시)
- 검색어에서 추출한 숫자로 `biz_no` 부분일치(예: `123-45` → `12345`)
- `company_addresses.address_text` 부분일치

### 3.3 화면 설계
- 라우트: `/company/companies/{id}` (`SpaFallbackController` 포워딩, `SecurityConfig` permitAll).
- `DetailPage.tsx`: 기본정보/사업자 상태/주소·위치/등기정보/사업 규모·재무/인원 추이 카드.
- `SearchPage.tsx`: 검색어 없을 때 최근 본 사업자 목록 표시, 결과 클릭 시 상세 이동.
- `MapPage.tsx`: 마커 클릭 시 상세 이동.
- 진입 시 `pushRecent()`로 최근 본 사업자 기록.

### 3.4 최근 본 사업자 저장소 (쿠키 vs localStorage)
- **localStorage** 사용: 키 `company-insight:recent`.
- 저장 값: `{ id, displayName, bizNo, viewedAt }`, 중복 제거 후 최신순 최대 10건.
- 쿠키를 쓰지 않는 이유: 서버 요청마다 자동 전송 불필요, 4KB 용량 제한, 개인 열람기록을 서버로 보내지 않기 위함.
- 비공개 모드/용량 오류는 무시(try/catch)하고 UI에 "이 브라우저에만 저장됩니다" 표시.

### 3.5 추가 OpenAPI 활용신청 필요 목록
공공데이터포털의 동일 인증키(`DATA_GO_KR_SERVICE_KEY`)를 재사용하되, **API별 활용신청은 개별 승인**이 필요하다.

| 우선순위 | API | data.go.kr ID | 용도 | 비고 |
|----------|-----|---------------|------|------|
| 1 | 근로복지공단_고용/산재보험 현황정보 | 15059256 | 고용·산재보험별 사업장 인원 | 요청 `v_saeopjaDrno`(사업자등록번호), `opaBoheomFg`(1 산재/2 고용), XML 응답 |
| 2 | 금융위원회_기업기본정보 | 15043184 | 대표자, 설립일, 법인등록번호↔사업자번호 매핑, 주소, 업종 | `getCorpOutline_V2`, 조회 키 `crno`/`corpNm` (사업자번호 단독 조회 불가) |
| 3 | OpenDART | 별도 API 키 | 법인 개황·공시 | `OPENDART_API_KEY` 별도 발급, 상장/외감 법인 위주 |
| 선택 | 국민건강보험공단 사업장 가입자수 | 포털 검색 | 건강보험 인원 | 볼타 보험별 인원 보강용 |
| 제외 | 국세청 사업자등록정보 상세 | - | 대표자/개업일 | 공개 OpenAPI 없음(상태/과세유형만 제공) |
| 제외 | 등기부등본 | - | 임원/자본금/주식수 | 공개 API 없음 — 법원 인터넷등기소 열람 안내 |

### 3.6 Future: 보강 후 매핑
- `companies.representative_name`, `founded_date`, `corp_reg_no`, `industry_name`은 금융위 기업기본정보/OpenDART 적재 시 보강한다.
- `nps_workplace_monthly`의 `company_id` 채움 여부를 확인해 인원 추이 누락을 방지한다.
- `source_snapshots` 이력에서 변경이력(상태/과세유형 전환) 타임라인을 생성한다.

## 4. 구현 계획
| 단계 | 내용 | 상태 |
|------|------|------|
| Phase 1 | 상세 API 확장, 검색 확장, 상세 화면, 최근 본 사업자, 문서 | 완료 |
| Phase 2 | 근로복지공단 고용/산재보험 API 활용신청·어댑터 | 대기 |
| Phase 3 | 금융위 기업기본정보 + OpenDART 매핑으로 기본정보 보강 | 대기 |
| Phase 4 | 변경이력 타임라인, 재무 항목 정규화/차트 | 대기 |

## 5. 참고 자료
- `docs/plans/041-261216-company-insight-platform-design.md`
- `docs/plans/042-261216-company-insight-data-sources-design.md`
- `docs/plans/043-261216-company-insight-integration-design.md`
- 공공데이터포털: 근로복지공단 고용/산재보험 현황정보(15059256), 금융위원회 기업기본정보(15043184)

---
*작성일: 2026-12-17*
