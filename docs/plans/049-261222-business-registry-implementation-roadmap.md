# 049-261222-사업자 레지스트리 구현 로드맵 문서

## 개요
- **목적**: 설계 045~048을 하나의 실행 계획으로 통합한다. 단계별 산출물, 선행 조건, 검증 기준을 고정해 P4 구현 착수 시 혼선을 없앤다.
- **범위**: 공공데이터 기반 전국 사업자 검색/지도 DB 구축 (상용 API 배제).
- **작성일**: 2026-12-22
- **작성자**: AI Assistant

## 1. 전체 그림
```
[공공 파일/API 수집] → [staging 정규화] → [매칭/병합] → [businesses·establishments 정본]
                                                              │
        ┌─────────────────────────────────────────────────────┘
        ▼
[후처리: NTS 검증 · 법정동 매핑 · 좌표 보강 · 업종 매핑(047) · region_stats 갱신]
        │
        ▼
[검색(사업자 단위) · 지도(사업장 단위 집계/포인트) · 상세(재무·인원·상태)]
```

## 2. 단계별 계획
### P4-0 사전 검증 (완료)
- 산출물: 046(출처 조사), 047(업종 코드 표준화), 048(통합 설계), diag 프로브 결과.
- 잔여 과제: 파일 3종 실물 샘플의 행수·bizno 결측률. 파일 확보는 P4-1 착수 시점에 서버 업로드로 병행한다.

### P4-1 수집 기반 + 고용·산재 파일 어댑터 (첫 구현)
- DDL v9: `businesses`, `establishments`, `establishment_sources` (048 §3 스키마).
- 수집 프레임: 파일 경로 지정 적재(기존 NPS 임포트 패턴 재사용), 인코딩 디텍션(UTF-8/CP949), 컬럼 별칭 매핑, 배치 단위 upsert + `ingestion_runs` 기록.
- 고용·산재 어댑터: 사업장명, 주소, 우편번호, 상시근로자 수, 고용업종명→KSIC 매핑(047), 사업자등록번호, 사업장관리번호.
- 검증 기준: 샘플 파일 행수 대비 적재 행수, bizno 결측률, 중복 제거 후 establishment 수, diag 카운트 대조.

### P4-2 통신판매 + 인허가 어댑터
- 통신판매 어댑터: 통신판매번호 PK, bizno exact 병합, 대표자명·전화번호 보존.
- 인허가 어댑터: 195종 공통 컬럼 파싱, 좌표 EPSG:5174→WGS84 변환. 업종명은 원본 보존 후 047 수동 매핑(음식·숙박·의료 등 도메인 업종 우선).
- 검증 기준: 소스별 매칭률(bizno exact / 상호+주소 / 좌표 근접 / 미매칭) 리포트.

### P4-3 매칭 고도화 + 검색/지도 전환
- establishments 기반 검색 API(사업자 그룹핑) + 지도 포인트/클러스터를 establishments로 전환. 기존 companies 검색은 폴백으로 유지하다가 전환 후 제거한다.
- region_stats 집계를 establishments 기준으로 재정의한다(사업장 수 기본, 사업자 수는 DISTINCT biz_no).
- 검증 기준: 이너인포 등 기존 누락 케이스가 검색되는지, 지도 카운트와 DB 카운트 일치.

### P4-4 업종 매핑 완성 + 상태 검증 확대
- `industry_codes`/`industry_code_maps` 적재(KSIC 11차, SBIZ 247, 국세청 연계표, 고용보험=KSIC). 인허가 195종 수동 매핑 큐레이션.
- NTS 상태검증 배치를 establishments bizno 대상으로 확대 실행.
- 검증 기준: 업종별 검색/분포 카운트, 미매핑 코드 표본 점검.

### P5 (후속) 고도화
- 역지오코딩 보강(법정동 미매핑분), 건물DB 기반 건물 그룹핑 정밀화, 재무 핵심지표(공시 법인 한정) 고도화, 자동 다운로드 URL 확보 시 무인 수집 전환.

## 3. DDL 예정 목록
| 버전 | 내용 |
|------|------|
| v9 | businesses, establishments, establishment_sources |
| v10 | industry_codes, industry_code_maps, legal_districts 이력 컬럼(valid_from/valid_to/is_active) |

## 4. API 예정 목록
| API | 용도 |
|-----|------|
| POST /api/v1/admin/registry/import/file | 소스 파일 적재 트리거(sourceSystem, filePath) |
| GET /api/v1/admin/registry/import/status | 적재 진행 상태 |
| GET /api/v1/companies (검색 전환 시) | businesses/establishments 기반 검색 |
| GET /api/v1/companies/map/clusters (전환 시) | establishments 기준 집계 |

## 5. 품질 검증 체크리스트 (단계 공통)
- [ ] 원본 행수 = staging 행수 (누락 없음)
- [ ] bizno 결측률·고유 bizno 수·매칭률 리포트 확인
- [ ] 동일 bizno 다사업장 집계가 businesses/establishments 관계와 일치
- [ ] 주소 법정동 매핑률, 좌표 보유율 확인
- [ ] 검색 응답시간(검색중 멈춤 재발 여부) 확인
- [ ] diag 카운트와 화면 카운트 대조

## 6. 리스크 및 대응
| 리스크 | 대응 |
|--------|------|
| 포털 파일 자동 다운로드 불가 | 1차는 관리자 업로드, 자동화는 후속 과제 |
| 파일별 bizno 마스킹/결측 | 상호+주소, 좌표 근접 매칭 폴백 |
| 인허가 좌표계(EPSG:5174) | 수집 시 변환, 검증 표본으로 오차 확인 |
| KSIC 제12차 개정 | 코드 이력 정책(047/048)으로 흡수 |
| 기존 companies와의 정합성 | 병행 운영 후 전환, 폴백 유지 |

## 7. 참고 자료
- `045` 사업자등록 레지스트리·법정동 매핑 설계, `046` 공공데이터 수집 출처 조사, `047` 업종 코드 표준화 조사, `048` 사업자 레지스트리 통합 설계
- API·파일 링크 단일 관리처: `docs/guides/013-261222-company-insight-api-registry-guide.md`

---
*작성일: 2026-12-22*
