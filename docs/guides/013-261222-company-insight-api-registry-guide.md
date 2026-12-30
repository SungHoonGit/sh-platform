# 013-261222-company-insight API 레지스트리 가이드

## 개요
- **목적**: company-insight가 사용하는 모든 OpenAPI·파일데이터의 링크, 키, 승인 상태, 갱신 주기를 한곳에서 관리한다. 승인·키 변경 시 이 문서를 단일 소스로 갱신한다.
- **작성일**: 2026-12-22
- **작성자**: AI Assistant

## 1. OpenAPI (사용 중)
| 소스 | 상세 페이지 | 호출 주소 | 키 (env) | 상태 | 코드 위치 |
|------|-------------|-----------|----------|------|-----------|
| 국민연금 가입 사업장 (odcloud) | https://infuser.odcloud.kr/oas/docs?namespace=15083277/v1 | `https://api.odcloud.kr/api/15083277/v1/{uddi}` | `DATA_GO_KR_SERVICE_KEY`, `NPS_API_UDDI` | 정상 | `infrastructure/nps/` |
| 국세청 사업자등록 상태조회 | https://www.data.go.kr/data/15081808/openapi.do | `https://api.odcloud.kr/api/nts-businessman/v1/status` | `DATA_GO_KR_SERVICE_KEY` | 정상 | `infrastructure/nts/` |
| OpenDART | https://opendart.fss.or.kr | `https://opendart.fss.or.kr/api/corpCode.xml`, `/api/company.json` | `OPENDART_API_KEY` | 정상(corpCode 캐시 적용) | `infrastructure/opendart/` |
| 금융위 기업기본정보 | https://www.data.go.kr/data/15043184/openapi.do | `https://apis.data.go.kr/1160100/service/GetCorpBasicInfoService_V2/getCorpOutline_V2` | `DATA_GO_KR_SERVICE_KEY` | 승인 완료·200 확인 | `infrastructure/fsc/` |
| 금융위 기업 재무정보 | https://www.data.go.kr/data/15043459/openapi.do | `https://apis.data.go.kr/1160100/service/GetFinaStatInfoService_V2/getSummFinaStat_V2` | `DATA_GO_KR_SERVICE_KEY` | 정상(표본) | `infrastructure/fsc/` |
| 근로복지공단 고용·산재 현황 | https://www.data.go.kr/data/15059256/openapi.do | `https://apis.data.go.kr/B490001/gySjbPstateInfoService/getGySjBoheomBsshItem` | `DATA_GO_KR_SERVICE_KEY` | 승인 완료·200 확인 | `infrastructure/kcomwel/` |
| 소상공인 상가(상권)정보 | https://www.data.go.kr/data/15012005/openapi.do | `https://apis.data.go.kr/B553077/api/open/sdsc2/storeListInRectangle` 외 | `DATA_GO_KR_SERVICE_KEY` | 정상 (수집 실행 필요) | `infrastructure/sbiz/` |
| 행안부 법정동코드 | https://www.data.go.kr/data/15077871/openapi.do | `https://apis.data.go.kr/1741000/StanReginCd/getStanReginCdList` | `DATA_GO_KR_SERVICE_KEY` | 승인 완료·200 확인 | `infrastructure/region/` |
| 도로명주소 검색 (juso) | https://business.juso.go.kr | `https://business.juso.go.kr/addrlink/addrLinkApi.do` | `JUSO_CONFIRM_KEY` | 운영키 등록·200 확인 | `infrastructure/region/` |
| Naver 지오코딩 | https://console.ncloud.com (AI NAVER API > Maps) | `https://maps.apigw.ntruss.com/map-geocode/v2/geocode` | `NAVER_GEOCODING_CLIENT_ID/SECRET` | 정상(표본 totalCount=0 이슈) | `infrastructure/geocode/` |
| Naver 역지오코딩 | https://console.ncloud.com | `https://maps.apigw.ntruss.com/map-reversegeocode/v2/gc` | `NAVER_GEOCODING_CLIENT_ID/SECRET` | 상품 구독 후 200 확인 | `infrastructure/geocode/` |
| Kakao 행정구역 변환 | https://developers.kakao.com | `https://dapi.kakao.com/v2/local/geo/coord2regioncode.json` | `KAKAO_REST_API_KEY` | 등록·200 확인(일 100,000건 무료 쿼터) | (미연동, 백업) |
| Naver Map JS | https://console.ncloud.com | `https://oapi.map.naver.com/openapi/v3/maps.js` | `NAVER_MAP_CLIENT_ID` | 정상 | 프론트 |
| OSM Nominatim | https://nominatim.openstreetmap.org | `https://nominatim.openstreetmap.org/search` | `OSM_NOMINATIM_USER_AGENT` | 우편번호 중심점 fallback | `infrastructure/geocode/` |

## 2. 파일데이터 (수집 예정·대기)
| 소스 | 상세 페이지 | 다운로드 | 갱신 | 상태 |
|------|-------------|----------|------|------|
| 통신판매사업자정보파일 | https://www.data.go.kr/data/15083251/fileData.do | https://www.ftc.go.kr/www/sub.do?key=255 (지역별 zip) | 주간 | 샘플 확보 대기 |
| 고용·산재 가입현황 | https://www.data.go.kr/data/15002150/fileData.do | 포털 파일 다운로드 | 연간 | 샘플 확보 대기 |
| 지방행정 인허가 (195종) | https://www.data.go.kr/data/15045016/fileData.do (예: 일반음식점 파일) | 공공데이터포털 업종별 파일/API (localdata.go.kr는 2026-04-16 폐쇄) | 월 마감+일 변동 | 통합 제공 전환 중, 샘플 확보 대기 |
| SBIZ 상가(상권)정보 파일 | https://www.data.go.kr/data/15083033/fileData.do | 포털 파일 다운로드 | 분기 | API 경로로 대체 가능 |
| SBIZ 상권 업종코드 | https://www.data.go.kr/data/15067631/fileData.do | 포털 파일 다운로드 | 수시 | 코드 파일 확보 완료(분석용) |
| 도로명주소 건물DB | https://business.juso.go.kr (주소정보 다운로드) | 본인인증 후 다운로드 | 일간 | 미확보 |
| 국세청 업종코드 연계표 | 홈택스 기준·단순경비율 메뉴 배포 파일 | https://teht.hometax.go.kr/doc/rn/a/a/업종코드-표준산업분류%20연계표.csv | 귀속연도별 | 확보·분석 완료(047) |

## 3. 미신청·보류
| 소스 | 상세 페이지 | 상태 | 비고 |
|------|-------------|------|------|
| 국토교통부 건축HUB 건축물대장 | https://www.data.go.kr/data/15134735/openapi.do | 미신청 (자동승인 안내) | 건물 단위 보강용, 우선순위 낮음 |
| SGIS 주소경계 | https://sgis.kostat.go.kr/developer | 보류 | 코드 체계 혼재, 본 서비스에서 불필요 판단 |

## 4. 관리 규칙
- 키는 서버 `/home/ubuntu/sh-platform/.env`에만 둔다. 코드와 문서에는 키 값을 적지 않으며, 진단(diag-ssh.yml)은 길이만 출력한다.
- 공공데이터포털 API는 서비스별로 활용신청이 따로 필요하다. 승인 상태가 바뀌면 §1 표와 diag 스모크 결과를 함께 갱신한다.
- 신규 API 추가 절차: ① 포털 활용신청 → ② 서버 .env 키 등록 → ③ `application.yml`에 설정 추가 → ④ 클라이언트 구현 → ⑤ diag 스모크 검증 → ⑥ 이 문서 갱신.
- 스모크 실행: `gh workflow run diag-ssh.yml` (서버 진단, 키는 마스킹).

## 5. 참고 자료
- 설계 `045`(법정동 매핑), `046`(수집 출처 조사), `047`(업종 코드 표준화), `048`(통합 설계), `049`(구현 로드맵)

---
*작성일: 2026-12-22*
