# 명소 추가 조사 2차

2026-11-30에 열린 관측지를 크게 늘리려고 새 후보를 찾은 기록이다. 그날과 2026-12-01 기준의 스냅샷이다. 앞선 조사는
[spots.md](spots.md)와 [spots-additions.md](spots-additions.md)에 있고, 이 조사로 무엇을 정했는지는 `docs/decisions.md`의
2026-11-30 "명소 84곳 추가와 태그" 항목에 있다.

## 왜 조사했나

써 보던 사람이 목록이 너무 작다고 했고, 수도권에서 쉽게 갈 수 있는 곳이 없다는 점을 짚었다. 은하수가 보이는 어두운 곳만
넣어 온 탓에 서울에서 두 시간 안에 닿는 곳은 벗고개를 비롯해 몇 곳뿐이었다. 요청은 네 가지였다.

- 은하수 급은 아니어도 별이 그럭저럭 보이고 가기 쉬운 곳(벗고개 같은 곳)을 넣는다.
- 별은 제한적이어도 분위기가 좋아 데이트와 사진으로 찾는 곳을 넣고, 그 사실을 솔직히 적는다.
- 차를 대고 40분 안쪽으로 걸어가는 곳(황매산 별빛언덕 같은 곳)도 넣는다.
- 명소를 성격별로 골라 볼 수 있게 태그를 붙인다.

## 어떻게 조사했나

- 지역을 나눠 찾았다: 강원, 경기·충청, 전라, 경북·제주, 수도권 근처, 경남. 네이버 블로그, 뉴스, 티스토리, 브런치,
  디시인사이드, 유튜브를 검색했고 네이버 카페는 열지 않았다.
- 곳마다 확인한 것은 앞선 조사와 같다. 누구나 밤에 가서 볼 수 있는지, 차를 대는 지점과 좌표, 밤 출입(요금, 문 여는 시간,
  통제, 화장실), 별을 봤다는 근거다. 근거는 독립된 글 둘 이상을 원칙으로 했고, 하나뿐인 곳은 아래에 따로 적었다.
- 좌표는 OpenStreetMap, 한국관광공사, 국가유산청, 지자체, 위키백과에서만 읽었다. 카카오와 네이버 지도의 좌표는 약관상 저장할 수 없어 쓰지 않았다.
  차를 대는 자리를 특정하지 못하면 "(대략)"이라고 적었다.
- 그 좌표로 하늘 밝기와 직접 보이는 불빛을 계산했다(`scripts/lightpollution`, 값은 그곳의 README).
- 서울시청에서의 주행 시간은 OSRM으로 쟀다(교통 상황 없이, 2026-12-01).
- 근거를 찾지 못한 항목은 "확인 못 함"으로 두었다.

한계가 있다. 현장에 가 보지 않았다. 근거는 거의 블로그 후기와 기사이고, 블로그 글은 쓴 날 이후의 통제와 공사를 알려 주지 않는다.
네이버 카페와 인스타그램은 열 수 없어 반영하지 못했다. 찾지 못한 것이지 없는 것이 아니다.

## 넣은 곳

번호 90부터 173까지 84곳이다. 유형은 어두운 곳 35, 분위기 25, 가기 쉬운 곳 16, 짧게 걷는 곳 8이다. 유형은 조사할 때 붙인
이름이고 화면에는 나가지 않는다. 하늘 밝기는 자연 밤하늘의 몇 배인지, 직접 보이는 불빛은 지형 너머로 보이는 먼 불빛의
지수이고 괄호는 둘레 여덟 곳까지 계산한 가장 작은 값과 큰 값이다. 서울시청에서의 분은 제주를 뺀 곳만 적었다.

"(대략)"이 붙은 좌표는 그 자리의 정확한 위치가 아니라 가까운 건물, 고갯마루, 문화유산의 좌표다. 이런 곳도 직접 보이는
불빛을 계산해 넣었다(이유는 decisions의 같은 항목).

| 번호 | 이름 | 유형 | 좌표의 출처 | 밤 출입 | 근거 | 하늘 밝기 | 직접 보이는 불빛 | 서울시청에서(분) | 태그 |
|---|---|---|---|---|---|---|---|---|---|
| 90 | 영월 수라리재 | 어두운 곳 | OpenStreetMap의 고갯마루(saddle). 데크는 조금 아래 (대략) | 상시, 무료. 화장실 없음 | [영월 은하수 명소 수라리재와 솔고개 소나무 가는 법](https://blog.naver.com/gim_melting/224289884400), [영월 수라리재와 솔고개에서 4월 은하수를 담다](https://blog.naver.com/bukchonjinsa/223847692841) | 2.42 | 0.17 (0.061~0.4) | 158 |  |
| 91 | 영월 솔고개 소나무 | 어두운 곳 | OpenStreetMap의 주차장 | 상시, 무료. 화장실 있음 | [영월 솔고개 소나무, 강원도 은하수와 별구경 하기 좋은 곳](https://blog.naver.com/ox3_3xo/222753955447), [영월 솔고개 소나무 은하수](https://blog.naver.com/hong0691/223820615352) | 2.39 | 0.17 (0.135~0.195) | 167 | PHOTO |
| 92 | 평창 운두령 | 어두운 곳 | OpenStreetMap의 쉼터 화장실 옆 | 상시, 무료. 탐방로는 밤 출입 금지 | [강원도 운두령 별출사](https://blog.naver.com/wls7870/220790757664), [운두령 은하수와 대기광](https://blog.naver.com/jisoo_rkdwltn/221999110171) | 1.92 | 0.21 (0.089~0.56) | 157 |  |
| 93 | 태백 귀네미마을 | 어두운 곳 | OpenStreetMap의 능선 농로(track) (대략) | 통제 여부 확인 못 함. 주차장과 화장실 없음 | [태백 가볼 만한 곳 바람의 언덕과 귀네미마을](https://blog.naver.com/opeth_choi/223012876498), [귀네미마을 은하수](https://blog.naver.com/spaid48/221355834720) | 2.31 | 0.45 (0.121~0.601) | 240 |  |
| 94 | 원주 용소막성당 | 분위기 | 국가유산청의 성당 건물 좌표 | 마당은 열려 있음. 주차와 화장실 확인 못 함 | [은하수 촬영지 용소막성당](https://blog.naver.com/dlwm08/223437487639), [원주 용소막성당 은하수와 타임랩스](https://blog.naver.com/hong0691/223474989470) | 4.99 | 1.63 (0.787~2.041) | 106 | EASY_ACCESS, PHOTO |
| 95 | 평창 대관령 옛 휴게소 | 어두운 곳 | OpenStreetMap의 주차장(way 469371488) | 상시, 무료. 화장실은 길 건너 | [폭염 날릴 차박 성지 대관령 휴게소, 은하수는 덤](https://blog.naver.com/jungbach1/223948663709), [대관령으로 은하수 차박 떠나볼까](https://blog.naver.com/the_trip_/223718224936) | 3.83 | 0.16 (0.037~0.624) | 159 |  |
| 96 | 양양 구룡령 정상 | 어두운 곳 | OpenStreetMap의 방문자센터 건물(way 587363799). 주차 자리는 그 앞 (대략) | 상시. 화장실 확인 못 함. 폭설 때 통제 | [강원도 로컬이 알려주는 은하수와 별 명소](https://blog.naver.com/gatto_-/224353497853), [강원도 여행 일기: 구룡령 정상의 밤](https://blog.naver.com/overthrmo0n/223705420329) | 1.66 | 0.01 (0.004~0.06) | 163 |  |
| 97 | 춘천 소양강댐 정상 | 가기 쉬운 곳 | OpenStreetMap의 주차장(way 1183794022). 후기의 주차장과 같은지는 확인 못 함 (대략) | 상시, 무료. 조명 22시 소등, 차박 불가 | [나랑 별 보러 가지 않을래](https://www.esquirekorea.co.kr/article/1892639), [첫 은하수 타임랩스를 찍은 소양강댐 은하수](https://blog.naver.com/dejavu2017/222693579681), [22년 첫 은하수 출사, 소양강댐](https://blog.naver.com/doung1129/222713684000) | 4.49 | 0.82 (0.538~2.343) | 99 | EASY_ACCESS |
| 98 | 영월 판운리 섶다리 | 분위기 | OpenStreetMap의 다리(way 1061956791). 주차는 다리 앞 공터 | 상시, 무료. 화장실 밤 개방 확인 못 함 | [영월 주천면 판운리 섶다리 5월 은하수](https://blog.naver.com/t507808/221534618690), [4월 영월 섶다리 은하수](https://blog.naver.com/non_noon/224258974582), [강원도 봄 출사: 영월 섶다리](https://blog.naver.com/wragil1248/224229028712) | 2.96 | 0.06 (0.017~0.087) | 135 | PHOTO |
| 99 | 영월 요선암 | 짧게 걷는 곳 | OpenStreetMap의 바위(way 1210532991). 주차장은 지도에 없음 | 상시, 무료. 걸어서 5~10분, 불빛 없음 | [영월 요선암 돌개구멍 은하수](https://blog.naver.com/deguiver/222093854235), [5월부터 9월까지 은하수 출사지 영월 요선암](https://blog.naver.com/nerv1818/223121592306), [은하수 촬영지 영월 섶다리와 요선암](https://blog.naver.com/365dayoff/222499335627) | 3.34 | 0.31 (0.114~0.743) | 133 | PHOTO |
| 100 | 화천 화음동정사지 | 어두운 곳 | 국가유산청의 유적 좌표 | 상시. 갓길 주차, 화장실 확인 못 함 | [화천 화음동정사지 계곡에서 은하수와 별궤적을 담다](https://blog.naver.com/bukchonjinsa/224255491836), [화음동정사지 은하수](https://blog.naver.com/waterman0120/224059554411), [3월부터 6월까지 은하수 출사지 화천 화음동정사지](https://blog.naver.com/nerv1818/223445091006) | 4.36 | 0.25 (0.176~0.434) | 101 | EASY_ACCESS, PHOTO |
| 101 | 화천 수피령 | 어두운 곳 | OpenStreetMap의 고갯마루(saddle) (대략) | 상시. 최근 방문 글 없음 | [수피령의 밤하늘, 은하수를 보다](https://blog.naver.com/hmmjd17/220405829507), [화천 수피령 별밤](https://blog.naver.com/freelife103/221635916570) | 3.12 | 0.12 (0.053~0.394) | 105 | EASY_ACCESS |
| 102 | 평창 진고개 정상 | 어두운 곳 | OpenStreetMap의 주차장(way 477393370) | 상시, 무료. 탐방로는 밤 출입 금지 | [강원도 진고개에서 만난 은하수](https://blog.naver.com/pcset/220758935046), [강릉 진고개 은하수와 안반데기](https://blog.naver.com/miniminisue/221340324612), [은하수 보러 가는 별 잘 보이는 곳 진고개](https://blog.naver.com/babys75/222583043328) | 2.27 | 0.26 (0.189~0.334) | 156 |  |
| 103 | 태백 매봉산 바람의 언덕 | 어두운 곳 | OpenStreetMap의 정상석. 주차장은 지도에 없음 (대략) | 무료. 여름 성수기 낮에는 차량 통제(셔틀). 밤 통행을 적은 공식 안내는 못 찾음 | [태백 바람의 언덕 통제와 주차 정보](https://blog.naver.com/mt_hikingkorea/223979981316), [태백 매봉산 바람의 언덕 운영 재개](https://www.kwnews.co.kr/page/view/2025072415220985442) | 3.08 | 1.38 (0.531~3.289) | 225 | PHOTO |
| 104 | 태백 태백산 하늘전망대 | 짧게 걷는 곳 | OpenStreetMap의 주차장(way 1223352880) | 광장은 상시. 전망대 밤 출입 시간 확인 못 함 | [태백시 당골광장 하늘전망대에서 은하수 찾기](https://ckaqhd2295.tistory.com/1500), [태백산 하늘전망대, 낮엔 절경 밤엔 별빛](https://www.newsis.com/view/NISX20261028_0003845515) | 3.03 | 0.56 (0.036~0.69) | 201 |  |
| 105 | 삼척 댓재 | 어두운 곳 | OpenStreetMap의 주차장(way 1286936402) | 상시, 무료. 화장실 확인 못 함 | [댓재 은하수](https://blog.naver.com/odd_people/223789522216) | 2.49 | 0.11 (0.081~0.271) | 225 |  |
| 106 | 춘천 배후령 | 가기 쉬운 곳 | OpenStreetMap의 고갯마루(saddle) (대략) | 상시, 무료. 겨울 통제 확인 못 함 | [강원도 별구경 명소 춘천 배후령 별천지](https://blog.naver.com/leesje41/223235755531), [춘천 배후령고개 은하수](https://blog.naver.com/cityhan/220480582050) | 3.7 | 0.13 (0.014~0.682) | 105 | DATE, EASY_ACCESS |
| 107 | 횡성 횡성호수길 망향의동산 | 가기 쉬운 곳 | OpenStreetMap의 주차장(way 961917064) | 밤 주차장 개방 확인 못 함 | [횡성에 별 보러 가지 않을래: 횡성 별 명소 추천](https://blog.naver.com/hsg_3402114/223065288350) | 3.65 | 0.37 (0.198~0.478) | 111 | EASY_ACCESS |
| 108 | 연천 호로고루 | 가기 쉬운 곳 | OpenStreetMap의 유적 안내 지점(node 5348288723) (대략) | 24시간, 무료 | [연천 별 보기 좋은 곳 당포성과 호로고루](https://blog.naver.com/moondiary_/224467203841), [연천 임진강 절벽 위 호로고루성 은하수](https://blog.naver.com/chuliet/224301192706) | 8.59 | 4.00 (2.534~4.451) | 70 | EASY_ACCESS, PHOTO |
| 109 | 양평 구둔역 | 가기 쉬운 곳 | 국가유산청의 역사 건물 좌표 (대략) | 24시간, 무료 | [별사진과 은하수 명소, 양평 구둔역](https://blog.naver.com/ggujibbong/224411460287), [은하수와 반딧불이가 유명한 구둔역](https://blog.naver.com/snaps_russell/224308507269) | 7.73 | 0.75 (0.579~0.869) | 75 | DATE, EASY_ACCESS, PHOTO |
| 110 | 강화 망월돈대 | 가기 쉬운 곳 | 국가유산청의 돈대 좌표. 주차는 바로 옆 공터 (대략) | 상시, 무료. 제방은 군 경계 구역 | [망월돈대 별구경과 촬영 가이드](https://blog.naver.com/gunbro_/223770970655), [강화 망월돈대](https://blog.naver.com/kaij42/223717766942) | 7.38 | 1.66 (0.667~7.397) | 75 | EASY_ACCESS, PHOTO, SEA |
| 111 | 강화 계룡돈대 | 가기 쉬운 곳 | 국가유산청의 돈대 좌표. 주차는 돈대 아래 (대략) | 상시, 무료. 제방은 군 경계 구역 | [강화도 별구경 명소 소개](https://blog.naver.com/gunbro_/223256976335), [계룡돈대 별궤적](https://blog.naver.com/widefoto/222887432427), [강화도 나들이: 석모도 칠면초와 계룡돈대](https://blog.naver.com/balamjae/224005053655) | 7.95 | 4.05 (3.017~5.499) | 73 | EASY_ACCESS, PHOTO, SEA |
| 112 | 강화 석모도 전득이고개 | 가기 쉬운 곳 | OpenStreetMap의 주차장(way 1077205813) | 상시, 무료. 가로등 있음 | [석모도 별 관측 후기와 관측 장소 정리](https://blog.naver.com/yewon-art/224443132116) | 9.69 | 1.30 (0.351~2.921) | 80 | EASY_ACCESS |
| 113 | 포천 화적연 | 가기 쉬운 곳 | 국가유산청의 명승 좌표. 주차장은 지도에 없음 (대략) | 상시, 무료 | [경기 포천 별구경 명소 화적연](https://blog.naver.com/gunbro_/224142525345) | 5.92 | 0.31 (0.067~4.254) | 79 | EASY_ACCESS, PHOTO |
| 114 | 화성 우음도 | 가기 쉬운 곳 | OpenStreetMap의 전망대 건물(way 472266596) (대략) | 주차장은 열려 있음. 주변 공사로 구역이 바뀜 | [경기 화성 우음도에서 보는 겨울 별구경](https://blog.naver.com/starandtour/223679323270), [화성 수섬 삘기꽃 군락지 낮부터 새벽까지](https://blog.naver.com/junsnet/224303168241) | 34.25 | 54.68 (24.375~92.266) | 67 | EASY_ACCESS, PHOTO |
| 115 | 여주 고달사지 | 분위기 | 국가유산청의 사적 좌표. 주차장은 입구 (대략) | 상시, 무료 | [고달사지 별일주와 은하수 촬영](https://blog.naver.com/photojun/221280474624) | 8.93 | 0.52 (0.229~0.718) | 70 | EASY_ACCESS, PHOTO |
| 116 | 광주 남한산성 서문 전망대 | 짧게 걷는 곳 | OpenStreetMap의 성문(way 872191500) | 공원 24시간. 주차장에서 걸어서 30~40분 | [밤에 걷는 남한산성 성곽길, 북문 지나 서문 전망대 야경](https://blog.naver.com/seonglyni/224478750820), [남한산성 서문 전망대 일몰과 야경](https://blog.naver.com/gaja_mj/224491536724) | 43.67 | 125.47 (20.012~137.418) | 45 | NIGHT_VIEW, PHOTO |
| 117 | 양평 두물머리 | 분위기 | OpenStreetMap의 두물머리 지점(node 6099352262) | 24시간, 무료 | [양평 두물머리 야경 밤 산책 후기와 주차장, 화장실 정보](https://blog.naver.com/bboyomii_/224469493603) | 22.01 | 13.62 (9.537~21.239) | 44 | DATE, EASY_ACCESS, PHOTO |
| 118 | 안산 탄도항 | 분위기 | OpenStreetMap의 제1주차장(way 469673764) | 상시, 무료. 밤에는 갯벌 출입 금지 | [첫 별 사진, 대부도 탄도](https://blog.naver.com/pgi512/222894729990), [안산 탄도항 누에섬 일몰 후기와 주차 팁](https://blog.naver.com/haruunni_/224404290501) | 17.72 | 7.42 (6.557~10.257) | 65 | EASY_ACCESS, PHOTO, SEA |
| 119 | 서울 낙산공원 | 분위기 | OpenStreetMap의 전망 지점(node 6493872585) | 24시간, 무료 | [새벽 낙산공원에서 본 별](https://blog.naver.com/ljmleo2/224431584444), [낙산공원 주차장 요금과 가는 법](https://blog.naver.com/cobyworld/224452867249) | 65.93 | 187.98 (38.552~360.571) | 8 | EASY_ACCESS, NIGHT_VIEW |
| 120 | 영동 도마령 전망대 | 어두운 곳 | OpenStreetMap의 주차장. 한국관광공사 자료와 같은 자리 | 24시간, 무료. 화장실 있음 | [영동 민주지산 도마령 전망대 야경](https://blog.naver.com/onroadzone/224414969965), [도마령에서 찍은 은하수](https://gall.dcinside.com/mgallery/board/view/?id=digitalpicture&no=1981121) | 3.55 | 0.31 (0.201~0.398) | 192 |  |
| 121 | 제천 옥순대교 | 어두운 곳 | OpenStreetMap의 주차장(way 1084230816) | 상시, 무료. 다리 조명 22시 40분쯤 소등 | [2026년 3월 은하수, 제천 옥순대교](https://blog.naver.com/ehg2652/224233657814), [제천 옥순대교에 흐르던 은하수](https://blog.naver.com/pure10524u/224009950784) | 3.59 | 0.21 (0.124~0.298) | 146 | NIGHT_VIEW, PHOTO |
| 122 | 괴산 연하협구름다리 | 어두운 곳 | OpenStreetMap의 주차장(way 1089966171) | 주차장은 상시. 다리는 낮에만 | [괴산 연하협구름다리](https://blog.naver.com/yoon_loveshot/224377149734), [충북 괴산 은하수, 연하협구름다리](https://blog.naver.com/nam_pic/223861046268) | 5.35 | 0.06 (0.044~0.093) | 132 | PHOTO |
| 123 | 옥천 상춘정 | 어두운 곳 | 한국관광공사의 정자 좌표 (대략) | 상시. 주차장과 화장실 없음 | [영하 19도를 견뎌라, 추위 절정일 때만 볼 수 있는 비경](https://www.ohmynews.com/NWS_Web/View/at_pg.aspx?CNTN_CD=A0002897440), [페르세우스 유성우 보러 옥천 상춘정과 궁촌재 전망대](https://blog.naver.com/silver-g3/223545739848), [가을 끝에서 만난 옥천, 궁촌재와 상춘정](https://blog.naver.com/cbkb21/224083118087) | 5.07 | 2.54 (2.269~2.764) | 144 | PHOTO |
| 124 | 서산 보원사지 | 가기 쉬운 곳 | 국가유산청의 오층석탑 좌표 (대략) | 상시, 무료 | [푸른 하늘 은하수 하얀 쪽배에](https://www.vdcm.co.kr/news/articleView.html?idxno=8897), [보원사지 은하수](https://blog.naver.com/dongjjw/223953904015) | 7.85 | 0.11 (0.069~0.19) | 99 | EASY_ACCESS, PHOTO |
| 125 | 보령 성주사지 | 분위기 | 국가유산청의 사적 좌표 (대략) | 상시, 무료 | [보령 성주사지 은하수](https://blog.naver.com/hong0691/224290573970), [천년 역사 속으로 떠나는 시간 여행, 보령 성주사지](https://blog.naver.com/boryeongsi/224056206326) | 5.44 | 1.55 (1.459~1.602) | 135 | PHOTO |
| 126 | 금산 용강서원 | 어두운 곳 | 국가유산청의 서원 좌표 (대략) | 확인 못 함 | [금산 용강서원 은하수와 타임랩스](https://blog.naver.com/hong0691/223886973271), [금산 용강서원 마달피 반딧불이](https://blog.naver.com/lum55/223114323820) | 4.99 | 0.65 (0.176~0.862) | 156 | PHOTO |
| 127 | 보령 옥마산 활공장 | 어두운 곳 | OpenStreetMap의 옥마산 정상. 활공장은 바로 옆 (대략) | 밤 통제 여부 확인 못 함 | [옥마산 패러글라이딩 활공장의 밤하늘](https://blog.naver.com/boryeongsi/222388402694), [4월부터 7월까지 은하수 출사지 보령 옥마산 활공장](https://blog.naver.com/nerv1818/223226932854), [보령 옥마산 패러글라이딩장에서 별구경하기](https://blog.naver.com/ninicoco_/223470003587) | 5.51 | 11.43 (1.854~15.689) | 153 | NIGHT_VIEW |
| 128 | 보은 독수리봉 전망대 | 짧게 걷는 곳 | OpenStreetMap의 전망대(node 10878494069) | 상시, 무료. 걸어서 7~15분, 불빛 없음 | [별빛이 흐르는 대청호, 악어섬 위로 펼쳐진 은하수](https://blog.naver.com/nerv1818/224291882064), [충북 보은 독수리봉 은하수](https://blog.naver.com/snaps_russell/223442122470), [2026년 5월 보은 독수리봉 전망대 은하수](https://blog.naver.com/workingfreeman/224296597270) | 8.55 | 0.24 (0.0~0.354) | 132 | PHOTO |
| 129 | 대전 식장산 해돋이전망대 | 분위기 | OpenStreetMap의 주차장(way 1208746032) | 상시. 주차장에서 걸어서 6~15분 | [대전 야경 드라이브, 식장산 식장루와 헬기장](https://blog.naver.com/janggaoptical/224405130590), [대전 야경 명소 식장산전망대 주차장 차량 통제 정보](https://blog.naver.com/dahyeon00/224317701756), [대전 근교 별 보기 좋은 명소 추천](https://blog.naver.com/hanbat_national_univ/224358812711) | 15.22 | 1.33 (0.702~3.106) | 140 | DATE, NIGHT_VIEW |
| 130 | 청주 정북동토성 | 분위기 | OpenStreetMap의 주차장(way 777485702) | 밤 출입을 막는 안내는 못 찾음 | [청주에서도 별 사진을 찍을 수 있을까, 정북동토성](https://blog.naver.com/cjcms25/224374638201), [청주 정북동토성 유성우 관측 명소](https://blog.naver.com/llpure_skyll/224376849129) | 20.15 | 45.04 (39.47~48.773) | 107 | DATE, EASY_ACCESS, PHOTO |
| 131 | 태안 이종일 선생 생가지 | 어두운 곳 | 국가유산청의 생가지 좌표 (대략) | 밤에 다녀온 글 여럿. 공식 안내는 못 찾음 | [이종일 생가 9월 은하수](https://blog.naver.com/yksgom/223612581306), [태안 은하수 별사진, 이종일 선생 생가지](https://blog.naver.com/yestrip7/223120007277), [2026년 4월 태안 이종일 생가지](https://blog.naver.com/workingfreeman/224270746807) | 4.76 | 0.35 (0.334~0.638) | 130 | PHOTO |
| 132 | 단양 도담삼봉 | 분위기 | OpenStreetMap의 주차장(way 1137780442) | 상시. 조명 소등 시각 확인 못 함 | [도담삼봉의 은하수](https://blog.naver.com/dltkdrhs1209/221552187283), [단양 도담삼봉 은하수](https://blog.naver.com/yoon_loveshot/224261838552) | 4.16 | 1.75 (1.214~2.029) | 139 | PHOTO |
| 133 | 서천 월하성 어촌체험마을 | 어두운 곳 | 한국관광공사의 마을 좌표(contentId 128136) (대략) | 상시. 화장실 밤 개방 확인 못 함 | [서천 은하수와 야광충](https://blog.naver.com/hong0691/224287491485), [서천 앞바다의 5월 은하수와 야광충](https://blog.naver.com/yksgom/223446297957) | 4.6 | 4.19 (2.365~5.057) | 147 | SEA |
| 134 | 당진 신리성지 | 가기 쉬운 곳 | OpenStreetMap의 성지(node 3324072695) (대략) | 밤에 닫는다는 안내는 못 찾음 | [충남 당진 별구경 명소 신리성지](https://blog.naver.com/gunbro_/224016518304), [당진 신리성지에서 페르세우스 유성우 보기](https://blog.naver.com/ldy2225/223183797335) | 9.86 | 8.96 (7.808~10.77) | 95 | EASY_ACCESS, PHOTO |
| 135 | 충주 수주팔봉 | 분위기 | OpenStreetMap의 야영지(node 5929623255) | 상시. 하루 차량 120대 제한 | [풍경이 있는 최고의 차박지](https://blog.naver.com/rokf5482/224228253574), [충주 수주팔봉 은하수 파노라마](https://blog.naver.com/hong0691/223137536504), [농사 지으려 바위 깼더니 무료 명소, 하루 120대만 받는다는 그 계곡](https://news-wa.com/article/travel/tour-korea/2026/08/09/20260809500014) | 6.74 | 0.46 (0.374~0.611) | 117 | CAMPING, EASY_ACCESS, PHOTO |
| 136 | 진안 정천면 망향의광장 | 어두운 곳 | OpenStreetMap의 진입로 끝 지점(way 114058807). 주차장 입구 | 상시, 무료라는 글. 진안군 공식 안내는 못 찾음 | [2월 끝, 진안 은하수 관측](https://blog.naver.com/snaps_russell/223031523597), [진안 용담호 망향의 동산 네 곳](https://blog.naver.com/tanda2728/222413445618), [전주 근교 드라이브 코스 용담호 정천 망향의동산](https://blog.naver.com/2k_life/223561212539) | 3.66 | 0.06 (0.024~0.417) | 179 | PHOTO |
| 137 | 임실 국사봉 전망대 | 짧게 걷는 곳 | OpenStreetMap의 주차장(way 1103401224) | 상시, 무료. 화장실 있음 | [5월, 전북 임실 국사봉 은하수](https://blog.naver.com/snaps_russell/222722876736), [임실 국사봉 전망대, 옥정호 은하수 별사진](https://blog.naver.com/ljsoon36/223393082211) | 4.72 | 0.27 (0.042~0.677) | 186 |  |
| 138 | 진안 구봉산 연화제 | 어두운 곳 | OpenStreetMap의 저수지 북쪽 끝(way 1187969341) (대략) | 확인 못 함 | [진안 연화제 은하수 촬영 후기](https://blog.naver.com/rentalchon/223947720195), [진안 구봉산 연화저수지 은하수 반영 사진](https://blog.naver.com/ljsoon36/223465603057) | 4.05 | 0.07 (0.009~0.083) | 182 |  |
| 139 | 완주 위봉산성 | 분위기 | OpenStreetMap의 성문(node 4076872137) | 상시. 주차장 없음 | [완주 위봉산성, 전주 턱밑의 별 볼 일 있는 여행지](https://blog.naver.com/bakilhong66/223216380428), [전주 근교에서 별보기](https://blog.naver.com/silver99831/223544016499) | 7.24 | 0.36 (0.159~0.537) | 168 | PHOTO |
| 140 | 익산 미륵사지 | 분위기 | OpenStreetMap의 주차장(way 915341953) | 절터는 밤에도 출입 가능. 무료 | [익산 미륵사지 석탑과 페르세우스 유성우](https://blog.naver.com/zoahakdlf81/223555396374), [전북 익산, 미륵사지와 별을 보다](https://blog.naver.com/snaps_russell/222098295967) | 9.82 | 1.57 (0.438~7.115) | 147 | PHOTO |
| 141 | 군산 새만금 돌고래쉼터 | 어두운 곳 | OpenStreetMap의 쉼터 정류장 (대략) | 24시간. 야영과 취사 금지 | [2026년 1월 두 번째 은하수, 전북 군산](https://blog.naver.com/snaps_russell/224162747400), [새만금 돌고래쉼터](https://blog.naver.com/off_daily/224441066950) | 4.25 | 3.17 (0.852~5.313) | 178 | SEA |
| 142 | 군산 대장봉 | 짧게 걷는 곳 | OpenStreetMap의 주차장(way 1049978855) | 상시, 무료. 걸어서 20~30분 | [대장도 대장봉에서 야경과 별사진 찍어보기](https://blog.naver.com/ljsoon36/223357344768) | 2.47 | 1.92 (0.793~3.0) | 192 | NIGHT_VIEW, SEA |
| 143 | 화순 세량지 | 분위기 | OpenStreetMap의 전망 지점(node 5549889334) | 상시, 무료. 화장실 있음 | [봄을 찾아서, 화순 세량지 은하수](https://blog.naver.com/bancoco/221926028689), [화순 세량제 은하수](https://blog.naver.com/oreumkim/221929455906) | 13.32 | 0.25 (0.138~0.385) | 235 | DATE, PHOTO |
| 144 | 신안 증도 해저유물발굴기념관 | 어두운 곳 | OpenStreetMap의 기념관 건물(way 1353035772) (대략) | 확인 못 함 | [신안 해저유물발굴기념관 은하수 촬영하기](https://blog.naver.com/iloveyou915/224448263457), [신안 증도 보물섬 은하수](https://blog.naver.com/hong0691/224449366757) | 1.45 | 0.32 (0.034~0.459) | 281 | SEA |
| 145 | 보성 주월산 활공장 | 어두운 곳 | OpenStreetMap의 주차장(way 1360077943) | 24시간, 무료 | [은하수 사진 찍기 좋은 보성 주월산 활공장](https://blog.naver.com/gkscksehd481/224438520651), [보성 주월산 활공장 밤부터 아침까지](https://blog.naver.com/jayjini8013/223609437814) | 3.49 | 0.83 (0.317~4.147) | 297 |  |
| 146 | 고흥 우주발사전망대 | 어두운 곳 | OpenStreetMap의 주차장(way 1260576413) | 주차장은 상시. 건물은 낮에만 | [고흥 우주발사전망대](https://blog.naver.com/97hw/223224084261), [고흥 우주발사전망대 은하수](https://blog.naver.com/starryphoto/222333606683) | 2.9 | 0.80 (0.254~1.094) | 304 | SEA |
| 147 | 구례 성삼재 | 어두운 곳 | OpenStreetMap의 주차장(way 99977138) | 주차장은 상시(유료). 겨울 도로 통제 잦음 | [은하수를 볼 수 있는 곳, 성삼재 휴게소](https://blog.naver.com/dbehdgh12345/223987686404), [지리산 노고단 당일치기 후기](https://gall.dcinside.com/board/view/?id=hit&no=17781) | 3.43 | 0.89 (0.04~1.214) | 231 |  |
| 148 | 순천 와온해변 | 분위기 | OpenStreetMap의 주차장(way 1558605803) | 상시 | [와온해변의 여름밤과 은하수](https://blog.naver.com/zoahakdlf81/224360649036), [순천만 와온해변의 은하수](https://blog.naver.com/miraclett/221341138291) | 9.15 | 2.41 (1.875~2.796) | 256 | PHOTO, SEA |
| 149 | 신안 임자도 대광해변 | 어두운 곳 | OpenStreetMap의 주차장(way 1049967108) | 상시 | [임자도 대광해수욕장](https://blog.naver.com/frsusia/222320757679) | 1.3 | 0.68 (0.406~1.422) | 319 | SEA |
| 150 | 청송 백석탄 | 어두운 곳 | 한국관광공사의 계곡 좌표. 주차장은 지도에 없음 | 상시, 무료 | [유네스코 지질공원 청송 백석탄 별과 은하수](https://blog.naver.com/opeth_choi/222945195254), [별빛 가득한 청송 지질공원의 밤](https://blog.naver.com/csgeopark/222483160324) | 2.92 | 0.12 (0.083~0.154) | 224 | PHOTO |
| 151 | 문경 고모산성 | 짧게 걷는 곳 | OpenStreetMap의 휴게소(way 993264367) | 상시. 성곽 조명 22시쯤 소등 | [문경 고모산성 은하수](https://blog.naver.com/hong0691/224346168686), [은하수 촬영 포인트 고모산성](https://blog.naver.com/shodang73/222754097269) | 4.71 | 0.64 (0.396~1.062) | 133 | PHOTO |
| 152 | 상주 장각폭포 | 어두운 곳 | 한국관광공사의 폭포 좌표(contentId 126051) (대략) | 상시, 무료 | [상주 장각폭포 은하수](https://blog.naver.com/hong0691/224420536286) | 4.1 | 0.42 (0.346~0.461) | 156 | PHOTO |
| 153 | 대구 최정산 | 가기 쉬운 곳 | OpenStreetMap의 정상부 주차장(way 1468118760) | 상시, 무료 | [대구 근교 별 스팟 최정산 야경 드라이브 코스](https://blog.naver.com/tkdwn0307/224205726012), [대구 야경과 별 구경, 가창 최정산](https://blog.naver.com/ye9795/223479937344), [가창 최정산 꼭대기는 온통 별천지였다](https://blog.naver.com/qognlwls/222998541947) | 15.55 | 0.81 (0.407~1.034) | 244 | NIGHT_VIEW |
| 154 | 군위 팔공산 하늘정원 | 가기 쉬운 곳 | OpenStreetMap의 주차장(way 1255493545) | 무료. 겨울 눈과 결빙 때 차량 통제 | [팔공산 하늘정원 별사진과 은하수](https://loving-you.tistory.com/m/46), [차로 가는 팔공산 하늘정원 주차장 안내](https://blog.naver.com/p1000w/224373732286) | 9.64 | 0.26 (0.187~0.782) | 230 |  |
| 155 | 의성 조문국사적지 | 분위기 | OpenStreetMap의 주차장(way 1206757004) | 상시 | [의성 조문국사적지 은하수](https://blog.naver.com/hong0691/222769000307), [경상도 은하수 포인트 정리](https://blog.naver.com/void900/223323509009) | 4.59 | 2.23 (1.312~4.909) | 199 | PHOTO |
| 156 | 경주 감은사지 | 분위기 | OpenStreetMap의 주차장(way 1509828610) | 상시 | [경주 감은사지 삼층석탑 은하수](https://blog.naver.com/chakanwolf7/221030556221), [경주 감은사지 은하수](https://blog.naver.com/dejavu2017/222859226434) | 7.65 | 2.30 (1.804~2.638) | 276 | PHOTO |
| 157 | 영주 무섬마을 외나무다리 | 분위기 | 국가유산청의 마을 좌표 (대략) | 상시, 무료 | [모래 위에 누워 은하수를 보다, 무섬마을 여름 이야기](https://blog.naver.com/yeongju_city/224020220562), [무섬마을 외나무다리](https://blog.naver.com/lgg2000/223471751113) | 4.07 | 1.38 (0.132~1.977) | 176 | PHOTO |
| 158 | 봉화 범바위전망대 | 어두운 곳 | 한국관광공사 자료를 옮겨 실은 페이지의 좌표. 국도 35호선 위에 놓임 (대략) | 상시, 무료 | [별과 절경이 모두 있는 봉화와 안동 여행 코스](https://blog.naver.com/opeth_choi/222929634496), [봉화 범바위전망대](https://blog.naver.com/shutter_here/223361556318) | 2.54 | 2.16 (1.126~2.601) | 199 |  |
| 159 | 산청 둔철생태체험숲 | 어두운 곳 | OpenStreetMap의 주차장(way 1315596100) | 상시, 무료 | [관측지 답사기: 산청군 둔철생태체험숲](https://blog.naver.com/info_byulgil/224022942986), [별자리 이야기: 빛과 은하수](https://blog.naver.com/semofarm/224271994864) | 3.73 | 0.17 (0.097~0.548) | 238 |  |
| 160 | 산청 밤머리재 | 어두운 곳 | OpenStreetMap의 주차장(way 1204818937) | 상시 | [산청군 밤머리재 별 출사](https://blog.naver.com/lchulhee/221215014368) | 3.45 | 0.59 (0.514~0.853) | 226 |  |
| 161 | 함양 지안재 | 분위기 | OpenStreetMap의 고갯마루(saddle) (대략) | 상시 | [함양 지안재 차량 궤적과 별궤적 촬영 정보](https://blog.naver.com/haesungcomputer/223029438890), [함양 지안재 전망대](https://blog.naver.com/go_travelogue/224107367012) | 3.12 | 0.77 (0.574~1.993) | 221 | PHOTO |
| 162 | 하동 평사리 부부송 | 분위기 | OpenStreetMap의 나무(node 13260790254) | 상시 | [별 쏟아지는 평사리의 밤, 부부송과 은하수](https://blog.naver.com/nerv1818/224217590921), [하동 평사리 부부송 은하수](https://blog.naver.com/chakanwolf7/221975959377) | 4.63 | 4.81 (4.436~4.93) | 245 | PHOTO |
| 163 | 하동 금오산 정상 | 어두운 곳 | OpenStreetMap의 전망대(node 568346871) | 밤 임도 통제 여부 확인 못 함 | [차로 갈 수 있는 산 정상, 하동 금오산](https://blog.naver.com/teddyjun/224433701676), [하동 금오산의 별 일주 타임랩스](https://blog.naver.com/in5out/220310532424) | 7.9 | 3.30 (0.881~7.339) | 287 | SEA |
| 164 | 하동 형제봉 활공장 | 어두운 곳 | OpenStreetMap의 활공장(node 1003292905) | 임도 수시 통제 | [형제봉 활공장 은하수](https://blog.naver.com/hwagaem/221941543303), [하동 형제봉 활공장에서 내려다보는 평사리 들판과 섬진강](https://blog.naver.com/lapause250525/224423143052), [별도 좋고 일출도 좋았던 하동 형제봉 활공장](https://blog.naver.com/apsja80/222301846891) | 3.72 | 0.34 (0.041~0.373) | 269 |  |
| 165 | 거제 여차홍포전망대 | 어두운 곳 | 한국관광공사 자료를 옮겨 실은 페이지의 좌표 (대략) | 상시, 무료. 국립공원이라 야영과 취사 금지 | [은하수 1번지, 병대도전망대와 홍포](https://blog.naver.com/geojecity/223145913582), [한려해상국립공원 은하수 1번가 여차홍포전망대](https://blog.naver.com/iloveknp/222729511999), [거제도 은하수 명소 홍포전망대 위치](https://blog.naver.com/chakanwolf7/222273397421) | 3.81 | 0.52 (0.137~0.721) | 338 | PHOTO, SEA |
| 166 | 창녕 우포늪 | 분위기 | OpenStreetMap의 주차장(way 1216363083) | 주차장은 상시. 밤 탐방로 출입 확인 못 함 | [창녕 우포늪 은하수와 일출](https://blog.naver.com/hong0691/222335642332), [창녕 우포늪 은하수 촬영](https://blog.naver.com/superlims5/221014336750) | 6.62 | 0.05 (0.006~0.232) | 240 | PHOTO |
| 167 | 울주 배내고개 | 가기 쉬운 곳 | OpenStreetMap의 주차장(way 1167643367) | 상시, 무료 | [관측지 답사기: 양산 배내고개](https://blog.naver.com/info_byulgil/223981794311) | 9.3 | 0.89 (0.343~1.642) | 275 |  |
| 168 | 기장 오랑대 | 분위기 | OpenStreetMap의 주차장(way 461590900) (대략) | 상시 | [부산 기장 오랑대공원 은하수](https://blog.naver.com/myframe14/223401306330), [부산 기장 오랑대 3월 은하수 찾기](https://blog.naver.com/chuliet/222667779355) | 19.63 | 8.99 (3.107~11.396) | 305 | PHOTO, SEA |
| 169 | 제주 성이시돌목장 테쉬폰 | 분위기 | OpenStreetMap의 옆 카페(node 5873545185) (대략) | 상시, 무료 | [제주 밤에 가볼 만한 곳, 은하수 명소](https://blog.naver.com/jejudabom/223112316353), [제주 성이시돌목장 테쉬폰 은하수](https://blog.naver.com/hong0691/222026324289) | 5.75 | 0.68 (0.159~1.589) | - | DATE, PHOTO |
| 170 | 제주 아부오름 | 짧게 걷는 곳 | OpenStreetMap의 주차장(way 1075451805) | 상시 | [제주 동부 야간 별 투어, 아부오름](https://blog.naver.com/rkgml1984/223180934517), [제주 밤에 가볼 만한 곳, 은하수 명소](https://blog.naver.com/jejudabom/223112316353) | 4.7 | 0.66 (0.271~0.924) | - |  |
| 171 | 서귀포 섭지코지 | 가기 쉬운 곳 | OpenStreetMap의 주차장(way 242707882) | 밤 9시와 새벽에 다녀온 글 있음 | [별이 쏟아지는 제주도 섭지코지](https://blog.naver.com/hayong-song/223246258941), [제주 섭지코지 은하수](https://blog.naver.com/ophilien/223901907058) | 4.06 | 4.26 (3.771~5.13) | - | SEA |
| 172 | 서귀포 광치기해변 | 분위기 | OpenStreetMap의 주차장(way 351143436) | 상시 | [제주 은하수 여행, 성산일출봉과 광치기해변](https://blog.naver.com/chakanwolf7/221894808492), [제주 출사: 광치기해변 은하수](https://blog.naver.com/wragil1248/223397090121) | 4.94 | 27.94 (7.629~31.166) | - | PHOTO, SEA |
| 173 | 서귀포 사계해안 | 분위기 | OpenStreetMap의 주차장(way 374062165) | 상시 | [3월 제주 사계해변 형제해안로의 은하수](https://blog.naver.com/nylon77/223378645710), [형제해안로와 사계해안도로](https://blog.naver.com/nylon77/223457635666) | 4.74 | 8.02 (7.209~8.993) | - | PHOTO, SEA |

### 보는 자리를 더한 기존 명소

새 명소와 함께 기존 명소 열 곳에 보는 자리(`observation_spot_point`)를 더했다. 평창 육백마지기(2), 정선 타임캡슐공원(5),
연천 당포성(12), 합천 황매산(19, 별빛언덕 등), 영천 보현산(20, 시루봉 정상), 제주 용눈이오름(64), 남원 정령치휴게소(68),
고성 상족암군립공원(87), 남해 가천 다랭이마을(88), 함양 오도재 지리산조망공원(89)이다. 새 명소 가운데 자리가 여럿인 곳은
같은 방식으로 자리를 적었다.

## 태그의 근거

태그는 데이트, 사진, 야경, 캠핑장, 바다, 수도권 가까움 여섯이다. 수도권 가까움은 아래 주행 시간으로 정했고 나머지는
출처를 달았다. 출처가 비어 있는 행은 지도에서 바로 보이는 사실(바닷가, 해안도로)이다. 번호 1에서 89 사이는 기존 명소다.

| 번호 | 태그 | 근거 | 출처 |
|---|---|---|---|
| 2 | DATE | 연인과 가는 여름 데이트 장소로 소개한 기사 | https://www.insight.co.kr/news/234298 |
| 3 | DATE | 별과 야경을 보는 데이트 코스로 소개한 기사 | https://www.marieclairekorea.com/culture/lifestyle/2026/03/yeongwol/ |
| 3 | NIGHT_VIEW | 발아래 영월 읍내 야경이 보인다는 같은 기사 | https://www.marieclairekorea.com/culture/lifestyle/2026/03/yeongwol/ |
| 4 | DATE | 연인과 별밤 데이트 명소 다섯 곳에 든 기사 | https://www.insight.co.kr/news/455264 |
| 5 | DATE | 별빛 드라이브 아홉 곳에 든 기사 | https://www.wikitree.co.kr/articles/1094078 |
| 5 | PHOTO | 영화에 나온 소나무와 은하수를 찍는 곳 | https://www.kwnews.co.kr/article/20261020500607 |
| 7 | CAMPING | 양구군이 운영하는 천문대 야영장(51면, 4~11월) | http://www.cfnews.kr/news/view.php?no=106705 |
| 8 | PHOTO | 울산바위 위로 서는 은하수 사진 | https://korean.visitkorea.or.kr/detail/ms_detail.do?cotid=eee5ecee-a493-4dc0-b82f-fe8f6c08dbd7 |
| 10 | DATE | 별이 뜬 터널을 배경으로 커플 사진을 남기기 좋다는 기사 | https://www.esquirekorea.co.kr/article/1892639 |
| 10 | PHOTO | 터널 안에서 반원으로 보이는 밤하늘 사진 | https://www.esquirekorea.co.kr/article/1892639 |
| 12 | DATE | 연인의 심야 데이트 장소로 유명하다는 기사 | https://www.kyeonggi.com/article/20251001580525 |
| 12 | PHOTO | 언덕 위 나무 한 그루와 별 사진 | https://www.kyeonggi.com/article/20251001580525 |
| 13 | PHOTO | 성문 위로 뜨는 은하수 사진 | https://gall.dcinside.com/board/view/?id=dcbest&no=6620 |
| 14 | PHOTO | 물에 비친 솔섬과 별 사진 | https://m.cafe.daum.net/truepicture/Qt7/1305170 |
| 14 | SEA | 안면도 서쪽 해변 |  |
| 15 | DATE | 부여의 인기 데이트 코스로 소개한 기사 | https://n.news.naver.com/mnews/article/023/0003602846 |
| 15 | PHOTO | 사랑나무와 별 사진 | https://thetravelnews.co.kr/2026/08/buyeo-seongheungsan-love-tree-garimseong-sunset-guide/ |
| 16 | DATE | 데이트 코스로 소개한 기사 | http://www.travie.com/news/articleView.html?idxno=20556 |
| 18 | CAMPING | 영양군 생태공원사업소가 같은 단지에서 운영하는 캠핑장 | https://www.yyg.go.kr/np |
| 19 | CAMPING | 합천군이 정상 주차장 바로 아래에서 운영하는 별쿵캠핑장 | http://www.gndomin.com/news/articleView.html?idxno=401851 |
| 23 | DATE | 야간 데이트 명소로 소개한 같은 기사 | https://www.yna.co.kr/view/AKR20240208100500052 |
| 23 | NIGHT_VIEW | 김해 시내 야경을 한눈에 본다는 기사 | https://www.yna.co.kr/view/AKR20240208100500052 |
| 29 | NIGHT_VIEW | 주차장 위에서 제주 시내 야경이 보인다는 방문 글 | https://blog.naver.com/awesome035/223228885716 |
| 36 | DATE | 포천 주말 데이트 드라이브 코스로 소개한 기사 | https://www.esquirekorea.co.kr/article/1887877 |
| 53 | NIGHT_VIEW | 밤에는 은하수와 거창 읍내 야경이 함께 보인다는 기사 | https://www.kyeongin.com/article/1768395 |
| 71 | NIGHT_VIEW | 서귀포 시내 야경을 한눈에 보는 곳이라는 제주 관광 포털 | https://www.visitjeju.net/kr/detail/view?contentsid=CNTS_200000000013886 |
| 72 | PHOTO | 건물 뒤로 뜨는 별과 은하수 사진 | https://korean.visitkorea.or.kr/detail/rem_detail.do?cotid=2cc91cab-abc0-4b40-a55b-553f44dc5499 |
| 73 | PHOTO | 고인돌과 은하수 사진 | http://www.soonmo.com/index.php?mid=board_uZCu39&document_srl=16852 |
| 75 | PHOTO | 풍차전망대와 은하수 사진 | https://www.imaeil.com/page/view/2025122401384118235 |
| 76 | DATE | 의성군이 데이트 코스로 소개 | https://blog.naver.com/uiseong-good/223426929730 |
| 79 | PHOTO | 섬과 은하수 사진 | https://brunch.co.kr/@6a51c9907a4f468/100 |
| 79 | SEA | 변산 해변 |  |
| 80 | PHOTO | 백마상과 은하수 사진 | https://www.harpersbazaar.co.kr/article/49710 |
| 84 | SEA | 남포마을 앞바다 |  |
| 86 | PHOTO | 삼층석탑과 은하수 사진 | http://www.soonmo.com/index.php?mid=board_uZCu39&document_srl=19387 |
| 87 | CAMPING | 고성군이 군립공원 안에서 운영하는 상족암 오토캠핑장 | http://www.idomin.com/news/articleView.html?idxno=807605 |
| 87 | DATE | 연인들에게 사랑받는 곳이라는 같은 기사 | https://www.insight.co.kr/news/228271 |
| 87 | PHOTO | 해식 동굴과 은하수 사진 | https://www.insight.co.kr/news/228271 |
| 87 | SEA | 바닷가 공원 |  |
| 88 | PHOTO | 다랑이논 유채꽃과 은하수 사진 | http://v.daum.net/v/20220406105420539 |
| 88 | SEA | 바다로 내려가는 계단식 논 마을 |  |
| 91 | PHOTO | 소나무 위로 뜨는 별 사진 | https://blog.naver.com/ox3_3xo/222753955447 |
| 94 | PHOTO | 성당 종탑 위로 뜨는 별 사진 | https://blog.naver.com/dlwm08/223437487639 |
| 98 | PHOTO | 섶다리 위로 뜨는 별 사진 | https://blog.naver.com/t507808/221534618690 |
| 99 | PHOTO | 돌개구멍 위로 뜨는 별 사진 | https://blog.naver.com/deguiver/222093854235 |
| 100 | PHOTO | 계곡과 정자 위로 뜨는 별 사진 | https://blog.naver.com/bukchonjinsa/224255491836 |
| 103 | PHOTO | 풍력발전기 위로 뜨는 별 사진 | https://blog.naver.com/mt_hikingkorea/223979981316 |
| 106 | DATE | 밤 드라이브 겸 데이트하러 간다는 춘천 사람의 글 | https://blog.naver.com/leesje41/223235755531 |
| 108 | PHOTO | 성벽 위로 뜨는 별 사진 | https://blog.naver.com/moondiary_/224467203841 |
| 109 | DATE | 역사 포토존이 연인들의 데이트 코스라는 기사 | http://news.heraldcorp.com/view.php?ud=20220324000112 |
| 109 | PHOTO | 역사와 철길 위로 뜨는 별 사진 | https://blog.naver.com/ggujibbong/224411460287 |
| 110 | PHOTO | 돈대 석벽 위로 뜨는 별 사진 | https://blog.naver.com/gunbro_/223770970655 |
| 110 | SEA | 바닷가 제방의 돈대 |  |
| 111 | PHOTO | 돈대와 나무 위로 뜨는 별 사진 | https://blog.naver.com/gunbro_/223256976335 |
| 111 | SEA | 바닷가 돈대 |  |
| 113 | PHOTO | 바위와 강 위로 뜨는 별 사진 | https://blog.naver.com/gunbro_/224142525345 |
| 114 | PHOTO | 삘기 들판 위로 뜨는 별 사진 | https://blog.naver.com/starandtour/223679323270 |
| 115 | PHOTO | 절터 석물 위로 뜨는 별 사진 | https://blog.naver.com/photojun/221280474624 |
| 116 | NIGHT_VIEW | 서문에서 보는 서울 야경이 명소라는 방문 글 | https://blog.naver.com/gaja_mj/224491536724 |
| 116 | PHOTO | 성곽과 서울 야경 위로 뜨는 별 사진 | https://blog.naver.com/seonglyni/224478750820 |
| 117 | DATE | 밤 드라이브와 산책 코스로 쓴 방문 글 | https://blog.naver.com/bboyomii_/224469493603 |
| 117 | PHOTO | 느티나무와 돛배 위로 뜨는 별 사진 | https://blog.naver.com/bboyomii_/224469493603 |
| 118 | PHOTO | 누에섬 풍력발전기 위로 뜨는 별 사진 | https://blog.naver.com/pgi512/222894729990 |
| 118 | SEA | 항구와 누에섬 바닷길 |  |
| 119 | NIGHT_VIEW | 성곽길에서 서울 야경이 내려다보임 | https://blog.naver.com/cobyworld/224452867249 |
| 121 | NIGHT_VIEW | 다리 경관 조명이 밤 10시 40분쯤까지 켜짐 | https://blog.naver.com/pure10524u/224009950784 |
| 121 | PHOTO | 다리 위로 뜨는 별 사진 | https://blog.naver.com/ehg2652/224233657814 |
| 122 | PHOTO | 출렁다리 위로 뜨는 별 사진 | https://blog.naver.com/yoon_loveshot/224377149734 |
| 123 | PHOTO | 물에 비친 정자 위로 뜨는 별 사진 | https://www.ohmynews.com/NWS_Web/View/at_pg.aspx?CNTN_CD=A0002897440 |
| 124 | PHOTO | 오층석탑 위로 뜨는 별 사진 | https://www.vdcm.co.kr/news/articleView.html?idxno=8897 |
| 125 | PHOTO | 석탑 위로 뜨는 별 사진 | https://blog.naver.com/hong0691/224290573970 |
| 126 | PHOTO | 서원 위로 뜨는 별 사진 | https://blog.naver.com/hong0691/223886973271 |
| 127 | NIGHT_VIEW | 북서쪽으로 보령 시가지 야경이 보인다는 보령시 블로그 | https://blog.naver.com/boryeongsi/222388402694 |
| 128 | PHOTO | 대청호 물굽이 위로 뜨는 별 사진 | https://blog.naver.com/nerv1818/224291882064 |
| 129 | DATE | 대전 야경 데이트 명소로 소개한 글 | https://blog.naver.com/dnrzm/224455520641 |
| 129 | NIGHT_VIEW | 대전 시내 야경 명소 | https://blog.naver.com/dahyeon00/224317701756 |
| 130 | DATE | 유성우를 보는 데이트 코스로 소개한 글 | https://blog.naver.com/llpure_skyll/224376849129 |
| 130 | PHOTO | 토성 위 소나무 위로 뜨는 별 사진 | https://blog.naver.com/cjcms25/224374638201 |
| 131 | PHOTO | 초가와 연못 정자 위로 뜨는 별 사진 | https://blog.naver.com/yksgom/223612581306 |
| 132 | PHOTO | 강 가운데 세 봉우리 위로 뜨는 별 사진 | https://blog.naver.com/dltkdrhs1209/221552187283 |
| 133 | SEA | 갯벌 해변 |  |
| 134 | PHOTO | 성지 조형물과 건물 위로 뜨는 별 사진 | https://blog.naver.com/gunbro_/224016518304 |
| 135 | CAMPING | 충주시가 하루 차량 수를 정해 관리하는 달천 야영 구역 | https://www.koreatimes.co.kr/southkorea/society/20211020/local-campsites-struggling-with-trash-noise-from-campers |
| 135 | PHOTO | 칼바위 절벽과 출렁다리 위로 뜨는 별 사진 | https://blog.naver.com/rokf5482/224228253574 |
| 136 | PHOTO | 팔각 전망대와 망향탑 위로 뜨는 별 사진 | https://blog.naver.com/snaps_russell/223031523597 |
| 139 | PHOTO | 아치만 남은 성문 위로 뜨는 별 사진 | https://blog.naver.com/bakilhong66/223216380428 |
| 140 | PHOTO | 석탑 위로 뜨는 별 사진 | https://blog.naver.com/zoahakdlf81/223555396374 |
| 141 | SEA | 방조제 위 |  |
| 142 | NIGHT_VIEW | 선유도와 장자도의 밤 불빛이 내려다보임 | https://blog.naver.com/ljsoon36/223357344768 |
| 142 | SEA | 고군산군도의 섬 |  |
| 143 | DATE | 연인들의 데이트 명소로 소개한 기사 | https://www.newscj.com/news/articleView.html?idxno=3152181 |
| 143 | PHOTO | 저수지에 비친 풍경 위로 뜨는 별 사진 | https://blog.naver.com/bancoco/221926028689 |
| 144 | SEA | 증도 서쪽 바닷가 |  |
| 146 | SEA | 바다를 보는 해안 전망대 |  |
| 148 | PHOTO | 갯벌 해변 위로 뜨는 별 사진 | https://blog.naver.com/zoahakdlf81/224360649036 |
| 148 | SEA | 순천만 해변 |  |
| 149 | SEA | 임자도 해변 |  |
| 150 | PHOTO | 흰 바위 위로 뜨는 별 사진 | https://blog.naver.com/opeth_choi/222945195254 |
| 151 | PHOTO | 성문과 성곽 위로 뜨는 별 사진 | https://blog.naver.com/hong0691/224346168686 |
| 152 | PHOTO | 폭포와 칠층석탑 위로 뜨는 별 사진 | https://blog.naver.com/hong0691/224420536286 |
| 153 | NIGHT_VIEW | 대구 야경과 별을 함께 본다는 방문 글 | https://blog.naver.com/ye9795/223479937344 |
| 155 | PHOTO | 고분과 팔각정 위로 뜨는 별 사진 | https://blog.naver.com/hong0691/222769000307 |
| 156 | PHOTO | 삼층석탑 위로 뜨는 별 사진 | https://blog.naver.com/chakanwolf7/221030556221 |
| 157 | PHOTO | 외나무다리 위로 뜨는 별 사진 | https://blog.naver.com/yeongju_city/224020220562 |
| 161 | PHOTO | 굽은 고갯길의 차량 궤적 위로 뜨는 별 사진 | https://blog.naver.com/haesungcomputer/223029438890 |
| 162 | PHOTO | 소나무 두 그루 위로 뜨는 별 사진 | https://blog.naver.com/nerv1818/224217590921 |
| 163 | SEA | 남해 바다가 내려다보임 |  |
| 165 | PHOTO | 대병대도 위로 뜨는 별 사진 | https://blog.naver.com/geojecity/223145913582 |
| 165 | SEA | 해안도로 전망대 |  |
| 166 | PHOTO | 늪 위로 뜨는 별 사진 | https://blog.naver.com/hong0691/222335642332 |
| 168 | PHOTO | 용왕단과 갯바위 위로 뜨는 별 사진 | https://blog.naver.com/myframe14/223401306330 |
| 168 | SEA | 갯바위 해안 |  |
| 169 | DATE | 커플 데이트 코스로 소개한 글 | https://blog.naver.com/dnrzm/224443570746 |
| 169 | PHOTO | 테쉬폰 위로 뜨는 별 사진 | https://blog.naver.com/jejudabom/223112316353 |
| 171 | SEA | 바다로 뻗은 곶 |  |
| 172 | PHOTO | 성산일출봉 위로 뜨는 별 사진 | https://blog.naver.com/chakanwolf7/221894808492 |
| 172 | SEA | 해변 |  |
| 173 | PHOTO | 형제섬과 산방산 위로 뜨는 별 사진 | https://blog.naver.com/nylon77/223378645710 |
| 173 | SEA | 해안도로 |  |

## 수도권 가까움의 주행 시간

OSRM으로 서울시청에서 잰 승용차 주행 시간이다(2026-12-01, 교통 상황 없음). 기준은 120분 이하이고, 주차한 뒤 걷는 길이
15분 안쪽이어야 한다. 주행 시간이 기준 안이어도 걷는 길이 긴 곳은 붙이지 않았다(남한산성 서문 전망대 116은 45분 거리다).

- 4 화천 조경철천문대: 93분, 도로 88km
- 9 가평 화악터널 쌈지공원: 94분, 도로 94km
- 10 양평 벗고개: 82분, 도로 81km
- 11 양평 중미산천문대: 60분, 도로 59km
- 12 연천 당포성: 73분, 도로 68km
- 33 송암스페이스센터: 34분, 도로 25km
- 34 국립과천과학관 천문대: 21분, 도로 19km
- 36 포천 아트밸리 천문과학관: 55분, 도로 56km
- 47 증평 좌구산천문대: 118분, 도로 139km
- 72 철원 노동당사: 91분, 도로 96km
- 73 강화 고인돌공원: 58분, 도로 62km
- 80 철원 백마고지 전적지: 92분, 도로 94km
- 86 원주 거돈사지: 97분, 도로 109km
- 94 원주 용소막성당: 106분, 도로 128km
- 97 춘천 소양강댐: 99분, 도로 109km
- 100 화천 화음동정사지: 101분, 도로 101km
- 101 화천 수피령: 105분, 도로 112km
- 106 춘천 배후령: 105분, 도로 117km
- 107 횡성 횡성호수길 망향의동산: 111분, 도로 127km
- 108 연천 호로고루: 70분, 도로 72km
- 109 양평 구둔역: 75분, 도로 84km
- 110 강화 망월돈대: 75분, 도로 71km
- 111 강화 계룡돈대: 73분, 도로 72km
- 112 강화 석모도 전득이고개: 80분, 도로 76km
- 113 포천 화적연: 79분, 도로 78km
- 114 화성 우음도: 67분, 도로 54km
- 115 여주 고달사지: 70분, 도로 80km
- 117 양평 두물머리: 44분, 도로 38km
- 118 안산 탄도항: 65분, 도로 65km
- 119 서울 낙산공원: 8분, 도로 5km
- 124 서산 보원사지: 99분, 도로 118km
- 130 청주 정북동토성: 107분, 도로 134km
- 134 당진 신리성지: 95분, 도로 114km
- 135 충주 수주팔봉: 117분, 도로 138km

## 보류한 곳

후보로 열어 보았으나 넣지 않은 곳이다. 이유는 한 줄로 적었다.

- 강원: 삼척 부남해변(근거가 가장 강하나 군사보호지역이고 일몰 뒤 철문을 닫는다), 정선 미륵고개(군 은하수 촬영대회 지정 장소이나 후기와 주차 정보가 없다, 다음 후보), 백복령과 건의령(근거 하나), 횡성 병지방(야영장), 흥원창(거돈사지와 겹침), 함백산소공원(만항재와 겹침), 선자령(걸음 한 시간 넘음), 민둥산과 가리왕산, 화절령, 모운동, 한계령과 진부령과 조침령(별 근거 없음), 평화의댐(별자리 관측 사업 협약만 있음), 양구 을지전망대와 두타연(군 시설, 낮에만), 인제 한석산(단체 프로그램), 고성 화진포(목록 글 하나), 철원 학저수지와 소이산과 사요리.
- 경기·충청: 단양 양방산(근거 하나, 색 조명), 보발재, 두산 활공장, 말티재(운영 시간과 조명), 월류봉(조명), 용암사(걸음 30분, 별 근거 없음), 태안 샛별해수욕장(운여해변과 가깝고 차박은 유료), 바람아래(20시부터 8시까지 통제), 서산 폐비행장(사설, 출입 불명), 간월암, 칠갑산, 광덕고개(근거가 조경철천문대 이야기), 가평 유명산과 칼봉산과 호명호수, 연천 재인폭포.
- 전라: 고창 학원농장(사설, 밤 출입 불명), 강진 주작산(위험한 산행), 완주 화암사와 백아산과 천마봉과 마이산 봉우리(산행), 무령고개(근거 없음), 옥정호 작약밭, 보성 녹차밭. (임자도와 성삼재는 앞선 조사에서 근거가 없어 뺐다가 이번에 새 글을 찾아 넣었다).
- 경북·제주: 문경 단산(근거는 좋으나 활공장길 차단기), 봉화 범바위전망대(2026년 11월 재개장, 다음 시즌에 확인), 따라비오름(가시리와 2km 겹침), 군산오름(별 근거 약함), 송악산과 둔지오름과 수월봉, 이화령과 하늘재와 죽령(근거 없음), 만휴정(외나무다리), 청송 월외와 주산지, 일월산(방송 시설, 영상 제목뿐), 수하계곡(반딧불이공원과 3km 겹침).

## 아직 확실하지 않은 것

- 좌표가 약한 곳. 거제 여차홍포전망대(165)와 봉화 범바위전망대(158)는 한국관광공사 자료를 옮겨 실은 페이지의 좌표라 대략의
  위치이고, 춘천 소양강댐 정상(97)은 OpenStreetMap의 주차장이 후기의 주차장과 같은지 확인하지 못했다. 태백 매봉산 바람의
  언덕(103)은 정상석의 좌표다. 길찾기가 몇십 m에서 수백 m 빗나갈 수 있고, `guide`에 대략의 위치라고 적었다.
- 태백 매봉산 바람의 언덕(103)의 밤 출입. 앞선 조사에서 보류한 이유가 밤에 차로 올라갈 수 있는지가 태백시 공지(농번기 야간
  통행 금지)와 기사에서 엇갈린 것이었고, 이번에도 이 점은 풀리지 않았다. 여름 성수기에는 셔틀버스만 다니는 날이 있다는
  점과 가기 전에 태백시 안내를 확인하라는 말을 `caution`에 적고 넣었다. 계절마다 통행을 다시 확인한다.
- 하동 형제봉 활공장(164). 임도가 10km쯤이고 좁아 마주 오는 차를 비키기 어렵다. 산불 조심 기간과 겨울, 큰비 때 임도를 막을
  수 있다는 점은 후기와 안내에서 읽었을 뿐 통제 날짜는 확인하지 못했다. `caution`에 하동군 산림과에 먼저 확인하라고 적었다.
- 강화 망월돈대(110)와 계룡돈대(111). 제방이 군 경계 구역과 맞닿아 있다. 돈대 주변을 벗어나지 말라고 `caution`에 적었지만,
  밤에 이 둘레에서 머무는 것이 어디까지 허용되는지는 확인하지 못했다.
- 근거가 글 하나인 곳. 삼척 댓재(105), 횡성 횡성호수길 망향의동산(107), 강화 석모도 전득이고개(112), 포천 화적연(113),
  여주 고달사지(115), 양평 두물머리(117), 군산 대장봉(142), 신안 임자도 대광해변(149), 상주 장각폭포(152),
  산청 밤머리재(160), 울주 배내고개(167)다. 별이 보인다는 말보다 갈 만한 곳이라는 말에 기댄 곳이 있다.
- 하늘이 밝은 곳. 화성 우음도(114), 광주 남한산성 서문 전망대(116), 서울 낙산공원(119), 서귀포 광치기해변(172)처럼
  직접 보이는 불빛이 큰 곳은 별 보기보다 야경과 사진으로 넣었다. 밤 추천은 이런 곳을 도시 불빛 때문에 `MAYBE`까지만 올린다.
- 밤 출입을 확인하지 못한 곳. 태백 귀네미마을(93)은 통제 여부, 원주 용소막성당(94)은 주차와 화장실을 확인하지 못했다.
- 겨울 통제. 새 명소에는 `closed_from`과 `closed_until`을 하나도 적지 않았다. 확인하지 못한 곳이 겨울에 막혀 있을 수 있다.
  고갯마루와 산 위 명소(운두령 92, 구룡령 96, 진고개 102, 댓재 105, 배후령 106 등)는 올겨울 통제를 확인한 뒤 적는다.
- 기존 명소에 고칠 점은 이번에 손대지 않았다. 새 명소를 조사하면서 기존 명소의 소개나 통제 정보와 다른 글을 본 경우가
  있어도 반영하지 않았다.
