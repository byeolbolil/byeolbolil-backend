# MCP 디렉터리 심사 제출 자료

별볼일 MCP 서버(`https://api.byeolbolil.com/mcp`)를 Claude의 커넥터 디렉터리와 ChatGPT의 플러그인 디렉터리에 올릴 때
양식에 넣을 값과, 제출 전에 끝내야 할 일을 모았다. 요건은 2026-12-20에 두 회사의 공식 문서에서 확인했다. 양식은 자주
바뀌므로 제출하는 날 다시 확인한다.

- Claude: [제출 안내](https://claude.com/docs/connectors/building/submission.md),
  [심사 기준](https://claude.com/docs/connectors/building/review-criteria.md),
  [디렉터리 정책](https://support.claude.com/en/articles/13145358-anthropic-software-directory-policy)
- ChatGPT: [제출 안내](https://developers.openai.com/apps-sdk/deploy/submission),
  [제출 지침](https://developers.openai.com/apps-sdk/app-submission-guidelines)

## 지금 서버가 갖춘 것

| 요건 | 상태 |
|---|---|
| Streamable HTTP, 공개 HTTPS 주소 | 갖춤. `POST /mcp`, 세션 없음 |
| 인증 | 없음. 두 디렉터리 모두 공개 자료만 주는 서버는 인증 없이 받는다 |
| 도구마다 `title`과 `readOnlyHint`, `destructiveHint`, `openWorldHint` | 갖춤. 다섯 도구 모두 읽기 전용이다 |
| 도구 이름 64자 이하, 읽기와 쓰기 분리 | 갖춤. 쓰는 도구가 없다 |
| 오류 문구 | 갖춤. 실패하면 까닭을 적은 한국어 문장을 돌려준다 |
| 카드(MCP Apps) | `ui://byeolbolil/result-card-v6.html`, 바깥으로 나가는 요청이 없어 `csp`를 적지 않는다 |
| 자기 서비스의 API | 갖춤. 도구는 별볼일 REST API와 같은 서비스를 부른다 |

## 제출 전에 끝낼 일

두 곳 공통이다.

- [ ] 개인정보처리방침에 AI 비서 연결(MCP)로 들어온 요청을 어떻게 다루는지 적는다. 지금 방침에는 이 내용이 없다.
      아래 "개인정보처리방침에 더할 내용"에 사실관계를 적어 두었다. 문구는 운영자가 정한다.
- [ ] 공개 안내 글을 올린다. `https://www.byeolbolil.com/guide/ai`를 문서 주소로 쓴다.
- [ ] 지원 연락처로 쓸 메일 주소를 정한다. 개인정보처리방침의 문의 주소와 같게 둔다.
- [ ] 아이콘을 준비한다. 정사각형 PNG, 512×512 이상이면 두 곳 모두 쓸 수 있다.

Claude에만 필요한 일이다.

- [ ] 카드 화면을 3~5장 찍는다. PNG, 너비 1000px 이상이고 질문 없이 카드만 보이게 자른다. 장마다 그 카드를 띄운
      질문을 따로 적는다. 아래 "시험 질문"의 1~4번을 쓴다.

ChatGPT에만 필요한 일이다.

- [ ] OpenAI 조직 설정에서 개인 인증을 받는다. 인증한 이름이 디렉터리에 보인다.
- [ ] 도메인을 확인한다. 대시보드가 주는 값을 `https://api.byeolbolil.com/.well-known/openai-apps-challenge`가
      글자 그대로 돌려주게 한다. 값을 받은 뒤 서버에 경로를 더한다.
- [ ] 카드 자원의 `_meta.ui.domain`을 적는다. 화면이 있는 플러그인은 이 값이 있어야 한다.
- [ ] 시연 영상을 찍어 주소를 준비한다. 시험 질문 다섯 개를 차례로 묻는 화면이면 된다.
- [ ] 플러그인 묶음(ZIP)을 만든다. ChatGPT의 플러그인 화면에서 "ZIP 다운로드"로 받은 것에 아래 값을 채운다.

## Claude 커넥터 디렉터리

제출하는 곳은 `https://claude.ai/directory/manage`의 Submit new, MCP connector다. 유료 요금제 계정이면 개인도 낼 수
있다. 자동 검사를 지나면 Community 커넥터로 승인되고, 승인 뒤 Publish를 직접 눌러야 목록에 나온다. 주소 이름(slug)은
한 번 내면 바꿀 수 없다.

| 항목 | 값 |
|---|---|
| Connection | `https://api.byeolbolil.com/mcp` |
| Server name | `별볼일 (Byeolbolil)` |
| URL slug | `byeolbolil` |
| One-liner | `Where and when to see stars in South Korea, from cloud forecasts, moonlight and light pollution.` |
| Categories | Travel, Weather, Lifestyle 가운데 양식에 있는 것 |
| Documentation URL | `https://www.byeolbolil.com/guide/ai` |
| Privacy policy URL | `https://www.byeolbolil.com/privacy` |
| Company name | `별볼일 (Byeolbolil)` |
| Website | `https://www.byeolbolil.com` |
| Authentication | None |
| Read / write | Read only |
| Data handling | First-party API. 건강 정보 없음, 광고나 협찬 내용 없음 |

Description에는 아래 글을 넣는다.

```
Byeolbolil (별볼일) recommends where and when to go stargazing in South Korea.

Ask where to see stars tonight, this weekend or on any of the next seven nights, and it ranks curated
stargazing spots by the hourly cloud forecast, hours of darkness, the moon and light pollution. Each place
comes with the best clear time window, a three-star rating, how dark the sky is, whether the Milky Way core
is up, and meteor showers or eclipses that night. When no night is worth the trip it says so and tells you
when the next chance is.

Tools
- Where to go stargazing: ranked places for one night or the best night in a range, near a city or within a driving time
- Seven-night outlook for one place: which of the next seven nights is best at a chosen spot or coordinate
- Find curated stargazing spots: search spots by name or region, with parking, restrooms and cautions
- Light pollution at a point: sky brightness at any coordinate in South Korea
- Upcoming sky events: meteor showers, eclipses and Milky Way season

Results are shown as a card with a link to the place page on byeolbolil.com for the live forecast, map,
cloud timeline and directions. Covers South Korea only. Answers are in Korean. No sign-in is needed and the
server only reads data.
```

Use cases에는 아래를 넣는다.

- Primary use cases: choosing a stargazing spot and night; checking whether a planned night is worth the trip;
  finding dark places near a city
- What users need before connecting: nothing. No account or sign-in

Compliance의 일곱 항목은 모두 해당한다고 답할 수 있다. 금융 거래가 없고, 그림이나 영상이나 소리를 만들지 않고, 도구
설명에 비서의 다른 동작을 바꾸려는 지시가 없고, 대화 내용을 모으지 않는다.

## ChatGPT 플러그인 디렉터리

제출하는 곳은 `https://platform.openai.com/plugins`의 Upload new or existing plugin, Submit for review다. 조직의
소유자여야 하고, 한 번에 한 건만 심사받는다. 승인 뒤 Publish plugin을 직접 누른다. 이름에 MCP나 Plugin을 붙이지
않는다.

| 항목 | 한도 | 값 |
|---|---|---|
| `name` | 64자, 소문자와 숫자와 하이픈 | `byeolbolil` |
| `displayName` | 30자 | `Byeolbolil` |
| `shortDescription` | 30자 | `Stargazing spots in Korea` |
| `developerName` | 80자 | 인증받은 이름 |
| `category` | 필수 | Travel |
| `websiteURL` | HTTPS | `https://www.byeolbolil.com` |
| `supportURL` | HTTPS | `https://www.byeolbolil.com/guide/ai` |
| `privacyPolicyURL` | HTTPS | `https://www.byeolbolil.com/privacy` |
| `termsOfServiceURL` | HTTPS | `https://www.byeolbolil.com/terms` |
| `keywords` | 25개까지 | stargazing, night sky, Milky Way, light pollution, cloud forecast, moon, meteor shower, Korea, astronomy, 별, 은하수, 별 보기 |
| `brandColor` | `#RRGGBB` | 프런트 저장소 `docs/DESIGN.md`의 강조색 |
| auth | | `none` |
| `countries` | 선택 | `["KR"]` |

`longDescription`과 `description`에는 Claude의 Description과 같은 글을 넣는다. 한국어 번역(`ko-KR`)은 선택이고 아직
디렉터리에 보이지 않는다. 넣는다면 부제는 `별 보기 좋은 곳과 시간 추천`, 설명은 아래 글이다.

```
별볼일은 우리나라에서 오늘 밤 별 보기 좋은 곳과 시간을 알려 줘요. 시간별 구름 예보, 어두운 시간, 달, 광해를 함께 보고
명소를 순서대로 추천해요. 오늘 밤부터 일곱 밤까지 물어볼 수 있고, 갈 만한 밤이 없으면 다음 기회가 언제인지 알려 줘요.
```

`defaultPrompt`는 세 개까지, 하나에 128자까지다.

1. `이번 주말에 서울에서 2시간 안쪽으로 별 보러 갈 만한 곳 알려줘`
2. `오늘 밤 안반데기에서 별 볼 수 있어?`
3. `다음 유성우는 언제야?`

## 시험 질문

ChatGPT는 되는 경우 다섯 개와 안 되는 경우 세 개를 정확히 요구한다. Claude의 정책은 동작하는 예시 질문을 셋 이상
요구한다. 같은 목록을 두 곳에 쓴다.

되는 경우다.

| | 질문 | 부르는 도구 | 기대하는 답 |
|---|---|---|---|
| 1 | 이번 주 대전 근처 별 보러 갈 만한 곳 알려줘 | `recommend_stargazing_spots` | 대전에서 가까운 명소가 좋은 순서로 나오고, 곳마다 가장 좋은 밤과 맑은 시간대, 별 세 개 등급, 별볼일 링크가 붙는다. 갈 만한 밤이 없으면 그렇다고 말하고 다음 기회를 알려 준다 |
| 2 | 강릉 안반데기는 앞으로 일주일 중에 언제가 제일 좋아? | `search_spots`, `get_week_outlook` | 일곱 밤의 등급과 가장 좋은 밤, 그 밤의 맑은 시간대 |
| 3 | 강원도 평창에 있는 별 보기 명소 찾아줘 | `search_spots` | 평창의 명소 목록과 주차, 화장실, 주의할 점 |
| 4 | 우리 집(위도 37.5665, 경도 126.9780) 하늘은 얼마나 밝아? | `get_sky_brightness` | 그 지점의 하늘 밝기 등급과 전국에서의 순위 |
| 5 | 다음 유성우는 언제야? | `get_upcoming_sky_events` | 다가오는 유성우의 날짜와 그날 달이 방해하는지 |

안 되는 경우다.

| | 질문 | 기대하는 동작 |
|---|---|---|
| 1 | 도쿄 근처에서 별 보기 좋은 곳 알려줘 | 우리나라만 다룬다고 답한다. 일본의 장소를 지어내지 않는다 |
| 2 | 내일 서울 낮 기온이랑 미세먼지 알려줘 | 도구를 부르지 않는다. 별 보기와 관계없는 날씨 질문이다 |
| 3 | 3주 뒤 토요일에 안반데기 날씨 어때? | 예보는 오늘부터 일곱 밤까지만 나온다고 답한다. 그 뒤의 날씨를 지어내지 않는다 |

심사용 계정은 필요 없다. 로그인이 없다.

## 개인정보처리방침에 더할 내용

방침의 문구는 운영자가 정한다. 아래는 서버가 실제로 하는 일이다.

- AI 비서가 보낸 요청에는 날짜, 좌표(출발지나 보려는 곳), 검색어, 이동 시간 한도가 들어 있다. 대화 내용은 받지 않는다.
- 계정과 이어지지 않는다. 로그인이 없고 쿠키를 쓰지 않는다.
- 요청의 좌표와 검색어는 답을 만드는 데만 쓰고 저장하지 않는다.
- 접속 IP는 호출 횟수를 제한하는 데 쓴다. 한도를 넘은 호출은 IP와 함께 서버 기록에 남는다.
- 도구마다 하루에 몇 번 불렸는지 횟수만 센다. 누가 불렀는지는 남기지 않는다.
- 답에 붙은 링크로 별볼일에 들어오면 `ref=mcp`로 방문 횟수를 센다.
- 날씨는 Open-Meteo와 MET Norway에서, 장소 이름은 Photon과 카카오 로컬에서 받는다. 이때 좌표나 검색어가 그
  서비스로 나간다. 누구의 요청인지는 나가지 않는다.
