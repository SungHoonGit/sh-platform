# Company Insight 데이터 POC 결과

- 작성일: 2026-12-16
- 상태: 준비됨(실데이터/키 입력 대기)
- 원칙: 운영 DB 적재 금지, API Key/원문 데이터 로그 출력 금지

## 입력(로컬/환경변수)
- NPS CSV: `NPS_CSV_PATH` (월간 CSV 원본 파일 경로)
- 국세청: `DATA_GO_KR_SERVICE_KEY`
- 금융위원회: `DATA_GO_KR_SERVICE_KEY` (동일 포털 키 사용 시 확인 필요)
- OpenDART: `OPENDART_API_KEY`
- NAVER Geocoding: `NAVER_GEOCODING_CLIENT_ID`, `NAVER_GEOCODING_CLIENT_SECRET`

## 1) 국민연금 CSV (파일데이터)
- [ ] 최신 월간 CSV 다운로드/보관(파일명+SHA256 기록)
- [ ] 인코딩/구분자/따옴표/헤더 확인
- [ ] 사업자등록번호 전체 10자리 여부(마스킹 여부) 확인
- [ ] 주요 컬럼 존재 확인: 자료생성년월, 사업장명, 사업자등록번호, 주소, 가입자수, 신규취득자수, 상실가입자수
- [ ] 표본 5개 적재 가능성 점검(운영 DB 미적재)

실행:
```bash
python scripts/company_insight_nps_poc.py --csv "$NPS_CSV_PATH"
```

## 2) 국세청 사업자 상태조회 (NTS)
- [ ] 테스트 사업자번호 3~5개 상태조회
- [ ] 요청/응답 필드/오류코드 기록
- [ ] 상태/과세유형/폐업일/조회시각 저장 규칙 확정

## 3) 금융위원회 기업 재무정보 (FSC)
- [ ] 표본 5~10개 crno+bizYear 조회
- [ ] 사업자번호↔법인등록번호 매핑 출처 확인
- [ ] 조회 가능 기업/사업연도 범위·자료없음 응답 구분

## 4) 식별자 매핑 판정
| 표본 | 사업자번호 | 법인등록번호 | DART고유번호 | 매칭근거 | 결과 |
|---|---|---|---|---|---|
|  |  |  |  |  | PENDING |

## 5) OpenDART / NAVER
- [ ] OpenDART corp_code 매핑 표본 확인
- [ ] NAVER Geocoding 주소 10건 좌표 변환 성공률 기록

## 결론/차단 이슈
- 실데이터 CSV/승인된 API 키 필요. 키는 `.env`(서버 SSOT) / GitHub Secrets(워크플로용)에만 보관.
