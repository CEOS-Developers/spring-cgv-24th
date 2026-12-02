# CGV 서비스 데이터 모델링

## 1. 서비스 개요

CGV 클론 코딩 서비스는 사용자가 영화관과 영화를 조회하고, 관심 있는 영화관과 영화를 찜하며, 상영 회차의 좌석을 예매하거나 예매를 취소할 수 있는 서비스다. 영화관별 매점에서 상품을 구매하는 기능도 제공한다.

| 기능 | 관련 모델 |
| --- | --- |
| 영화관 조회 | cinema, auditorium, auditorium_type |
| 영화관 찜 | user, cinema_favorite, cinema |
| 영화 조회 | movie, screening |
| 영화 예매·취소 | user, screening, reservation, reservation_seat, seat |
| 영화 찜 | user, movie_favorite, movie |
| 매점 구매 | user, cinema, product, cinema_stock, purchase, purchase_item |

## 2. 요구사항과 설계 가정

### 미션 요구사항

- 모든 영화관에는 일반관과 특별관이 존재한다.
- 상영관 종류가 같으면 좌석 구성도 동일하다.
- 좌석은 통로나 중간 공백이 없는 직사각형 형태다.
- 모든 영화관의 매점 메뉴는 같으며, 재고는 영화관별로 관리한다.
- 재고는 항상 1 이상이다.
- 예매 취소를 제공하고 매점 구매 환불은 제공하지 않는다.

### 현재 모델을 설명하기 위한 가정

- 한 예매는 한 상영 회차에 대한 것이며 여러 좌석을 포함할 수 있다.
- 취소는 예매 전체에 적용하고, 예매 기록은 삭제하지 않고 상태를 변경한다.
- 상품 구매는 한 영화관에서 이루어지며 여러 상품을 포함할 수 있다.
- 상품 가격은 모든 영화관이 공통이고, 상영 회차 안에서는 좌석당 가격이 동일하다.
- 찜 해제는 해당 찜 기록을 삭제하는 방식으로 시작한다.
- 현재 ERD는 재고 수량을 1 이상으로 표시한다.
    - 판매 후 수량이 0이 되는 경우 생각해봐야함

## 3. 설계 및 모델링 과정

### 3.1. 사용자 행동에서 필요한 대상을 도출

먼저 기능을 구체적인 상황으로 풀어 필요한 정보를 찾았다. 예를 들어 “사용자가 특정 영화관의 상영관에서 특정 시간에 상영하는 영화의 좌석을 예매한다”는 행동에는 사용자, 영화관, 상영관, 영화, 상영 일정, 좌석, 예매가 필요하다.

대상 자체의 정보와 행동으로 발생하는 기록을 구분했다. 영화 이름은 영화의 속성이지만, 누가 어떤 회차를 예매했는지는 별도의 예매 기록이다. 찜과 구매도 각각 기록을 관리할 수 있도록 엔티티로 분리했다.

### 3.2. 양쪽의 개수를 확인해 관계 결정

영화관 하나는 여러 상영관을 가지지만 실제 상영관 하나는 한 영화관에 속하므로 1:N 관계로 설계했다. 영화 하나는 여러 회차에 상영되지만 회차 하나는 한 영화를 상영하므로 영화와 상영 일정도 1:N 관계다.

사용자는 여러 영화를 찜할 수 있고 영화도 여러 사용자에게 찜될 수 있다. 이러한 N:M 관계는 movie_favorite와 같은 중간 엔티티를 사용해 두 개의 1:N 관계로 표현했다.

### 3.3. 공통 정보와 개별 정보를 분리

- 영화 자체의 정보와 특정 시간·장소의 상영 정보를 movie와 screening으로 분리했다.
- 상영관 종류의 공통 좌석 규격과 실제 지점의 상영관을 auditorium_type과 auditorium으로 분리했다.
- 모든 영화관이 공유하는 상품 정보와 지점별 재고를 product와 cinema_stock으로 분리했다.
- 예매와 구매는 공통 정보를 가진 상위 기록과 여러 항목을 가진 상세 기록으로 분리했다.

## 4. ERD

CGV ERD

![CGV ERD](/cgv-erd.png)

CGV ERD

## 5. 모델별 설명

| 모델 | 현재 ERD의 필드 | 역할과 설계 이유 |
| --- | --- | --- |
| user | id, name | 찜·예매·구매의 주체. 
이번 주에는 인증 정보를 제외한 최소 정보로 구성 |
| cinema | id, name, address, region | 영화관 지점의 정보를 관리
region은 지역별 조회에 사용 |
| auditorium_type | id, name, category, row_count, column_count | 일반관·특별관 종류와 공통 좌석 규격을 관리
category는 NORMAL 또는 SPECIAL을 나타냄 |
| auditorium | id, cinema_id, auditorium_type_id, name | 특정 지점의 실제 상영관 |
| seat | id, auditorium_id, row_number, column_number | 실제 상영관 안의 좌석 위치
예매 여부는 회차마다 다르므로 좌석 자체에 저장하지 않는다 |
| movie | id, name, release_date | 영화 이름과 개봉일을 관리
상영 장소와 시각은 screening에서 관리 |
| screening | id, auditorium_id, movie_id, starts_at, ends_at, price | 영화·상영관·시각을 결합한 상영 회차
price는 현재 해당 회차의 좌석당 가격 |
| cinema_favorite | id, cinema_id, user_id, created_at | 사용자와 영화관의 찜 관계 및 찜한 시각을 기록 |
| movie_favorite | id, user_id, movie_id, created_at | 사용자와 영화의 찜 관계 및 찜한 시각을 기록 |
| reservation | id, screening_id, user_id, status, reserved_at, cancelled_at | 사용자와 회차를 연결하는 예매 내역
CONFIRMED와 CANCELLED로 상태를 구분하며 취소 전 cancelled_at은 NULL |
| reservation_seat | id, seat_id, reservation_id | 한 예매에 포함된 좌석을 기록
여러 좌석을 예매하면 상세 행이 여러 개 생성 |
| product | id, name, price, description | 모든 영화관이 공유하는 메뉴
price는 현재 상품 단가이며 description은 선택 정보 |
| cinema_stock | id, cinema_id, product_id, quantity | 특정 영화관의 특정 상품 재고를 관리
동일 상품도 지점마다 다른 수량을 가짐 |
| purchase | id, user_id, cinema_id, purchased_at | 누가 어느 영화관에서 언제 구매했는지 기록
구매 지점은 재고 차감 대상을 결정 |
| purchase_item | id, product_id, purchase_id, quantity, unit_price | 구매 상품과 수량, 구매 당시 단가를 기록
현재 상품 가격이 바뀌어도 기존 구매 금액을 계산할 수 있다. |

## 6. 주요 관계

| 1쪽 모델 | N쪽 모델 | N쪽의 FK |
| --- | --- | --- |
| cinema | auditorium | cinema_id |
| auditorium_type | auditorium | auditorium_type_id |
| auditorium | seat | auditorium_id |
| auditorium | screening | auditorium_id |
| movie | screening | movie_id |
| user / cinema | cinema_favorite | user_id / cinema_id |
| user / movie | movie_favorite | user_id / movie_id |
| user / screening | reservation | user_id / screening_id |
| reservation / seat | reservation_seat | reservation_id / seat_id |
| cinema / product | cinema_stock | cinema_id / product_id |
| user / cinema | purchase | user_id / cinema_id |
| purchase / product | purchase_item | purchase_id / product_id |

## 7. 무결성 규칙과 구현 계획

### 7.1. 중복 방지 제약

| 테이블 | 적용할 UNIQUE | 목적 |
| --- | --- | --- |
| auditorium_type | (name) | 상영관 종류 이름 중복 방지 |
| auditorium | (cinema_id, name) | 같은 지점 안에서 상영관 이름 중복 방지 |
| seat | (auditorium_id, row_number, column_number) | 같은 상영관 안에서 좌석 위치 중복 방지 |
| cinema_stock | (cinema_id, product_id) | 지점·상품별 재고 기록을 하나로 유지 |
| cinema_favorite | (user_id, cinema_id) | 같은 영화관 중복 찜 방지 |
| movie_favorite | (user_id, movie_id) | 같은 영화 중복 찜 방지 |
| reservation_seat | (reservation_id, seat_id) | 한 예매 안에서 좌석 중복 방지 |
| purchase_item | (purchase_id, product_id) | 한 구매 안에서 동일 상품을 한 행으로 합치는 정책을 선택할 경우 적용 |

복합 UNIQUE는 각 컬럼에 따로 UNIQUE를 설정하는 것과 다르다. 예를 들어 auditorium.name만 UNIQUE이면 서로 다른 지점에서도 같은 “1관”이라는 이름을 사용할 수 없다.

### 7.2. 값과 상태 검증

- 좌석 규격과 좌석 행·열 번호는 양수다. 실제 좌석은 해당 종류의 규격 범위 안에 있어야 한다.
- 종류별 행 수 × 열 수만큼 모든 위치의 좌석이 있어야 한다.
- 상품 가격, 회차 가격, 구매 당시 단가는 0 이상이고 구매 수량은 1 이상이다.
- 상영 종료 시각은 시작 시각보다 뒤여야 한다.
- 같은 상영관의 상영 일정은 서로 겹치면 안 된다.


# CGV API 명세

## 접속 정보

- Base URL: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`

## 공통 성공 응답

모든 성공 응답은 다음 형식을 사용합니다.

```json
{
  "result": {},
  "resultCode": 200,
  "resultMsg": "SELECT SUCCESS"
}
```

| 작업 | HTTP 상태 | `resultMsg` |
| --- | --- | --- |
| 등록 | `201 Created` | `INSERT SUCCESS` |
| 조회 | `200 OK` | `SELECT SUCCESS` |
| 삭제·취소 | `200 OK` | `DELETE SUCCESS` |

등록 API의 `result`에는 생성된 데이터의 ID가 반환됩니다. 삭제 API의 `result`는 `null`입니다.

## 공통 오류 응답

```json
{
  "status": 404,
  "divisionCode": "M001",
  "resultMsg": "존재하지 않는 영화입니다.",
  "errors": [],
  "reason": null
}
```

DTO 검증에 실패하면 `errors`에 잘못된 필드 정보가 포함됩니다.

```json
{
  "status": 400,
  "divisionCode": "G011",
  "resultMsg": "요청 값이 유효하지 않습니다.",
  "errors": [
    {
      "field": "name",
      "value": "",
      "reason": "영화 이름은 필수입니다."
    }
  ],
  "reason": null
}
```

## 전체 API 목록

| 도메인 | Method | URL | 기능 |
| --- | --- | --- | --- |
| 영화 | `POST` | `/api/movies` | 영화 등록 |
| 영화 | `GET` | `/api/movies` | 영화 목록 조회 |
| 영화 | `GET` | `/api/movies/{movieId}` | 영화 상세 조회 |
| 영화 | `DELETE` | `/api/movies/{movieId}` | 영화 삭제 |
| 영화관 | `POST` | `/api/cinemas` | 영화관 등록 |
| 영화관 | `GET` | `/api/cinemas` | 영화관 목록 조회 |
| 영화관 | `GET` | `/api/cinemas/{cinemaId}` | 영화관 상세 조회 |
| 영화관 | `DELETE` | `/api/cinemas/{cinemaId}` | 영화관 삭제 |
| 상영관 | `POST` | `/api/cinemas/{cinemaId}/auditoriums` | 상영관과 좌석 등록 |
| 상영관 | `GET` | `/api/cinemas/{cinemaId}/auditoriums` | 영화관별 상영관 목록 조회 |
| 상영정보 | `POST` | `/api/screenings` | 상영 회차 등록 |
| 상영정보 | `GET` | `/api/cinemas/{cinemaId}/screenings` | 영화관별 상영정보 조회 |
| 좌석 | `GET` | `/api/screenings/{screeningId}/seats` | 상영 회차별 좌석 상태 조회 |
| 영화 찜 | `POST` | `/api/users/{userId}/favorite-movies/{movieId}` | 영화 찜 등록 |
| 영화 찜 | `GET` | `/api/users/{userId}/favorite-movies` | 영화 찜 목록 조회 |
| 영화 찜 | `DELETE` | `/api/users/{userId}/favorite-movies/{movieId}` | 영화 찜 삭제 |
| 영화관 찜 | `POST` | `/api/users/{userId}/favorite-cinemas/{cinemaId}` | 영화관 찜 등록 |
| 영화관 찜 | `GET` | `/api/users/{userId}/favorite-cinemas` | 영화관 찜 목록 조회 |
| 영화관 찜 | `DELETE` | `/api/users/{userId}/favorite-cinemas/{cinemaId}` | 영화관 찜 삭제 |
| 예매 | `POST` | `/api/users/{userId}/reservations` | 좌석 예매 |
| 예매 | `GET` | `/api/users/{userId}/reservations` | 사용자 예매 목록 조회 |
| 예매 | `GET` | `/api/users/{userId}/reservations/{reservationId}` | 예매 상세 조회 |
| 예매 | `DELETE` | `/api/users/{userId}/reservations/{reservationId}` | 예매 취소 |
| 매점 상품 | `GET` | `/api/cinemas/{cinemaId}/products` | 영화관별 상품·재고 조회 |
| 매점 구매 | `POST` | `/api/users/{userId}/purchases` | 매점 상품 구매 |
| 매점 구매 | `GET` | `/api/users/{userId}/purchases` | 사용자 구매 목록 조회 |
| 매점 구매 | `GET` | `/api/users/{userId}/purchases/{purchaseId}` | 구매 상세 조회 |


# 스터디 질문 답

## 1. 로딩 전략과 N+1 문제

### 1) `@JoinColumn`을 명시하지 않으면 어떻게 되는가?

`@ManyToOne`과 같은 연관관계에서 `@JoinColumn`을 생략하면 JPA가 기본 규칙에 따라 외래 키 컬럼명을 자동으로 생성한다.

기본 이름은 일반적으로 다음과 같다.

```
연관관계 필드명_참조하는 테이블의 PK 컬럼명
```

예를 들어 `Member`의 연관관계 필드가 `team`이고 `Team`의 PK 컬럼이 `id`라면 외래 키 컬럼명은 일반적으로 `team_id`가 된다.

```java
@ManyToOne
private Team team;
```

```
MEMBER.team_id → TEAM.id
```

다만 실제 컬럼명은 Hibernate나 Spring Boot의 네이밍 전략에 따라 달라질 수 있다. 따라서 DB 컬럼명을 명확하게 관리하려면 `@JoinColumn(name = "team_id")`처럼 직접 지정하는 것이 좋다.

---

### 2) 양방향 매핑이 항상 좋은가?

양방향 매핑이 항상 좋은 것은 아니다. 양쪽 엔티티에서 서로를 탐색해야 할 필요가 있을 때만 사용하는 것이 좋다.

양방향 매핑을 사용하면 `Member → Team`, `Team → Member`처럼 양쪽 방향으로 조회할 수 있다는 장점이 있다. 그러나 다음과 같은 단점도 발생한다.

- 연관관계의 주인과 비주인을 구분해야 한다.
- 양쪽 객체를 모두 동기화하지 않으면 객체 상태가 불일치할 수 있다.
- JSON 직렬화 시 순환 참조가 발생할 수 있다.
- 연관관계와 비즈니스 로직이 복잡해진다.
- 예상하지 못한 지연 로딩이나 N+1 문제가 발생할 수 있다.

따라서 기본적으로는 외래 키가 있는 쪽에서 단방향 `@ManyToOne`을 사용하고, 반대 방향 조회가 실제로 필요할 때만 `@OneToMany(mappedBy = "...")`를 추가하는 것이 좋다.

양방향 매핑을 사용한다면 다음과 같은 연관관계 편의 메서드로 양쪽 객체를 함께 변경해야 한다.

```java
public void changeTeam(Team team) {
    if (this.team != null) {
        this.team.getMembers().remove(this);
    }

    this.team = team;

    if (team != null) {
        team.getMembers().add(this);
    }
}
```

---

### 3) PK 참조와 UUID 참조 중 어떤 방식을 사용해야 하는가?

일반적으로 DB 내부에서는 `Long` 타입의 PK를 사용하고, 외부 API에는 별도의 UUID를 노출하는 방식을 많이 사용한다.

```java
@Entity
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id; // DB 내부 식별자

    @Column(nullable = false, unique = true, updatable = false)
    private UUID publicId; // 외부 노출용 식별자
}
```

각 방식의 특징:

| 구분 | Long PK | UUID |
| --- | --- | --- |
| 크기 | 작다 | 상대적으로 크다 |
| 인덱스 성능 | 좋다 | 상대적으로 불리할 수 있다 |
| 생성 방식 | DB에서 순차 생성한다 | 애플리케이션에서도 생성할 수 있다 |
| 값 추측 | 쉽다 | 어렵다 |
| 외부 노출 | 내부 데이터 규모가 드러날 수 있다 | 외부 노출에 적합하다 |

따라서 엔티티 간 외래 키 관계에는 내부용 `Long PK`를 사용하고, API 요청과 응답에는 `UUID publicId`를 사용하는 방식이 성능과 보안 측면에서 균형이 좋다.

---

### 4) `Team.members`만 수정하면 DB에 반영되는가?

DB에는 반영되지 않는다.

```java
@OneToMany(mappedBy = "team")
private List<Member> members;
```

`mappedBy`가 설정된 `Team.members`는 연관관계의 주인이 아닌 읽기 전용 방향이다. 실제 외래 키인 `team_id`는 `Member` 테이블에 있으므로, 연관관계의 주인인 `Member.team`을 수정해야 DB의 외래 키가 변경된다.

```java
team.getMembers().add(member); // 이것만으로는 DB의 team_id가 변경되지 않는다.
member.setTeam(team);          // 연관관계의 주인을 변경한다.
```

따라서 연관관계 편의 메서드를 통해 양쪽을 함께 수정하는 것이 안전하다.

---

### 5) `mappedBy` 없이 양쪽 모두에 `@JoinColumn`을 사용하면 어떻게 되는가?

JPA는 두 필드를 하나의 양방향 관계로 인식하지 않고, 각각 독립적으로 외래 키를 관리하는 관계로 인식할 수 있다.

```java
class Member {

    @ManyToOne
    @JoinColumn(name = "team_id")
    private Team team;
}

class Team {

    @OneToMany
    @JoinColumn(name = "team_id")
    private List<Member> members;
}
```

이 경우 양쪽 모두 동일한 `MEMBER.team_id`를 변경하려고 하므로 다음과 같은 문제가 발생할 수 있다.

- 불필요한 추가 `UPDATE` 쿼리가 실행될 수 있다.
- 두 객체의 값이 다르면 서로 다른 외래 키 값을 저장하려고 한다.
- 설정과 Hibernate 버전에 따라 컬럼 중복 매핑 오류가 발생할 수 있다.
- 어떤 객체의 상태를 기준으로 관계를 관리해야 하는지 불명확해진다.

따라서 외래 키가 있는 `Member.team`을 연관관계의 주인으로 설정하고, `Team.members`에는 다음과 같이 `mappedBy`를 지정해야 한다.

```java
@OneToMany(mappedBy = "team")
private List<Member> members;
```

---

### 6) Proxy란 무엇인가?

프록시는 실제 객체에 바로 접근하지 않고 그 객체를 대신해 자리를 차지하는 대리 객체이다.

JPA에서 지연 로딩을 사용하면 연관된 엔티티를 즉시 DB에서 조회하지 않고, 우선 해당 엔티티의 식별자를 가진 Hibernate 프록시 객체를 넣어둔다.

```java
Member member = em.find(Member.class, memberId);
Team team = member.getTeam(); // 아직 프록시일 수 있다.
team.getName();               // 실제 데이터가 필요해지는 시점에 SELECT가 실행된다.
```

프록시 객체는 실제 엔티티를 상속받아 만들어지며 식별자와 영속성 컨텍스트에 대한 정보를 가지고 있다. 실제 데이터에 접근하면 프록시가 초기화되면서 DB 조회가 발생한다.

프록시를 초기화할 때 영속성 컨텍스트가 이미 종료되었다면 `LazyInitializationException`이 발생할 수 있다.

---

### 7) Proxy와 N+1 문제는 어떤 관계인가?

지연 로딩에서는 연관된 엔티티를 프록시로 보관하고, 실제 데이터를 사용하는 순간마다 프록시를 초기화한다.

예를 들어 Member N명을 먼저 한 번의 쿼리로 조회한 다음 각 Member의 Team을 조회하면 다음과 같이 동작할 수 있다.

```
Member 목록 조회: 1번
각 Member의 Team 프록시 초기화: 최대 N번
전체 쿼리: 1 + N번
```

```java
List<Member> members = memberRepository.findAll();

for (Member member : members) {
    System.out.println(member.getTeam().getName());
}
```

따라서 프록시 자체가 N+1 문제의 원인은 아니지만, 반복문에서 여러 프록시를 하나씩 초기화하면 N+1 문제가 발생할 수 있다.

동일한 Team을 여러 Member가 참조하고 있고 해당 Team이 1차 캐시에 이미 존재한다면 실제 추가 쿼리 수는 줄어들 수 있다.

---

### 8) Hibernate Proxy와 Spring AOP Proxy의 차이는 무엇인가?

| 구분 | Hibernate Proxy | Spring AOP Proxy |
| --- | --- | --- |
| 목적 | JPA 지연 로딩 | 공통 부가 기능 적용 |
| 대상 | 엔티티 | Spring Bean |
| 대표 기능 | 연관 엔티티를 사용할 때 DB 조회 | 트랜잭션, 로깅, 보안 등 |
| 생성 방식 | 주로 엔티티의 하위 클래스 생성 | JDK 동적 프록시 또는 클래스 기반 프록시 |
| 동작 시점 | 연관된 실제 데이터에 접근할 때 | 프록시를 통해 메서드를 호출할 때 |

Hibernate Proxy는 실제 엔티티 조회를 미루기 위한 것이고, Spring AOP Proxy는 메서드 호출 앞뒤에 공통 로직을 적용하기 위한 것이다.

예를 들어 `@Transactional`은 Spring AOP Proxy를 통해 트랜잭션을 시작하고 종료한다.

---

### 9) 양방향 `@OneToOne`과 `nullable=true`에서 지연 로딩 프록시 문제가 발생하는 이유는 무엇인가?

`@OneToOne` 양방향 관계에서 외래 키가 없는 반대편 엔티티는 자신의 테이블만 조회해서는 연관된 객체가 존재하는지 알 수 없다.

특히 외래 키가 `nullable=true`이면 연관된 엔티티가 있을 수도 있고 없을 수도 있다. 그런데 프록시를 만들려면 최소한 대상 엔티티의 식별자를 알아야 한다.

따라서 Hibernate는 다음 두 가지를 판단하기 위해 추가 조회를 수행할 수 있다.

- 연관된 엔티티가 실제로 존재하는가?
- 존재한다면 해당 엔티티의 식별자는 무엇인가?

이 때문에 양방향 `@OneToOne`의 연관관계 주인이 아닌 방향에서는 `LAZY`를 설정해도 즉시 조회가 발생하거나 지연 로딩이 제대로 적용되지 않을 수 있다.

해결 방법으로는 다음을 고려할 수 있다.

- 불필요한 양방향 매핑을 제거한다.
- 외래 키를 실제 조회가 많이 일어나는 엔티티에 배치한다.
- `optional = false`처럼 연관관계가 반드시 존재하도록 설계한다.
- 공유 PK 구조라면 `@MapsId`를 사용한다.
- 조회 API에 맞춰 Fetch Join이나 DTO 조회를 사용한다.
- 필요한 경우 Hibernate bytecode enhancement를 검토한다.

---

### 10) 항상 지연 로딩이 좋은가?

지연 로딩에도 N+1 문제와 `LazyInitializationException` 같은 단점이 있으므로 항상 좋은 것은 아니다.

하지만 엔티티의 기본 FetchType은 가능한 한 `LAZY`로 설정하는 것이 권장된다. `EAGER`는 특정 조회에서 연관 데이터를 사용하지 않더라도 항상 조회하며, JPQL 목록 조회에서는 예상하지 못한 추가 쿼리와 N+1 문제를 발생시킬 수 있기 때문이다.

```java
@ManyToOne(fetch = FetchType.LAZY)
private Team team;
```

연관 데이터가 필요한 조회에서는 Fetch Join이나 `@EntityGraph`를 사용하여 해당 쿼리에서만 함께 가져오는 방식이 좋다.

즉, 엔티티의 기본 연관관계는 `LAZY`로 설정하고, 연관 데이터가 필요한 조회에서만 Fetch Join이나 EntityGraph로 명시적으로 함께 조회하는 것이 좋다.

---

### 11) Fetch Join과 페이징을 함께 사용하면 어떤 문제가 발생하는가?

`@ManyToOne`과 같은 To-One 관계의 Fetch Join은 행이 크게 증가하지 않으므로 일반적으로 페이징과 함께 사용할 수 있다.

문제는 `@OneToMany`와 같은 컬렉션 Fetch Join이다.

```java
select t
from Team t
join fetch t.members
```

Team 하나에 Member가 여러 명이면 SQL 결과에서는 Team 데이터가 Member 수만큼 중복된다. DB는 Team이 아니라 SQL 결과 행을 기준으로 페이징하기 때문에 다음 문제가 발생한다.

- 한 페이지의 Team 개수가 예상과 달라질 수 있다.
- 컬렉션 일부만 조회될 수 있다.
- Hibernate가 전체 결과를 메모리로 가져온 뒤 애플리케이션에서 페이징할 수 있다.
- 데이터가 많으면 메모리 사용량과 응답 시간이 크게 증가한다.

---

### 12) 싱글톤인 `SimpleJpaRepository`가 EntityManager를 주입받아도 안전한 이유는 무엇인가?

`SimpleJpaRepository`에 주입되는 객체는 일반적으로 실제 EntityManager 하나가 아니라 Spring이 만든 공유 EntityManager 프록시이다.

```
SimpleJpaRepository
        ↓
공유 EntityManager Proxy
        ↓
현재 트랜잭션에 연결된 실제 EntityManager
```

Repository는 싱글톤이지만 EntityManager 프록시는 메서드가 호출될 때 현재 스레드와 트랜잭션에 연결된 실제 EntityManager를 찾아 위임한다.

따라서 여러 요청이 같은 Repository 객체를 사용하더라도 실제로는 각 트랜잭션에 맞는 EntityManager가 사용된다. 스레드에 안전하지 않은 실제 EntityManager 하나를 모든 요청이 직접 공유하는 구조가 아니다.

---

### 13) Fetch Join에서 `distinct`를 사용하지 않으면 어떤 문제가 발생하는가?

일대다 컬렉션을 Fetch Join하면 SQL 결과에서 부모 엔티티가 자식 수만큼 중복된다.

예를 들어 Team 하나에 Member가 3명이면 SQL 결과에는 동일한 Team이 3개의 행으로 나타난다.

```java
select t
from Team t
join fetch t.members
```

---

## 2. ORM과 JPA

### 14) Dirty Checking이 모든 컬럼을 UPDATE하는 것은 개선해야 하는가?

Hibernate는 기본적으로 변경된 엔티티에 대해 변경되지 않은 컬럼까지 포함한 정적 UPDATE SQL을 생성할 수 있다.

```sql
UPDATE member
SET username = ?, email = ?, age = ?
WHERE id = ?
```

여기서 모든 엔티티를 무조건 UPDATE한다는 뜻은 아니다. Dirty Checking으로 변경이 감지된 엔티티의 모든 수정 가능 컬럼을 UPDATE한다는 의미이다.

모든 컬럼을 포함하면 SQL 형태가 일정하기 때문에 다음과 같은 장점도 있다.

- SQL 재사용과 실행 계획 캐싱에 유리하다.
- JDBC Batch 처리를 적용하기 쉽다.
- 매번 서로 다른 UPDATE SQL을 생성하지 않아도 된다.

따라서 컬럼 수가 적은 일반적인 엔티티라면 반드시 개선할 필요는 없다.

컬럼이 매우 많거나 일부 컬럼만 자주 변경된다면 Hibernate의 `@DynamicUpdate`를 사용할 수 있다.

```java
@Entity
@DynamicUpdate
public class Member {
}
```

`@DynamicUpdate`는 실제로 변경된 컬럼만 UPDATE SQL에 포함한다. 하지만 변경된 컬럼 조합마다 SQL이 달라져 SQL 캐싱이나 배치 처리에 불리할 수 있으므로 성능 측정 후 적용해야 한다.

그 밖에도 다음 방법을 사용할 수 있다.

- 자주 변경되는 필드를 별도 엔티티와 테이블로 분리한다.
- 변경하면 안 되는 필드에 `updatable = false`를 설정한다.
- 특정 컬럼만 수정하는 JPQL Update Query를 사용한다.
- 동시성 문제가 있다면 `@Version`을 이용한 낙관적 락을 적용한다.

---

### 15) Flush는 언제 발생하는가?

Flush는 영속성 컨텍스트의 변경 내용을 DB에 동기화하는 과정이다.

주요 발생 시점은 다음과 같다.

1. 직접 호출할 때 발생한다.

```java
entityManager.flush();
```

1. 트랜잭션을 Commit하기 직전에 발생한다.

```java
transaction.commit();
```

1. 기본 `FlushModeType.AUTO` 상태에서 JPQL 쿼리를 실행하기 전에 발생할 수 있다.

JPQL 조회 결과가 영속성 컨텍스트의 변경 내용과 달라지는 것을 방지하기 위해 필요한 경우 먼저 Flush한다.

1. Spring Data JPA의 `flush()` 또는 `saveAndFlush()`를 호출할 때 발생한다.

```java
memberRepository.saveAndFlush(member);
```

Flush는 SQL을 DB에 전달하는 것이며 트랜잭션을 Commit하는 것은 아니다. 따라서 Flush 이후에도 트랜잭션이 롤백되면 변경 내용은 최종적으로 DB에 저장되지 않는다.

---

### 16) 영속성 컨텍스트와 EntityManager는 항상 1:1인가?

항상 1:1이라고 단정할 수는 없다.

일반적인 애플리케이션 관리 방식에서는 하나의 실제 EntityManager가 하나의 영속성 컨텍스트를 관리한다. 하지만 Spring에서 주입받는 EntityManager는 실제 EntityManager가 아닌 프록시일 수 있다.

이 프록시는 실행 중인 트랜잭션에 따라 서로 다른 실제 EntityManager와 영속성 컨텍스트에 연결된다.

또한 확장 영속성 컨텍스트인 `PersistenceContextType.EXTENDED`를 사용하면 하나의 영속성 컨텍스트가 여러 트랜잭션에 걸쳐 유지될 수도 있다.

따라서 일반적인 실제 EntityManager 기준으로는 1:1에 가깝지만, Spring의 프록시와 영속성 컨텍스트 생명주기까지 고려하면 항상 고정된 1:1 관계는 아니다.

---

### 17) EntityManager와 트랜잭션은 항상 1:1인가?

항상 1:1은 아니다.

다음과 같은 경우에는 1:1이 아닐 수 있다.

- 하나의 EntityManager가 순차적으로 여러 트랜잭션에 사용될 수 있다.
- 확장 영속성 컨텍스트는 여러 트랜잭션에 걸쳐 유지될 수 있다.
- 조회 작업에서는 EntityManager가 트랜잭션 없이 존재할 수도 있다.
- JTA 환경에서는 하나의 트랜잭션에 여러 Persistence Unit의 EntityManager가 참여할 수 있다.



# 3주차 미션: Spring Security와 JWT 인증·인가

---

## 1. JWT 개념 정리

### 1.1 JWT의 구조

JWT(JSON Web Token)는 다음 세 부분으로 구성된다.

```
Header.Payload.Signature
```

#### Header

토큰의 종류와 서명 알고리즘 정보를 담는다.

```json
{
  "alg": "HS256",
  "typ": "JWT"
}
```

서버에서 허용한 `HS256` 알고리즘과 비밀키를 사용해 토큰을 생성하고 검증한다.

#### Payload

사용자와 토큰에 관한 Claim을 담는다.

| Claim | 의미 | 사용 값 |
| --- | --- | --- |
| `iss` | 토큰 발급자 | `cgv-api` |
| `sub` | 토큰의 주체 | 사용자 `username` |
| `iat` | 토큰 발급 시각 | 토큰 생성 시각 |
| `exp` | 토큰 만료 시각 | 설정된 만료 시간 |
| `role` | 사용자 권한 | `ROLE_USER`, `ROLE_ADMIN` |
| `type` | 토큰 종류 | `access`, `refresh` |

Payload는 Base64 URL Encoding된 값이지 암호화된 값이 아니다. 따라서 비밀번호, 개인정보와 같은 민감한 정보를 넣으면 안 된다.

#### Signature

Header와 Payload가 서버에서 발급된 이후 변조되지 않았음을 확인하는 서명이다.

클라이언트가 Payload의 `username`이나 `role`을 임의로 변경하면 기존 Signature와 일치하지 않으므로 서버가 해당 토큰을 거부한다.

JWT 서명은 내용을 숨기는 암호화가 아니라 무결성을 검증하기 위한 장치다.

### 1.2 Access Token과 Refresh Token

| 구분 | Access Token | Refresh Token |
| --- | --- | --- |
| 목적 | 일반 API 접근 | Access Token 재발급 |
| 만료 시간 | 비교적 짧음 | 비교적 김 |
| 전달 위치 | `Authorization` 헤더 | 재발급 요청 시 전달 |
| 서버 저장 | 필수 아님 | 현재 프로젝트에서는 DB 저장 |
| 일반 API 접근 | 가능 | 불가능 |

현재 토큰에는 `type` Claim이 들어 있다. `JwtTokenProvider.parseAccessToken()`은 `type=access`인 토큰만 허용하므로 Refresh Token을 일반 API 접근에 사용할 수 없다.

현재 구현은 로그인 시 두 토큰을 발급하고 Refresh Token을 DB에 저장하는 단계까지 완료했다. (Refresh Token 재발급과 로그아웃 시 폐기는 아직 미구현)

### 1.3 쿠키, 세션, JWT의 차이

- 쿠키는 브라우저가 데이터를 보관하고 요청에 실어 보내는 전달·저장 방식이다.
- 세션은 서버가 사용자 인증 상태를 저장하는 방식이다.
- JWT는 정보를 Claim으로 담고 서명하는 토큰 형식이다.

세션 기반 인증에서는 서버가 세션 저장소에 로그인 상태를 유지한다. JWT 기반 인증에서는 클라이언트가 매 요청마다 토큰을 보내고 서버는 토큰을 검증해 인증 정보를 다시 만든다.

이번 프로젝트는 세션과 인증 쿠키를 사용하지 않고 헤더로만 인증 정보를 전달한다.

```
Authorization: Bearer <access-token>
```

### 1.4 인증과 인가

- 인증(Authentication)은 사용자가 누구인지 확인하는 과정이다.
- 인가(Authorization)는 인증된 사용자가 해당 기능을 사용할 권한이 있는지 확인하는 과정이다.

예를 들어 로그인과 JWT 검증은 인증이고, 일반 사용자가 영화 등록 API를 호출하지 못하게 막는 것은 인가다.

| 상태 코드 | 의미 | 예시 |
| --- | --- | --- |
| `401 Unauthorized` | 사용자를 인증할 수 없음 | 토큰 없음, 만료 또는 변조된 토큰 |
| `403 Forbidden` | 인증됐지만 필요한 권한이 없음 | `ROLE_USER`로 관리자 API 호출 |

쉽게 표현하면 `401`은 “누구인지 확인할 수 없음”, `403`은 “누구인지는 알지만 권한이 없음”이다.

### 1.5 OAuth 2.0과 JWT의 차이

OAuth 2.0은 제3자 애플리케이션에 제한된 접근 권한을 위임하기 위한 인가 프레임워크다. JWT는 정보를 서명해 전달하는 토큰 형식이다.

OAuth 2.0에서 Access Token의 형식으로 JWT를 사용할 수 있지만, OAuth 2.0의 모든 토큰이 반드시 JWT인 것은 아니다. 반대로 JWT를 사용한다고 해서 OAuth 2.0을 구현한 것도 아니다.

---

## 2. 프로젝트 인증 구조

### 2.1 주요 패키지 구조

```
global
├── config
│   ├── JwtConfig
│   ├── OpenApiConfig
│   └── SecurityConfig
├── filter
│   ├── LoginFilter
│   └── JwtAuthenticationFilter
├── handler
│   ├── LoginSuccessHandler
│   ├── LoginFailureHandler
│   ├── JwtAuthenticationEntryPoint
│   └── JwtAccessDeniedHandler
├── jwt
│   ├── JwtProperties
│   ├── JwtTokenClaims
│   ├── JwtTokenProvider
│   └── TokenType
└── exception
    ├── JwtTokenExpiredException
    └── JwtTokenInvalidException
```

### 2.2 JWT 의존성

```groovy
implementation 'io.jsonwebtoken:jjwt-api:0.13.0'
runtimeOnly 'io.jsonwebtoken:jjwt-impl:0.13.0'
runtimeOnly 'io.jsonwebtoken:jjwt-jackson:0.13.0'
```

### 2.3 외부 설정

```yaml
jwt:
secret: ${JWT_SECRET}
access-token-expiration: ${JWT_ACCESS_EXPIRATION}
refresh-token-expiration: ${JWT_REFRESH_EXPIRATION}
issuer: cgv-api
```

로컬 `.env` 예시

```
JWT_SECRET=<Base64로 인코딩된 충분히 긴 비밀키>
JWT_ACCESS_EXPIRATION=30m
JWT_REFRESH_EXPIRATION=14d
```

---

## 3. 회원가입과 로그인

### 3.1 회원가입

일반 회원가입 요청에서는 클라이언트가 권한을 선택할 수 없고 서버가 항상 `USER` 권한을 부여한다.

비밀번호는 평문으로 저장하지 않고 `BCryptPasswordEncoder`로 해시한 뒤 저장한다.

```java
UserEntity userEntity = UserEntity.createLocalUser(
        request.username(),
        passwordEncoder.encode(request.password()),
        request.nickname()
);
```

### 3.2 로그인 흐름

```
POST /login
→ LoginFilter가 username과 password 추출
→ AuthenticationManager에 인증 요청
→ DaoAuthenticationProvider
→ UserDetailsService로 사용자 조회
→ PasswordEncoder로 비밀번호 비교
→ 인증 성공
→ LoginSuccessHandler
→ Access Token과 Refresh Token 발급
```

로그인 요청 예시는 다음과 같다.

```
POST /login
Content-Type: application/json
```

```json
{
  "username": "test-user",
  "password": "password1234"
}
```

로그인 성공 응답은 다음과 같다.

```json
{
  "accessToken": "eyJ...",
  "refreshToken": "eyJ..."
}
```

존재하지 않는 계정과 잘못된 비밀번호는 계정 존재 여부가 노출되지 않도록 동일한 응답으로 처리한다.

```json
{
  "status": 401,
  "divisionCode": "AUTH001",
  "resultMsg": "아이디 또는 비밀번호가 올바르지 않습니다.",
  "errors": [],
  "reason": null
}
```

---

## 4. Access Token 발급과 검증

`JwtTokenProvider`는 토큰 생성과 검증을 담당한다.

토큰을 생성할 때 다음 정보를 포함한다.

```java
Jwts.builder()
        .issuer(properties.issuer())
        .subject(username)
        .claim("role", role)
        .claim("type", tokenType.value())
        .issuedAt(Date.from(issuedAt))
        .expiration(Date.from(expiresAt))
        .signWith(secretKey, Jwts.SIG.HS256)
        .compact();
```

검증할 때는 다음 항목을 확인한다.

- 서버가 가진 키와 서명이 일치하는가?
- 토큰이 만료되지 않았는가?
- `iss`가 서버에서 기대하는 `cgv-api`인가?
- Access Token과 Refresh Token의 종류가 일치하는가?
- `username`과 `role` Claim이 존재하는가?

검증에 성공한 토큰에서만 `username`과 `role`을 사용한다.

---

## 5. JWT 인증 필터와 SecurityContext

`JwtAuthenticationFilter`는 `OncePerRequestFilter`를 상속하며 요청마다 한 번 실행된다.

```
HTTP 요청
→ Authorization 헤더 확인
→ Bearer Access Token 추출
→ JwtTokenProvider.parseAccessToken()
→ username과 role 추출
→ UserDetails 생성
→ Authentication 생성
→ 새 SecurityContext에 Authentication 저장
→ 다음 필터로 전달
```

인증 객체를 만드는 핵심 코드는 다음과 같다.

```java
UserDetails principal = User.withUsername(claims.username())
        .password("")
        .authorities(claims.role())
        .build();

Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities()
        );
```

JWT 검증 이후에는 비밀번호를 다시 사용할 필요가 없으므로 인증 객체에 비밀번호를 보관하지 않는다.

```java
SecurityContext context = SecurityContextHolder.createEmptyContext();
context.setAuthentication(authentication);
SecurityContextHolder.setContext(context);
```

토큰이 없는 요청은 인증 객체를 만들지 않고 다음 필터로 전달한다. 공개 API는 정상 처리되고, 보호 API는 이후 인가 단계에서 `401`로 처리된다.

---

## 6. Security 설정과 접근 제어

### 6.1 Stateless 설정

```java
.sessionManagement(session -> session
        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
)
```

서버 세션에 인증 상태를 저장하지 않는다. 따라서 정상 인증 요청 직후라도 다음 요청에 Access Token이 없으면 다시 `401`이 발생한다.

이번 인증 방식에서 사용하지 않는 기본 폼 로그인과 HTTP Basic 인증도 비활성화했다.

```java
.formLogin(AbstractHttpConfigurer::disable)
.httpBasic(AbstractHttpConfigurer::disable)
```

### 6.2 공개 API

다음 API는 토큰 없이 접근할 수 있다.

- Swagger와 OpenAPI 문서
- 회원 존재 확인
- 회원가입
- 로그인
- 영화 조회
- 영화관, 상영관, 매점 상품 조회
- 상영정보와 좌석 조회

### 6.3 로그인 사용자 API

`/api/me/**` 경로는 정상 Access Token이 필요하다.

```
POST   /api/me/favorite-movies/{movieId}
GET    /api/me/favorite-movies
DELETE /api/me/favorite-movies/{movieId}

POST   /api/me/favorite-cinemas/{cinemaId}
GET    /api/me/favorite-cinemas
DELETE /api/me/favorite-cinemas/{cinemaId}

POST   /api/me/reservations
GET    /api/me/reservations
GET    /api/me/reservations/{reservationId}
DELETE /api/me/reservations/{reservationId}

POST   /api/me/purchases
GET    /api/me/purchases
GET    /api/me/purchases/{purchaseId}
```

Controller는 클라이언트가 보낸 `userId`를 신뢰하지 않고 다음과 같이 인증 사용자를 받는다.

```java
@AuthenticationPrincipal UserDetails userDetails
```

Controller가 `userDetails.getUsername()`을 Service에 전달하면 Service가 실제 `UserEntity`를 조회한다. Repository에서 사용하는 사용자 ID는 클라이언트 입력값이 아니라 서버가 인증된 username으로 조회한 ID다.

상세 예매와 구매 내역은 인증 사용자의 ID와 데이터 소유자의 ID를 비교한다. 일치하지 않으면 실제 변경 전에 접근을 거부한다.

### 6.4 관리자 API

다음 운영 데이터 변경 API는 `hasRole("ADMIN")` 규칙을 적용했다.

(일반 회원가입은 항상 `ROLE_USER`를 부여. 관리자 계정은 DB 또는 테스트 데이터로 별도 준비해야 함)

```
POST   /api/movies
DELETE /api/movies/{movieId}

POST   /api/cinemas
DELETE /api/cinemas/{cinemaId}

POST   /api/cinemas/{cinemaId}/auditoriums
POST   /api/screenings
```

`hasRole("ADMIN")`은 내부적으로 `ROLE_ADMIN` 권한을 검사한다.

```
토큰 없음      → 401
ROLE_USER     → 403
ROLE_ADMIN    → 정상 처리
```

---

## 7. CSRF 설정

```java
.csrf(AbstractHttpConfigurer::disable)
```

이번 프로젝트는 세션이나 인증 쿠키를 사용하지 않고, 클라이언트가 직접 `Authorization` 헤더에 Bearer Token을 넣는 Stateless API다.

브라우저는 다른 사이트의 요청에 임의의 `Authorization` 헤더를 자동으로 붙이지 않으므로, CSRF 보호를 비활성화했다.

---

## 8. 인증·인가 실패 처리

필터 계층에서 발생한 예외는 `@RestControllerAdvice`가 자동으로 처리한다고 가정할 수 없다. 따라서 Spring Security 전용 처리기와 JWT 필터에서 공통 JSON 응답을 작성한다.

| 상황 | 처리 클래스 | HTTP 상태 | 코드 |
| --- | --- | --- | --- |
| 로그인 계정 또는 비밀번호 불일치 | `LoginFailureHandler` | 401 | `AUTH001` |
| 만료된 Access Token | `JwtAuthenticationFilter` | 401 | `AUTH002` |
| 변조되거나 유효하지 않은 토큰 | `JwtAuthenticationFilter` | 401 | `AUTH003` |
| 토큰 없이 보호 API 접근 | `JwtAuthenticationEntryPoint` | 401 | `AUTH004` |
| 인증됐지만 권한 부족 | `JwtAccessDeniedHandler` | 403 | `AUTH005` |

예를 들어 토큰 없이 보호 API에 접근하면 다음 응답을 반환한다.

```json
{
  "status": 401,
  "divisionCode": "AUTH004",
  "resultMsg": "인증 토큰이 필요합니다.",
  "errors": [],
  "reason": null
}
```

일반 사용자가 관리자 API에 접근하면 다음 응답을 반환한다.

```json
{
  "status": 403,
  "divisionCode": "AUTH005",
  "resultMsg": "해당 요청에 접근할 권한이 없습니다.",
  "errors": [],
  "reason": null
}
```

---

## 8. 구현하며 알게 된 점

JWT를 발급하는 것만으로 인증 구현이 끝나는 것이 아니었다. 발급된 토큰을 매 요청에서 검증하고, 검증된 정보로 `Authentication`을 만든 뒤 `SecurityContext`에 저장해야 Spring Security의 인가 기능과 `@AuthenticationPrincipal`을 사용할 수 있었다.

또한 URL의 `userId`를 제거하는 이유를 이해했다. API가 인증을 요구하더라도 클라이언트가 전달한 사용자 ID를 그대로 신뢰하면 다른 사용자의 데이터에 접근할 수 있다. JWT에서 확인한 username으로 서버가 사용자를 조회하고, 그 사용자의 ID로 찜·예매·구매를 처리해야 사용자별 접근 제어가 완성된다.

마지막으로 `401`과 `403`은 단순히 상태 코드만 다른 것이 아니라 실패 지점도 다르다는 것을 알게 되었다. 인증 정보가 없으면 `AuthenticationEntryPoint`, 인증은 됐지만 권한이 부족하면 `AccessDeniedHandler`가 동작한다. 필터에서 발생한 JWT 예외는 Controller 예외 처리와 별도로 다뤄야 한다는 점도 확인했다.

---

# 4주차 미션 : CGV 주문·결제와 동시성 처리 정리

## 1. 동시성 문제와 해결 방법 조사

### 동시성 문제란?

여러 요청이 같은 데이터를 비슷한 시점에 읽고 수정하면서, 처리 결과가 의도와 달라지는 문제다. 각 요청의 코드가 순서대로 실행될 때 정상이어도, 여러 요청의 실행 순서가 섞이면 문제가 생길 수 있다.

예를 들어 팝콘 재고가 1개 남았을 때 두 구매 요청이 다음 순서로 실행될 수 있다.

| 순서 | 요청 A | 요청 B |
| --- | --- | --- |
| 1 | 재고가 1개인지 확인한다. | |
| 2 | | 재고가 1개인지 확인한다. |
| 3 | 주문을 만들고 재고를 0개로 변경한다. | |
| 4 | | 주문을 만들고 재고를 0개로 변경한다. |

재고는 1개였지만 주문은 2개가 만들어질 수 있다.

문제의 원인은 재고를 확인하는 시점과 수정하는 시점 사이에 다른 요청이 들어올 수 있다는 것이다. 따라서 여러 요청이 같은 데이터를 확인하고 변경하는 순서를 제어해야 한다.

### 트랜잭션과 동시성 제어의 차이

트랜잭션은 여러 DB 작업을 하나의 단위로 처리하는 방법이다. 주문 저장과 재고 차감을 묶으면 두 작업을 함께 반영하거나, 오류가 났을 때 함께 되돌릴 수 있다.

하지만 `@Transactional`을 붙였다는 이유만으로 다른 구매 요청이 같은 재고를 동시에 확인하지 못하는 것은 아니다. 함께 반영할 작업을 묶는 것과, 여러 요청의 접근 순서를 정하는 것은 별개의 문제다.

### 해결 방법 비교

| 방법 | 동작 방식 | 장점 | 주의할 점과 적합한 상황 |
| --- | --- | --- | --- |
| `synchronized`, Java의 `Lock` | 같은 잠금 객체를 사용하는 스레드가 차례대로 실행되게 한다. | 한 프로그램 안에서 적용하기 쉽다. | 서로 다른 서버의 요청까지 제어하지 못한다. 한 서버 안의 공유 데이터에 적합하다. |
| DB 비관적 잠금 | 데이터를 읽을 때 변경을 위한 잠금을 먼저 얻는다. | 같은 DB의 데이터를 바꾸는 요청을 순서대로 처리할 수 있다. | 잠금 대기나 서로의 잠금을 기다리는 교착 상태가 생길 수 있다. 같은 재고·좌석에 요청이 몰리는 경우에 고려할 수 있다. |
| DB 낙관적 잠금 | 데이터를 읽었을 때의 버전과 수정할 때의 버전을 비교한다. | 충돌이 적을 때 미리 잠금을 오래 잡지 않아도 된다. | 충돌하면 실패 처리나 재시도가 필요하다. 이미 실행한 외부 결제까지 자동으로 되돌리지는 못한다. |
| 조건부 UPDATE | 수량이나 상태 조건을 만족할 때만 SQL 한 번으로 변경한다. | 재고 검사와 차감을 한 문장으로 처리할 수 있다. | 변경된 행 수를 확인해야 한다. 여러 상품 주문은 하나라도 실패하면 전체를 되돌려야 한다. |
| UNIQUE 제약조건 | 중복되면 안 되는 값의 조합을 DB에서 제한한다. | 서로 다른 서버가 요청해도 중복 저장을 막는다. | 재고 수량이나 취소 잔액 계산까지 해결해주지는 않는다. |
| 분산 잠금 | 여러 서버가 외부 저장소 등을 통해 같은 잠금을 사용한다. | 하나의 DB 행으로 제어하기 어려운 공유 작업에 적용할 수 있다. | 잠금 만료와 장애 처리 등이 필요하다. 현재 서비스는 공통 DB의 행 잠금으로 제어할 수 있어 추가하지 않았다. |

DB 잠금 조회는 트랜잭션이 끝날 때 해제된다. Spring Data JPA에서는 저장소 조회 메서드에 `@Lock`을 지정할 수 있다. 낙관적 잠금에 사용하는 `@Version`은 읽은 뒤 다른 요청이 데이터를 바꿨는지 확인한다.

## 2. 우리 서비스에서 발견한 동시성 문제

주문 생성, 결제 승인, 취소에서 같은 데이터에 여러 요청이 접근할 수 있었다. 중점적으로 확인한 지점은 다음과 같다.

| 대상 | 동시에 발생할 수 있는 요청 | 제어하지 않았을 때 생길 수 있는 문제 |
| --- | --- | --- |
| 매점 재고 | 같은 영화관의 같은 상품을 여러 사용자가 주문한다. | 남은 수량보다 많은 주문이 생성되거나 재고 값이 잘못 저장된다. |
| 영화 좌석 | 같은 회차의 같은 좌석을 여러 사용자가 선택한다. | 서로 다른 예매가 같은 좌석을 확보한다. |
| 결제 승인 | 하나의 주문에 승인 요청이 중복으로 들어온다. | 같은 결제에 승인 작업을 여러 개 시작하거나 결과를 중복 반영한다. |
| 부분 취소 | 남은 금액을 기준으로 서로 다른 취소 요청이 들어온다. | 각 요청은 가능한 금액으로 판단했지만 취소 합계는 잔액을 초과한다. |
| 재고 반환 | 같은 주문의 취소·실패 처리가 반복된다. | 주문 수량보다 많은 재고를 반환한다. |
| 처리 중 결제와 주문 만료 | 승인 응답을 기다리는 동안 만료·취소 요청이 들어온다. | 토스에서는 승인됐는데 우리 서버는 재고나 좌석을 다른 주문에 배정할 수 있다. |

특히 영화 예매는 결제 대기 상태에서도 좌석을 확보해야 한다. 확정 예매만 중복 검사에 포함하면, 결제 대기 중인 좌석을 다른 사용자가 다시 예매할 수 있다.`PENDING_PAYMENT`와 `CONFIRMED`를 모두 좌석을 점유하는 상태로 취급한다.

또한 결제 결과를 받지 못한 상황은 단순한 실패와 구분해야 한다. 토스에서는 성공했지만 응답만 유실됐을 수 있기 때문이다. 이때 재고나 좌석을 바로 해제하면 결제 결과와 주문 상태가 맞지 않게 된다.

## 3. 해결 방법을 선택한 이유

### 재고와 좌석에는 DB 비관적 잠금을 적용했다

재고와 좌석은 요청이 처리되는 순간에 다른 요청이 먼저 사용했는지 확인해야 하는 데이터다. 그래서 해당 데이터를 잠근 뒤 수량과 점유 상태를 검사하도록 했다.

매점 주문은 영화관별 재고를 잠근 다음 수량을 검사하고 차감한다. 영화 예매는 선택한 좌석을 잠근 다음 같은 회차의 점유 내역을 검사한다. 먼저 처리한 요청이 끝난 뒤 다음 요청이 상태를 확인하도록 만드는 방식이다.

서버가 여러 대가 되더라도 같은 DB를 사용하고 모든 변경 경로가 같은 잠금 규칙을 따르면 적용할 수 있다.

### 함께 성공해야 하는 DB 변경을 트랜잭션으로 묶었다

매점의 재고만 줄어들고 주문 저장이 실패하거나, 결제만 완료로 바뀌고 예매 확정은 실패하는 상황을 막기 위해 다음 작업들을 각각 묶었다.

| 처리 단위 | 같은 트랜잭션에 포함한 작업 |
| --- | --- |
| 매점 주문 생성 | 재고 잠금·검사, 금액 계산, 주문 생성, 재고 차감, 주문 상품 저장, 결제 대기 정보 저장 |
| 영화 예매 생성 | 좌석 잠금·중복 검사, 금액 계산, 결제 대기 예매·좌석 기록·결제 정보 저장 |
| 승인 준비 | 주문·결제 잠금, 요청 확인, 승인 처리 중 작업 저장 |
| 승인 결과 반영 | 토스 응답 확인, 결제 완료, 주문 구매 확정 또는 예매 확정, 작업 성공과 응답 결과 저장 |
| 전체 취소 결과 반영 | 결제 취소 반영, 주문·예매 취소, 재고 반환 또는 좌석 해제, 작업 성공 기록 |

### 토스 통신은 DB 트랜잭션 밖에서 수행

토스 응답을 기다리는 동안 DB 잠금을 계속 유지하면 다른 요청이 오래 대기할 수 있다. 그래서 승인·취소를 다음 세 단계로 나눴다.

```text
첫 번째 DB 트랜잭션: 확인·잠금 → PROCESSING 작업 저장 → 커밋
외부 통신: 토스 승인 또는 취소 요청
두 번째 DB 트랜잭션: 다시 잠금 → 결과 확인 → 관련 상태 변경 → 커밋
```

첫 번째 트랜잭션이 끝나면 잠금은 풀리지만, 처리 중이라는 기록은 DB에 남는다. 다른 요청은 이 기록을 확인해 새 승인·취소를 시작하지 못한다. 토스 통신을 담당하는 `PaymentService`와 DB 처리를 담당하는 `PaymentTransactionService`를 별도 Spring Bean으로 두어 각 트랜잭션이 실제 프록시를 통해 실행되게 했다.

### 잠금 순서와 조회 기준을 맞췄다

승인·취소·만료 처리는 주문 또는 예매 → 결제 → 작업 기록 순으로 잠근다. 여러 재고나 좌석은 ID 순으로 조회하도록 했다. 요청마다 잠금 순서가 달라 서로 기다리는 문제를 줄이기 위한 선택이다. 이 규칙이 모든 교착 상태를 없앤다는 의미는 아니다.

영화 예매 생성에는 `READ_COMMITTED`도 적용했다. 이는 다른 트랜잭션이 확정한 내용을 일반 조회마다 새로 읽는 격리 수준이다. 좌석 잠금을 기다린 뒤에는 먼저 완료된 예매를 확인해야 하기 때문이다. 다만 이 설정만으로 중복 예매가 방지되는 것은 아니므로 좌석 잠금과 함께 사용한다.

### DB 제약조건과 버전 검사도 함께 사용

주문번호, 결제 대상, 결제 키, 결제 작업의 멱등키 조합에 UNIQUE 제약조건을 두었다. `Payment`와 `PaymentOperation`에는 `@Version`을 적용해 오래된 값으로 결과를 덮어쓰는 것도 감지한다.

## 4. 동시성 문제 재현 과정

### 같은 결제의 승인 요청이 겹치는 상황

테스트: `승인중_동일요청이_동시에들어와도_PG승인은_한번만_호출한다`

1. 결제 대기 주문을 준비한다.
2. 첫 번째 승인 요청이 토스 호출에 도달하면 응답을 기다리게 한다.
3. 첫 요청이 처리 중인 동안 같은 본문과 멱등키로 요청 7개를 더 보낸다.
4. 추가 요청들이 처리 중 오류인 `PAY007`로 거절되는지 확인한다.
5. 첫 번째 토스 응답을 반환한다.
6. 첫 요청은 결제 완료가 되고, 토스 승인 호출은 총 1회인지 확인한다.

DB 트랜잭션을 종료한 뒤에도 `PROCESSING` 기록으로 중복 승인을 막는지 확인한다.
토스를 호출하는 시점에 DB 트랜잭션이 열려 있지 않은지도 검사한다.

### 서로 다른 부분 취소 요청이 겹치는 상황

테스트: `다른_부분취소도_직렬화하여_취소합계가_승인금액을_넘지_않는다`

1. 10,000원 결제를 승인한다.
2. 첫 번째 7,000원 취소 요청을 시작하고 토스 응답을 기다리게 한다.
3. 다른 멱등키로 7,000원 취소를 요청한다.
4. 첫 취소가 처리 중이므로 두 번째 요청이 `PAY007`로 거절되는지 확인한다.
5. 첫 취소를 성공시키고 잔액이 3,000원인지 확인한다.
6. 두 번째 요청을 다시 보내면 이제는 잔액 초과인 `PAY010`으로 거절되는지 확인한다.
7. 토스 취소 호출은 총 1회인지 확인한다.

잠금만 검사하는 것이 아니라, 외부 통신 중 새 작업을 막고 완료 후 잔액을 다시 확인하는 과정까지 검사한다.

### 같은 좌석을 동시에 예매하는 상황

테스트: `같은좌석을_동시에_예매해도_결제대기예매는_한건만_생성된다`

1. 미래 상영 회차와 선택 가능한 좌석을 준비한다.
2. 같은 회차의 같은 좌석 목록으로 예매 요청 8개를 준비한다.
3. 시작 신호를 주어 요청들을 동시에 실행한다.
4. 예매 생성 성공은 1건이고 나머지는 좌석 중복으로 거절되는지 확인한다.
5. 해당 회차에 예매와 결제가 각각 1건만 저장됐는지 확인한다.


## 5. 전체 주문 및 결제 흐름

### 주문 생성과 결제 승인은 다른 단계다

주문 생성은 무엇을 얼마에 구매할지 서버에 저장하고 재고나 좌석을 확보하는 단계다.
이때 토스 승인을 실행하지 않는다.
이후 사용자가 토스 결제창에서 인증하고, 우리 서버가 토스에 최종 승인을 요청해야 구매가 확정된다.

토스 결제는 요청·인증·승인의 과정으로 진행된다.

### 매점 구매 흐름

| 순서 | 요청 방향과 처리 | 결과 |
| --- | --- | --- |
| 1 | 클라이언트 → 우리 서버: `POST /api/me/purchases` | 영화관·상품·수량을 전달한다. |
| 2 | 우리 서버: 재고 잠금, 수량 검사, 금액 계산, 주문·상품·결제 정보 저장 | 주문 `PENDING_PAYMENT`, 결제 `READY`로 저장하고 재고를 차감한다. |
| 3 | 우리 서버 → 클라이언트: 주문 생성 응답 | `purchaseId`, `orderId`, `totalAmount`, `expiresAt` 등을 반환한다. |
| 4 | 클라이언트 → 토스 SDK: 결제창 요청 | 서버에서 받은 주문번호·금액으로 결제 인증을 진행한다. |
| 5 | 토스 인증 후 브라우저가 성공 URL로 이동 | 클라이언트가 `paymentKey`, `orderId`, `amount`를 받는다. |
| 6 | 클라이언트 → 우리 서버: `POST /api/me/payments/confirm` | 인증 결과와 승인용 멱등키를 보낸다. |
| 7 | 우리 서버 → 토스 서버: `POST /v1/payments/confirm` | 서버에서 요청을 확인하고 토스 승인을 요청한다. |
| 8 | 우리 서버: 승인 결과 저장 | 주문 `PAID`, 결제 `DONE`, 승인 작업 `SUCCEEDED`를 함께 저장한다. |

재고는 주문 생성 시 차감했으므로 승인 성공 시 다시 차감하지 않는다. 서버에 저장한 주문 금액은 이후 상품 가격이 바뀌어도 유지된다.

현재 매점 테스트 화면은 `/payment-demo/index.html`이다. 이 화면은 주문 생성부터 토스 인증 후 승인 API 호출까지 연결한다. 인증에 실패하거나 사용자가 결제창을 닫았다는 이유만으로 이미 확보한 재고를 즉시 반환하지는 않는다.

### 영화 예매 흐름

영화 예매는 `POST /api/me/reservations`로 상영 회차와 좌석 목록을 전달한다. 서버는 좌석을 잠그고 중복 여부를 확인한 뒤 `PENDING_PAYMENT` 예매, 좌석 기록, `READY` 결제를 함께 저장한다.

응답에는 `reservationId`, `paymentId`, `orderId`, `totalAmount`, `expiresAt`이 포함된다. 클라이언트는 이 주문번호와 금액으로 토스 인증을 진행하고 매점과 같은 승인 API를 사용한다. 승인 성공 시 결제는 `DONE`, 예매는 `CONFIRMED`가 되고 확정 시각을 기록한다.

### 조회·취소·만료

결제 조회는 `GET /api/me/payments/{paymentId}`를 사용한다. 일반 조회에서는 우리 DB의 결제 상태와 작업 이력을 읽는다. 영화 결제에는 현재 예매 상태와 확정 시각도 포함된다. 결과가 불명확한 승인을 복구할 때는 토스 조회를 추가로 사용한다.

취소는 `POST /api/me/payments/{paymentId}/cancellations`로 요청하고, 서버가 토스 취소 API를 호출한다. 매점은 전체·부분 금액 취소를 지원하고 영화는 전체 취소만 지원한다. 토스 취소 성공을 확인한 뒤 관련 상태를 반영한다.

매점 주문의 유효시간은 생성 후 30분이다. 영화 예매는 최대 10분이며 상영 시작 시각을 넘지 않는다. 이 시간은 서비스가 정한 주문·좌석 확보 정책이다. 매점은 승인 요청에서 만료를 확인하며, 영화는 좌석 조회와 새 예매 생성 때 안전하게 정리할 수 있는 만료 예매도 정리한다. 별도 주기 실행 작업은 없다.

승인 처리 중이거나 결과가 불명확한 예매는 기한이 지났다는 이유만으로 좌석을 해제하지 않는다. 실제 결제 여부를 확인하기 전에 다른 예매에 좌석을 넘기지 않기 위해서다.

## 6. 결제 상태와 상태 전이

주문과 결제, 결제 요청의 상태를 나눠 관리했다. 승인 응답을 받지 못했을 때도 주문이 취소된 것인지, 결제 결과 확인이 필요한 것인지 구분하기 위해서다.

### 결제 상태: Payment

| 상태 | 의미 |
| --- | --- |
| `READY` | 결제 대기 상태다. 최종 승인 성공을 아직 반영하지 않았다. |
| `DONE` | 승인 성공을 확인하고 저장했다. |
| `PARTIAL_CANCELED` | 승인 금액의 일부를 취소했고 잔액이 남아 있다. |
| `CANCELED` | 남은 결제 금액이 모두 취소됐다. |
| `ABORTED` | 명확한 승인 거절이나 미결제 예매 취소 등으로 승인 전에 종료됐다. |
| `EXPIRED` | 처리하지 않은 주문의 유효시간이 지나 종료됐다. |

```text
READY → DONE → PARTIAL_CANCELED → CANCELED
             └────────────────→ CANCELED
READY → ABORTED
READY → EXPIRED
```

부분 취소 후에도 잔액이 남아 있으면 `PARTIAL_CANCELED`를 유지하며 여러 번 더 취소할 수 있다. 잔액은 최초 결제 금액에서 취소 누계를 뺀 값이다.

### 매점 주문 상태: Purchase

| 상태 | 의미 |
| --- | --- |
| `PENDING_PAYMENT` | 주문을 만들고 재고를 확보했으며 결제를 기다린다. |
| `PAID` | 결제 승인이 완료됐다. |
| `PARTIALLY_CANCELED` | 결제 금액 일부가 취소됐다. |
| `CANCELED` | 주문이 취소됐다. |
| `EXPIRED` | 미결제 주문이 만료됐다. |
| `LEGACY_COMPLETED` | 결제 연동 전에 만들어진 구매 이력이다. 토스 승인 기록을 의미하지 않는다. |

```text
PENDING_PAYMENT → PAID → PARTIALLY_CANCELED → CANCELED
                      └───────────────────→ CANCELED
PENDING_PAYMENT → CANCELED 또는 EXPIRED
```

현재 매점의 부분 취소는 금액 기준이다. 취소된 상품 수량을 특정하지 않으므로 부분 취소 때 재고를 반환하지 않고, 전체 취소 시 주문 수량을 반환한다.

### 영화 예매 상태: Reservation

| 상태 | 의미 |
| --- | --- |
| `PENDING_PAYMENT` | 결제를 기다리며 좌석을 확보한 상태다. |
| `CONFIRMED` | 결제 승인 성공으로 예매가 확정됐다. |
| `CANCELLED` | 예매가 취소됐다. |
| `EXPIRED` | 미처리 예매가 만료됐다. |

```text
PENDING_PAYMENT → CONFIRMED → CANCELLED
PENDING_PAYMENT → CANCELLED 또는 EXPIRED
```

`PENDING_PAYMENT`와 `CONFIRMED`는 모두 좌석을 점유한다. 취소·만료된 예매는 좌석 기록을 삭제하지 않아도 점유 대상에서 제외되므로 다시 선택할 수 있다.

### 승인·취소 작업 상태: PaymentOperation

| 상태 | 의미 |
| --- | --- |
| `PROCESSING` | 승인 또는 취소 작업을 시작했고 아직 결과가 확정되지 않았다. |
| `SUCCEEDED` | 작업 성공과 관련 DB 변경을 저장했다. |
| `FAILED` | 작업이 거절된 사실을 확인했다. |
| `UNKNOWN` | 응답 유실 등으로 결과를 아직 확정할 수 없다. |

```text
PROCESSING → SUCCEEDED 또는 FAILED
PROCESSING → UNKNOWN
UNKNOWN → PROCESSING → SUCCEEDED / FAILED / UNKNOWN
```

`UNKNOWN`은 결제 자체의 상태가 아니라 요청 작업의 상태다. 예를 들어 승인 응답을 놓치면 결제는 `READY`, 예매는 `PENDING_PAYMENT`를 유지하면서 승인 작업만 `UNKNOWN`이 될 수 있다. 취소 응답을 놓쳤다면 기존 결제 상태와 금액을 유지하고 취소 작업을 `UNKNOWN`으로 기록한다.

## 7. 결제 승인 과정

승인 요청은 다음 API로 받는다. `paymentKey`는 토스 인증 결과이다.

```http
POST /api/me/payments/confirm
Authorization: Bearer <accessToken>
Idempotency-Key: <이번 승인 작업의 고유 키>
Content-Type: application/json

{
  "paymentKey": "<토스 인증 결과의 paymentKey>",
  "orderId": "<주문 생성 응답의 orderId>",
  "amount": 10000
}
```

### 1단계: 승인 준비

`PaymentController`는 로그인 사용자, 요청 본문, 멱등키를 `PaymentService.confirm()`에 전달한다. 서비스는 `PaymentTransactionService.prepareConfirm()`을 호출한다.

이 메서드는 주문·결제를 잠그고 저장된 주문과 요청이 일치하는지 확인한다. 같은 키의 작업이 이미 있다면 기존 결과나 처리 상태를 확인한다. 신규 작업이 가능할 때만 `PROCESSING` 작업을 저장하고 트랜잭션을 끝낸다.

이 시점에 결제가 완료된 것은 아니다. 외부 승인을 요청해도 되는 작업이라는 사실을 먼저 저장한 것이다.

### 2단계: 토스 승인 요청

트랜잭션 밖에서 `TossPaymentClient.confirm()`을 호출한다. 실제 요청 주소는 `POST https://api.tosspayments.com/v1/payments/confirm`이다.

서버가 보관한 시크릿 키로 인증하고, 작업에 저장된 PG 멱등키를 전달한다. 같은 승인 작업을 복구할 때도 이 키를 바꾸지 않는다. 시크릿 키는 클라이언트로 전달하지 않는다.

### 3단계: 승인 결과 반영

토스 응답을 받으면 `PaymentTransactionService.complete()`가 새 트랜잭션을 시작한다. 관련 데이터를 다시 잠그고 응답이 해당 주문의 정상 승인 결과인지 확인한다.

정상 승인이라면 결제 키, 결제수단, 승인 시각과 결제 완료 상태를 저장한다. 매점은 주문을 `PAID`로 바꾸고, 영화는 예매를 `CONFIRMED`로 바꾸며 확정 시각을 기록한다. 작업 성공 상태와 재요청에 돌려줄 결과도 함께 저장한다.

모든 DB 변경이 성공해야 승인 성공 응답을 반환한다. 토스에서 성공했더라도 DB 반영에 실패했다면 결과 확인이 필요한 상태로 남기고 복구하도록 한다.

## 8. 멱등성이 필요한 이유와 적용 방법

### 같은 요청을 다시 보내도 중복 처리하지 않아야 한다

멱등성은 같은 작업을 여러 번 요청해도 상태가 반복해서 바뀌지 않도록 하는 성질이다. 결제에서는 응답을 받지 못한 사용자가 같은 승인을 다시 보내거나, 취소 결과를 확인하지 못해 다시 취소할 수 있다.

응답을 받지 못했다는 사실만으로 첫 요청이 실행되지 않았다고 판단할 수 없다. 그래서 재요청을 새로운 결제로 처리하지 않고 기존 작업을 찾아 확인할 방법이 필요하다.

동시성 제어는 여러 요청이 같은 데이터를 바꾸는 순서를 다룬다. 멱등성은 재전송된 요청이 이미 처리한 작업인지 구분한다. 서로 다른 7,000원 취소 두 건의 충돌은 동시성 제어로 막고, 같은 7,000원 취소의 반복 전송은 멱등성으로 한 번만 반영한다.

### 우리 서버에서의 처리

클라이언트는 승인·취소 요청마다 `Idempotency-Key`를 만들고, 같은 요청을 다시 보낼 때 같은 본문과 키를 유지한다. 우리 서버는 다음 조합으로 작업을 구분한다.

```text
결제 ID + 작업 종류(CONFIRM / CANCEL) + 클라이언트 멱등키
```

이 조합에 DB UNIQUE 제약조건을 적용했다. 또한 작업 종류·주문번호·결제 키·금액·취소 사유를 SHA-256 해시로 저장해 요청 내용이 같은지 비교한다. 해시는 요청 내용을 비교하기 위한 값이며 결제 정보를 암호화해 보관하는 기능은 아니다. 전체 취소인지 특정 금액 취소인지도 별도로 비교한다.

| 같은 키로 들어온 요청의 상태 | 처리 |
| --- | --- |
| 요청 내용이 다르다. | `409 / PAY006`으로 거절한다. |
| 이미 성공했다. | 저장된 당시 성공 결과를 반환한다. |
| 명확하게 실패했다. | 기존 실패 결과에 따라 거절한다. |
| 아직 처리 중이다. | 처리 중 오류를 반환한다. 설정된 대기 기한이 지났다면 같은 작업으로 복구할 수 있다. |
| 결과가 불명확하다. | 같은 작업의 토스 결과를 확인하고 복구한다. 다른 신규 작업은 막는다. |

성공 응답은 작업 완료 당시의 결제 상태와 취소 누계를 보관한다. 나중에 전체 취소가 됐더라도 과거 승인 요청의 재응답은 당시 결과를 유지한다. 현재 상태는 결제 조회 API로 확인한다.

### 토스에 전달하는 멱등키

클라이언트가 보낸 멱등키를 그대로 토스에 보내지는 않는다. 서버가 결제 작업마다 별도의 무작위 식별자(UUID)를 만들어 `pgIdempotencyKey`에 저장하고 토스 요청의 `Idempotency-Key` 헤더로 전달한다. 서로 다른 주문이 같은 클라이언트 멱등키를 사용하더라도 PG 요청이 섞이지 않게 하기 위해서다.

최초 작업 시각부터 15일에서 1분을 뺀 시간이 지나면 기존 POST를 자동 재전송하지 않는다. 결과를 모르는 작업을 새 키로 다시 보내지 않고 확인이 필요한 대상으로 남긴다. 승인 건은 토스 조회로 성공을 확인할 수 있다면 DB 결과를 복구할 수 있다.

## 9. 사용한 HTTP Client와 선택 이유

### 비교한 방식

| 방식 | 특징 | 장점 | 이번 프로젝트에서 고려한 점 |
| --- | --- | --- | --- |
| `RestClient` | 요청 후 응답을 기다리는 동기 방식이다. | 호출 흐름과 오류 처리를 순서대로 읽기 쉽다. 기존 Spring Web 환경에서 사용할 수 있다. | 현재 MVC·JPA 기반 서비스의 처리 방식에 맞는다. |
| `WebClient` | 응답 대기 중 실행 스레드를 계속 점유하지 않는 논블로킹 방식으로 구성할 수 있다. | 많은 외부 요청을 비동기로 조합하는 구조에 활용할 수 있다. | 현재 DB 처리는 JPA의 동기 방식이다. 클라이언트 하나를 바꾸는 것만으로 전체가 논블로킹이 되는 것은 아니다. |
| Spring Cloud OpenFeign | 인터페이스와 애너테이션으로 외부 API를 선언하는 방식이다. | API가 많을 때 호출 정의를 인터페이스로 정리하기 좋다. | 별도 의존성과 설정이 필요하다. 현재는 승인·조회·취소 호출이 적고, 직접 응답 검사를 구성하는 것으로 충분했다. |

### RestClient를 선택한 이유

현재 서비스는 요청을 받으면 DB에서 주문과 작업을 확인하고, 토스 응답을 받은 뒤 다시 DB에 반영하는 동기 흐름이다. 이 구조에서는 `RestClient`로 승인 요청과 예외 처리를 순서대로 작성하는 것이 적합하다고 판단했다.

또한 토스 응답을 바로 엔티티에 저장하지 않고, 요청·응답 DTO와 `TossPaymentException`으로 통신 처리를 분리했다. `TossPaymentClient`는 HTTP 요청과 응답 확인을 담당하고, 주문 확정이나 재고 변경은 서비스가 결정한다.

### 실제 설정

`TossPaymentConfig`에서 JDK `HttpClient`와 `RestClient`를 생성한다. 기본 주소는 `https://api.tosspayments.com`이며 시크릿 키는 환경변수로 전달받아 Basic 인증에 사용한다.

연결 제한시간의 기본값은 5초, 응답 읽기 제한시간은 60초다. JSON의 소수 금액을 정수로 임의 변환하거나 정상 JSON 뒤에 추가 내용이 붙은 응답도 허용하지 않도록 설정했다.

`RestClient`를 사용하더라도 응답을 기다리는 실행 스레드는 점유한다. DB 트랜잭션을 외부 통신과 분리한 이유는 대기 중 DB 연결과 잠금을 불필요하게 유지하지 않기 위해서다.

## 10. 외부 API 오류 처리 방법

### 오류가 났다고 항상 결제 실패는 아니다

외부 통신이 실패한 이유와 실제 결제 결과를 나눠 판단했다. 응답이 오지 않았더라도 토스에서 결제가 완료됐을 수 있다. 이 경우 주문을 취소하거나 재고를 반환하면 실제 결제 상태와 달라질 수 있다.

통신 계층인 `TossPaymentClient`는 오류를 다음 세 종류로 구분한다.

| 구분 | 의미 |
| --- | --- |
| `API_ERROR` | 토스가 오류 HTTP 응답과 오류 코드를 반환했다. |
| `COMMUNICATION_ERROR` | 타임아웃이나 통신 단절 등으로 응답을 정상적으로 받지 못했다. |
| `INVALID_RESPONSE` | 응답이 비어 있거나 JSON·금액·결제 식별자 등이 예상과 다르다. |

서비스는 이 구분에 HTTP 상태와 오류 코드를 함께 확인해 상태 변경 여부를 결정한다. HTTP 4xx라는 이유만으로 모든 요청을 확정 실패로 처리하지 않는다.

### 상황별 처리

| 상황 | 처리 방식 |
| --- | --- |
| 확인한 승인 거절 코드와 400·403 응답 | 작업을 `FAILED`, 결제를 `ABORTED`로 바꾸고 주문·예매를 취소한다. 확보 자원도 함께 해제한다. |
| 확인한 취소 거절 코드와 400·403 응답 | 취소 작업만 `FAILED`로 바꾸고 기존 결제 금액·주문·재고를 유지한다. |
| 타임아웃·연결 오류·응답 유실 | 작업을 `UNKNOWN`으로 기록하고 기존 주문·결제·재고·좌석을 유지한다. |
| 5xx 또는 처리 여부를 확신할 수 없는 PG 오류 | 임의로 실패를 확정하지 않고 `UNKNOWN`으로 남긴다. |
| 결제 키·주문번호·금액·통화·상태가 맞지 않는 응답 | 정상 결과로 저장하지 않고 결과 확인이 필요한 상태로 둔다. |
| 토스 성공 후 DB 저장·커밋 실패 | 결과 반영을 롤백하고 별도 트랜잭션으로 `UNKNOWN`을 기록한다. 토스 성공을 DB 롤백으로 되돌렸다고 판단하지 않는다. |

### 결과를 모르는 요청의 복구

클라이언트는 같은 본문과 멱등키로 원래 승인 또는 취소 요청을 다시 보낸다.

승인은 먼저 토스의 `GET /v1/payments/{paymentKey}`로 실제 상태를 조회한다. 이미 `DONE`이면 응답을 확인해 우리 DB에 반영한다. 아직 승인 가능한 상태라면 재전송 허용 기간 안에서 같은 PG 멱등키로 승인을 요청한다. 승인되지 않은 종료 상태를 확인하면 그에 맞게 실패를 반영한다.

취소는 처음 저장한 금액·사유·PG 멱등키로 같은 요청을 다시 보낸다. 응답의 취소 거래, 누적 금액과 잔액이 예상과 일치하는지 확인한 뒤 반영한다. 새 키로 별도의 취소를 시작하는 방식으로 복구하지 않는다.


# 5주차 미션

## Docker
docker를 학습하면서 들었던 질문들을 정리했다.

## 1. 우리 프로젝트에는 어떤 이미지가 필요한가?

Spring Boot 앱과 MySQL을 모두 컨테이너로 실행한다면 기본적으로 이미지 두 종류가 필요하다.

| 이미지 | 포함하는 것 | 준비 방법 |
| --- | --- | --- |
| 우리 앱 이미지 | Java 실행 환경과 Spring Boot 실행용 JAR | Dockerfile을 작성해 직접 빌드 |
| MySQL 이미지 | MySQL 서버 프로그램과 실행에 필요한 파일 | MySQL 공식 이미지를 다운로드 |


```text
우리 앱 이미지 → Spring Boot 컨테이너
                         │
                         │ DB 연결
                         ▼
MySQL 이미지   → MySQL 컨테이너
                         │
                         ▼
                    DB 데이터 볼륨
```

## 2. 이미지 하나는 컨테이너 하나에만 대응하는가?

이미지 하나로 여러 컨테이너를 만들 수 있다.

- 이미지: 실행에 필요한 파일과 의존성을 담은 패키지
- 컨테이너: 이미지를 바탕으로 생성한 실행 인스턴스

```text
Spring Boot 앱 이미지 하나
    ├── 앱 컨테이너 A
    ├── 앱 컨테이너 B
    └── 앱 컨테이너 C
```

같은 이미지로 만들어도 각 컨테이너는 별도의 실행 상태를 가진다. 이미지가 저장돼 있어도 컨테이너를 아직 만들지 않았을 수 있고, 생성한 컨테이너가 중지된 상태일 수도 있다.

예를 들어 동일한 앱 이미지로 컨테이너를 여러 개 실행하고, 앞단에서 요청을 나눠 전달하는 구성을 만들 수 있다. 우리 프로젝트는 먼저 앱 컨테이너 하나와 DB 컨테이너 하나로 시작하면 된다.

## 3. 한 컨테이너에서 여러 이미지를 실행할 수 있는가?

컨테이너 하나는 하나의 이미지를 바탕으로 생성한다. 한 컨테이너 안에 여러 프로그램을 포함해 실행하는 것은 가능하다.

```text
Spring Boot와 MySQL을 함께 포함한 이미지 하나
                    │
                    ▼
             컨테이너 하나
             ├── Spring Boot 프로세스
             └── MySQL 프로세스
```

위 구성은 하나의 이미지에 들어 있는 여러 프로그램을 실행한 경우다. 서로 다른 이미지 두 개를 하나의 컨테이너에서 각각 실행하는 구조는 아니다.

Compose는 이렇게 분리한 서비스들의 실행과 연결을 하나의 YAML 파일로 관리하는 도구다.

## 4. Docker를 사용하지 않을 때와 사용할 때는 무엇이 달라지는가?

### 4.1. 현재 로컬 설정이 가정하는 실행 구조

현재 [application.yaml](src/main/resources/application.yaml)은 `localhost:3306`의 `cgv` 데이터베이스에 접속하도록 설정돼 있다. 아래 그림은 이 설정을 기준으로 설명한 구조이다.

```text
내 컴퓨터
├── Java 실행 환경
│     └── Spring Boot 앱
│              │
│              │ localhost:3306으로 접속
│              ▼
└── 별도로 실행한 MySQL 서버
       └── cgv 데이터베이스
```

IntelliJ나 Gradle로 Spring Boot를 실행하면 Java 프로세스가 생성된다. MySQL은 별도로 실행돼 있어야 하며, 앱이 DB 계정으로 접속해 SQL을 보낸다.

### 4.2. 앱과 DB를 모두 Docker로 실행하는 구조

```text
내 컴퓨터 또는 EC2
└── Docker가 관리하는 실행 환경
      ├── app 컨테이너
      │     ├── Java 실행 환경
      │     └── Spring Boot 앱
      │              │
      │              │ db:3306으로 접속
      │              ▼
      └── db 컨테이너
            └── MySQL 서버
                   │
                   ▼
              DB 데이터 볼륨
```

| 항목 | 로컬에서 직접 실행 | Docker로 실행 |
| --- | --- | --- |
| 앱의 Java 실행 환경 | 컴퓨터에 준비한 Java 사용 | 앱 이미지에 포함된 Java 사용 |
| MySQL 실행 환경 | 별도로 설치·준비한 MySQL 사용 | MySQL 이미지로 컨테이너 생성 |
| 실행 관리 | 앱과 DB를 각각 실행 | Compose로 서비스들을 함께 관리 가능 |
| 앱에서 DB에 접속할 주소 | 현재 설정은 `localhost:3306` | 같은 Compose 네트워크에서는 `db:3306`처럼 서비스 이름 사용 |
| DB 데이터 | 기존 MySQL의 데이터 저장 위치에 보관 | 볼륨을 연결해 컨테이너 교체와 별도로 보존 |

컨테이너 안의 `localhost`는 해당 컨테이너 자신이다. 앱 컨테이너가 DB 컨테이너에 접속할 때는 같은 네트워크에 있는 DB 서비스 이름을 사용한다. 위 예시에서는 Compose 서비스 이름을 `db`로 정했다고 가정했다.

외부에서 앱에 접근하려면 포트 매핑도 설정한다. 예를 들어 `8080:8080`은 호스트의 8080번 포트로 들어온 요청을 컨테이너의 8080번 포트에 연결한다. 앱과 DB 사이의 내부 통신을 위해 DB 포트를 외부에 공개할 필요는 없다.

서비스 이름과 포트의 관계는 [Compose 네트워크 문서](https://docs.docker.com/compose/how-tos/networking/)를 참고한다. 볼륨은 컨테이너와 별도로 데이터를 보존하는 저장소이며, 기존 로컬 DB의 데이터를 자동으로 옮기거나 백업하는 기능은 아니다. 자세한 내용은 [Docker 볼륨 문서](https://docs.docker.com/engine/storage/volumes/)에서 확인할 수 있다.

## 5. 현재 프로젝트는 설정값을 어떻게 관리하는가?

### 5.1. Spring Boot가 `.env`를 설정 파일로 읽는다

현재 프로젝트 루트에 `.env` 파일이 있고, `application.yaml`에 다음 설정이 있다.

```yaml
spring:
  config:
    import: "optional:file:./.env[.properties]"

  datasource:
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}

jwt:
  secret: ${JWT_SECRET}
```

| 설정 | 의미 |
| --- | --- |
| `file:./.env` | 앱을 실행한 작업 폴더 기준으로 `.env` 파일을 찾음 |
| `[.properties]` | 파일 내용을 `KEY=value` 형태의 Spring 설정으로 해석 |
| `${DB_USERNAME}` | Spring이 읽어온 설정 중 해당 이름의 값을 사용 |
| `optional:` | 파일이 없어도 가져오기 단계는 건너뜀. 필요한 값이 다른 곳에도 없으면 앱 실행은 실패할 수 있음 |

```text
프로젝트 루트에서 앱 실행
        ↓
Spring Boot가 .env를 설정 파일로 읽음
        ↓
${DB_USERNAME}, ${JWT_SECRET} 등에 값 연결
        ↓
DB 접속과 JWT·결제 연동 설정 등에 사용
```


현재 파일에 있는 설정 이름:

| 설정 이름 | 용도 |
| --- | --- |
| `DB_USERNAME`, `DB_PASSWORD` | DB에 접속할 계정 정보 |
| `JWT_SECRET` | JWT 서명에 사용할 비밀값 |
| `JWT_ACCESS_EXPIRATION`, `JWT_REFRESH_EXPIRATION` | 토큰 유효 기간 |
| `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY` | 토스 결제 연동 설정 |


## 6. Compose는 `.env`를 어디서 찾고 어떻게 전달하는가?

### 6.1. 파일을 읽는 단계와 컨테이너에 전달하는 단계

프로젝트를 다음처럼 배치하고 해당 폴더에서 명령을 실행하는 기본 구성을 가정한다.

```text
spring-cgv-24th/
├── .env
├── compose.yaml
└── src/
```

```powershell
docker compose up -d
```

이 구조에서는 Compose가 기본 규칙에 따라 같은 프로젝트 폴더의 `.env`를 읽는다. Compose의 `${변수명}`을 채울 값으로 사용할 수 있다. 위치를 명시하고 싶으면 `--env-file` 옵션을 사용한다.

중요한 점은 `.env` 파일을 읽는 것만으로 모든 값이 컨테이너에 자동 전달되지는 않는다는 것이다. 서비스의 `environment`나 `env_file` 설정으로 전달을 지정해야 한다.

### 6.2. `environment`로 필요한 값만 지정하기

Compose 예시:
```yaml
services:
  app:
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://db:3306/cgv
      DB_USERNAME: ${DB_USERNAME}
      DB_PASSWORD: ${DB_PASSWORD}
      JWT_SECRET: ${JWT_SECRET}
      JWT_ACCESS_EXPIRATION: ${JWT_ACCESS_EXPIRATION}
      JWT_REFRESH_EXPIRATION: ${JWT_REFRESH_EXPIRATION}
      TOSS_CLIENT_KEY: ${TOSS_CLIENT_KEY}
      TOSS_SECRET_KEY: ${TOSS_SECRET_KEY}

  db:
    environment:
      MYSQL_DATABASE: cgv
      MYSQL_USER: ${DB_USERNAME}
      MYSQL_PASSWORD: ${DB_PASSWORD}
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD}
```

이 구성에서는 다음 순서로 값을 사용한다.

```text
호스트의 .env
        ↓
Compose가 ${DB_USERNAME} 등을 실제 값으로 치환
        ↓
각 서비스의 environment 설정에 따라 전달
        ├── app 컨테이너의 DB_USERNAME
        └── db 컨테이너의 MYSQL_USER
        ↓
각 프로그램이 자기 컨테이너의 환경변수를 읽음
```

Compose가 실행 설정을 해석하는 것이므로 `compose.yaml` 파일 자체의 내용이 바뀌는 것은 아니다.

| 위치 | 처리하는 프로그램 | 역할 |
| --- | --- | --- |
| Compose의 `${DB_PASSWORD}` | Docker Compose | 호스트의 `.env` 등에서 값을 찾아 실행 설정에 대입 |
| 서비스의 `environment` | Compose와 Docker | 지정한 이름과 값으로 컨테이너 환경변수 설정 |
| `application.yaml`의 `${DB_PASSWORD}` | Spring Boot | 컨테이너에 전달된 환경변수 등에서 값을 찾아 앱 설정에 사용 |

`SPRING_DATASOURCE_URL`은 Spring의 `spring.datasource.url`에 대응한다. 이를 전달하면 현재 YAML의 `localhost` 주소를 Docker 실행 시 `db` 주소로 덮어쓸 수 있다. 실제 연결 옵션은 사용하는 DB 환경에 맞춰 지정한다.

### 6.3. `--env-file`과 `env_file`의 차이

이름이 비슷하지만 역할이 다르다.

| 방법 | 목적 | 상대 경로 기준 |
| --- | --- | --- |
| 기본 `.env` 읽기 | Compose의 `${변수명}`을 채울 값 준비 | 위 기본 예시에서는 프로젝트 루트 |
| 명령행의 `--env-file` | Compose가 변수 치환에 사용할 파일을 명시 | 명령어를 실행한 작업 폴더 |
| 서비스의 `env_file` | 파일 안의 변수들을 해당 컨테이너의 환경변수로 전달 | Compose 파일 위치 |


파일의 변수들을 해당 서비스에 전달하려면 다음처럼 `env_file`을 지정할 수 있다.

```yaml
services:
  app:
    env_file:
      - ./config/app.env
```

`app.env`에 있는 `DB_USERNAME=...`, `JWT_SECRET=...` 등을 같은 이름의 컨테이너 환경변수로 전달한다.

## 7. EC2에서는 `.env`와 `compose.yaml`을 함께 빌드하는가?

기본 구성에서는 두 파일을 EC2의 같은 폴더에 준비한다. 두 파일은 컨테이너를 실행할 때 읽는 설정 파일이며, 앱 이미지와 함께 빌드하는 대상은 아니다.

```text
EC2
├── /home/ubuntu/cgv/
│     ├── compose.yaml
│     └── .env              ← EC2에서 사용할 설정값
│
└── Docker
      ├── Spring Boot 컨테이너
      └── MySQL 컨테이너
```

빌드와 실행을 다음처럼 나눌 수 있다.

```text
내 컴퓨터 또는 GitHub Actions
  소스 코드
     ↓
  실행용 JAR 빌드
     ↓
  앱 이미지 빌드
     ↓
  이미지 저장소에 업로드

EC2
  이미지 저장소에서 이미지 다운로드
             +
  EC2의 compose.yaml과 .env 준비
             ↓
  Compose 실행
             ↓
  설정값을 전달하면서 컨테이너 생성·실행
```

| 대상 | EC2에서 준비하는 방법 |
| --- | --- |
| 앱 이미지 | Docker Hub나 GHCR 같은 이미지 저장소에서 다운로드 |
| `compose.yaml` | Git에서 가져오거나 파일 복사 |
| `.env` | EC2에서 직접 작성하거나 배포 과정에서 비밀값을 전달해 준비 |

실행에 필요한 파일과 이미지가 준비됐다면, EC2에 SSH로 접속한 셸에서 다음처럼 실행할 수 있다.

```bash
cd /home/ubuntu/cgv
docker compose up -d
```

EC2에서 실행되는 Compose가 EC2에 있는 `.env`를 읽는다. 로컬 컴퓨터에만 있는 `.env`가 자동으로 EC2로 전달되는 것은 아니다. 현재 `.env`는 Git에서 제외돼 있으므로 저장소를 내려받는 것과 별도로 준비해야 한다.

### 이미지에 비밀값을 포함하지 않기

앱 이미지에는 앱과 실행 환경을 넣고, 환경별 비밀값은 실행할 때 외부에서 전달하도록 구성한다. 그러면 동일한 이미지를 로컬과 EC2에서 사용하면서 DB 주소나 API 키를 다르게 설정할 수 있다.

`.gitignore`와 `.dockerignore`는 역할이 다르다.

| 파일 | 역할 |
| --- | --- |
| `.gitignore` | Git에서 새 파일을 추적하지 않도록 제외 |
| `.dockerignore` | Docker 빌드 컨텍스트에서 파일을 제외 |

`.env`가 Git에서 제외돼 있어도 Docker 빌드에서 자동으로 제외되지는 않는다. Docker를 적용할 때 `.dockerignore`에도 `.env`를 추가하고 이미지에 복사하지 않도록 구성한다.



## 8. EC2 · Nginx · RDS를 이용한 수동 배포

### 8.1. 실제 배포 구조와 각 구성 요소의 역할

```text
사용자
  │ HTTP 요청
  ▼
EC2의 Nginx :80
  │ http://127.0.0.1:8080으로 전달
  ▼
EC2의 Spring Boot 컨테이너 :8080
  │ RDS 엔드포인트와 DB 계정으로 접속
  ▼
RDS MySQL :3306
```

| 구성 요소 | 역할 |
| --- | --- |
| EC2 | Nginx와 Docker를 실행하는 컴퓨터 |
| Nginx | 외부 요청을 받아 Spring Boot로 전달하는 리버스 프록시 |
| Docker | 앱 이미지로 컨테이너를 생성하고 실행 |
| Spring Boot | API 요청 처리와 비즈니스 로직 수행 |
| RDS MySQL | AWS가 준비하고 운영하는 MySQL 서버. 앱 데이터 저장 |

EC2와 RDS의 보안 그룹 연동은 DB 접근을 허용하는 네트워크 설정이다.
실제 접속에는 RDS 엔드포인트, 포트, DB 계정과 사용할 데이터베이스도 필요하다.

### 8.2. Docker 파일


**Dockerfile**

```dockerfile
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

COPY build/libs/*-SNAPSHOT.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
```

- `FROM`: Java 21 실행 환경을 기반으로 앱 이미지를 만든다.
- `WORKDIR`: 컨테이너 내부의 작업 폴더를 `/app`으로 지정한다.
- `COPY`: 미리 빌드한 실행용 JAR을 이미지에 넣는다.
- `EXPOSE`: 앱이 사용하는 포트를 명시한다.
- `ENTRYPOINT`: 컨테이너가 시작될 때 JAR을 실행한다.

이 Dockerfile은 JAR을 직접 빌드하지 않는다. 이미지 빌드 전에 Gradle로 `build/libs`에 실행용 JAR을 만들어야 한다.

**.dockerignore**

```gitignore
.git
.env
.env.*
.idea
.gradle
```

비밀값과 개발 도구 관련 파일을 빌드 컨텍스트에서 제외한다. 현재 Dockerfile은 `build/libs`의 JAR을 복사하므로 `build/` 전체를 제외하면 필요한 JAR까지 전달되지 않는다.

**compose.yaml**

```yaml
services:
  app:
    image: ghcr.io/taiho0303-blip/spring-cgv-24th:${IMAGE_TAG:-manual}
    ports:
      - "127.0.0.1:8080:8080"
    env_file:
      - .env
    restart: unless-stopped
```

| 설정 | 의미 |
| --- | --- |
| `image` | GHCR에서 가져올 우리 앱 이미지 주소 |
| `${IMAGE_TAG:-manual}` | `IMAGE_TAG`가 없거나 비어 있으면 `manual` 태그 사용 |
| `127.0.0.1:8080:8080` | EC2의 루프백 주소 8080번 포트를 앱 컨테이너의 8080번 포트에 연결 |
| `env_file: .env` | Compose 파일 위치를 기준으로 `.env`를 읽어 앱 컨테이너에 환경변수로 전달 |
| `restart: unless-stopped` | 수동으로 중지한 경우 등을 제외하고 재시작 정책 적용 |

Nginx는 EC2 호스트에 설치돼 있으므로 `127.0.0.1:8080`으로 앱에 접근할 수 있다. 외부 사용자는 Nginx로 접속한다.

### 9.3. 수동 배포 과정의 순서

| 순서 | 작업 위치 | 할 일 | 확인할 항목 |
| --- | --- | --- | --- |
| 1 | AWS · EC2 | EC2와 RDS 준비 및 보안 그룹 연결 | EC2에서 DB 접근 가능 여부 |
| 2 | EC2 | DB 계정으로 RDS 로그인, 사용할 데이터베이스 준비 | 앱이 사용할 `cgv` DB와 계정 권한 |
| 3 | 로컬 | Gradle로 실행용 JAR 생성 | `build/libs`의 실행용 JAR |
| 4 | 로컬 | Dockerfile로 앱 이미지 빌드 | 이미지 생성과 EC2 CPU 아키텍처 일치 여부 |
| 5 | 로컬 · GHCR | 이미지 저장소에 로그인하고 이미지 업로드 | EC2에서 다운로드할 이미지와 태그 |
| 6 | EC2 | Docker·Compose 및 배포 사용자 실행 권한 준비 | `docker ps`, `docker compose version` |
| 7 | EC2 | `compose.yaml` 배치, EC2용 `.env` 준비 | RDS 주소와 DB·JWT·토스 설정 |
| 8 | EC2 | 이미지 다운로드와 앱 컨테이너 실행 | 앱 로그와 내부 API 응답 |
| 9 | EC2 | Nginx가 앱으로 요청을 전달하도록 설정 | Nginx 설정 문법과 프록시 대상 |
| 10 | 로컬 브라우저 등 | EC2 주소로 API 요청 | Nginx를 거친 외부 응답 |

빌드와 실행은 서로 다른 작업이다. JAR과 앱 이미지를 만드는 것은 빌드이고, EC2에서 이미지에 설정값을 전달해 컨테이너를 시작하는 것은 실행이다.

### 9.4. 수동 배포 주요 명령어

```powershell
.\gradlew.bat clean bootJar

docker build -t ghcr.io/taiho0303-blip/spring-cgv-24th:manual .

docker login ghcr.io -u taiho0303-blip
docker push ghcr.io/taiho0303-blip/spring-cgv-24th:manual
```

이미지는 EC2의 CPU 아키텍처에 맞게 빌드해야 한다.
GHCR의 비공개 이미지에 접근하려면 인증도 필요하다.

EC2에서는 배포 폴더에 Compose 파일과 `.env`를 준비한 뒤 실행한다.

```bash
cd ~/cgv

docker login ghcr.io -u taiho0303-blip
docker compose pull app
docker compose up -d app

docker compose ps
docker compose logs --tail=100 app
curl -f http://127.0.0.1:8080/api/movies
```

내부 API가 응답한 다음 Nginx를 통해 외부에서 접근하는 흐름을 확인한다. 아래는 기존 Nginx `server` 블록 안에 둘 수 있는 프록시 설정 예시다.

```nginx
location / {
    proxy_pass http://127.0.0.1:8080;

    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
}
```

```bash
sudo nginx -t
# 문법 검사가 성공한 경우 설정 반영
sudo systemctl reload nginx
```

### 8.5. EC2의 `.env`에서 달라지는 부분

로컬 DB 접속 주소 대신 RDS 엔드포인트를 전달한다.

```dotenv
SPRING_DATASOURCE_URL=jdbc:mysql://RDS_ENDPOINT:3306/cgv
DB_USERNAME=DB_USER
DB_PASSWORD=DB_PASSWORD_VALUE
JWT_SECRET=BASE64_JWT_SECRET_VALUE
JWT_ACCESS_EXPIRATION=30m
JWT_REFRESH_EXPIRATION=7d
TOSS_CLIENT_KEY=TOSS_CLIENT_KEY_VALUE
TOSS_SECRET_KEY=TOSS_SECRET_KEY_VALUE
```


현재 Compose의 `env_file`이 이 파일을 읽어 컨테이너의 운영체제 환경변수로 전달한다. Spring Boot는 전달받은 `SPRING_DATASOURCE_URL`로 YAML에 지정된 로컬 접속 주소를 덮어쓴다.

## 9. 수동 배포를 준비하며 추가로 정리한 질문

### 9.1. RDS를 사용해도 MySQL 이미지를 실행해야 하는가?

RDS는 AWS가 준비하고 운영하는 DB 서버다. 앱은 RDS 엔드포인트에 MySQL 프로토콜로 접속한다. 현재 배포에서는 EC2에 MySQL 컨테이너를 추가하지 않는다.

| 구성 | EC2에서 실행할 컨테이너 | DB 위치 |
| --- | --- | --- |
| 앱과 DB를 모두 Docker로 운영 | 앱, MySQL | EC2의 MySQL 컨테이너 |
| 현재의 RDS 사용 구성 | 앱 | RDS의 MySQL 서버 |


### 9.2. 왜 로컬과 EC2 양쪽에 `compose.yaml`이 있는가?

로컬에서 작성한 배포 설정 원본을 EC2에 전달해 실행하는 것이다. 두 곳에서 다른 설정을 각각 수동 작성한다는 의미는 아니다.

```text
로컬의 compose.yaml 작성
          ↓
Git으로 변경 이력 관리
          ↓
배포 시 EC2에 파일 전달
          ↓
EC2의 Docker Compose가 읽어서 컨테이너 실행
```

| 위치 | 역할 |
| --- | --- |
| 로컬 프로젝트 | 배포 설정 작성과 버전 관리 |
| EC2 배포 폴더 | 전달받은 설정으로 실제 컨테이너 실행 |

로컬에서 Compose로 앱을 실행하지 않더라도 파일을 프로젝트에 보관해 서버 배포 설정을 관리할 수 있다. EC2에서 명령을 실행할 때는 EC2에 있는 파일을 읽으므로 그곳에도 배포된 사본이 필요하다.

### 9.3. 새 이미지를 올리면 EC2의 Compose 파일도 바뀌는가?

Docker 이미지와 Compose 파일은 별도의 배포 대상이다. 이미지를 업로드하는 것만으로 EC2의 Compose 파일은 갱신되지 않는다.

| 변경 내용 | 배포할 내용 |
| --- | --- |
| 앱 코드 변경 | 새 앱 이미지 다운로드와 컨테이너 교체 |
| Compose의 포트·실행 설정 변경 | 새 `compose.yaml` 전달 후 컨테이너에 적용 |
| DB 비밀번호 등 실행 설정 변경 | EC2의 설정값 갱신 후 컨테이너에 다시 전달 |

최초에는 파일을 직접 복사할 수 있고, CD를 구성할 때 SCP나 다른 파일 전달 과정으로 Compose 파일의 갱신까지 자동화할 수 있다.

### 9.4. CI는 무엇이고 CD는 무엇인가?

| 구분 | 의미 | 우리 프로젝트에서 할 작업 |
| --- | --- | --- |
| CI | 지속적 통합. 코드 변경을 자동으로 검증 | Java 21 준비, 테스트, 빌드 |
| CD | 여기서는 지속적 배포. 검증된 버전을 서버에 반영 | 이미지 업로드, EC2 접속, 앱 교체, API 확인 |


## 10. GitHub Actions로 CI/CD 구성하기

### 10.1. 수동 배포 과정을 자동화하는 흐름

CI는 변경한 코드의 테스트와 빌드를 자동으로 수행하는 과정이다. CD는 지속적 전달 또는 지속적 배포를 의미한다.

```text
taiho0303-blip 브랜치에 push
              ↓
GitHub Actions: test-and-build (CI)
  Java 21 준비 → Java 테스트와 JAR 빌드 → JAR 보관
              ↓ CI 성공 시
GitHub Actions: deploy (CD)
  JAR 다운로드 → Docker 이미지 빌드 → GHCR 업로드
              ↓ SSH 접속
EC2 /home/ubuntu/cgv
  새 이미지 다운로드 → .env의 IMAGE_TAG 갱신
              ↓
  app 컨테이너 교체 → 내부 API 응답 확인
```

GitHub Actions의 Runner는 워크플로의 작업을 실행하는 컴퓨터다. Docker 이미지 빌드와 업로드는 GitHub에서 제공하는 Runner에서 실행하고, SSH 액션의 `script`에 작성한 명령은 EC2에서 실행한다.

### 10.2. CI와 CD를 하나의 워크플로에서 관리하기

현재 설정 파일은 `.github/workflows/ci-cd.yaml`이고, GitHub Actions에 표시되는 이름은 `CI-CD`다. 하나의 파일에 `test-and-build`와 `deploy` 두 작업을 정의했다.

| 실행 계기 | test-and-build | deploy |
| --- | --- | --- |
| `pull_request` 이벤트 | 테스트와 빌드 실행 | 실행하지 않음 |
| `taiho0303-blip` 브랜치에 push | 테스트와 빌드, JAR 보관 | CI 성공 후 배포 |
| 다른 브랜치에 push만 한 경우 | 이 push 설정으로는 실행되지 않음 | 실행하지 않음 |

배포 작업의 핵심 조건은 다음과 같다.

```yaml
deploy:
  needs: test-and-build
  if: github.event_name == 'push' && github.ref == 'refs/heads/taiho0303-blip'
  runs-on: ubuntu-latest
  timeout-minutes: 15
```

- `needs`: 같은 워크플로의 `test-and-build`가 성공해야 배포 작업을 진행한다.
- `if`: 지정한 브랜치의 push 이벤트에서만 배포한다.
- `runs-on`: GitHub가 제공하는 Ubuntu Runner에서 작업을 실행한다.
- `timeout-minutes`: 배포 작업 전체의 실행 시간 제한을 15분으로 설정한다.

`concurrency.group: cgv-production`은 같은 그룹의 배포 작업이 동시에 실행되지 않도록 한다. `cancel-in-progress: false`이므로 새 배포 요청 때문에 이미 실행 중인 배포를 취소하지 않는다.

### 10.3. CD: Docker 이미지 빌드와 GHCR 업로드

배포 작업의 `IMAGE_TAG`에는 `${{ github.sha }}`를 설정했다. 워크플로가 대상으로 하는 커밋의 SHA를 이미지 태그로 사용하므로 어떤 코드 버전을 배포하는지 구분할 수 있다.

```yaml
- name: Docker 이미지 빌드 및 GHCR 업로드
  env:
    GHCR_TOKEN: ${{ secrets.GITHUB_TOKEN }}
  run: |
    set -euo pipefail

    IMAGE="ghcr.io/taiho0303-blip/spring-cgv-24th:${IMAGE_TAG}"

    printf '%s' "$GHCR_TOKEN" |
      docker login ghcr.io \
        -u "$GITHUB_ACTOR" --password-stdin

    docker build -t "$IMAGE" .
    docker push "$IMAGE"
```

| 코드 | 의미 |
| --- | --- |
| `set -euo pipefail` | 처리하지 않은 명령 실패, 미정의 변수 사용, 파이프라인 내부 실패를 작업 실패로 처리 |
| `IMAGE=...` | GHCR 주소, 이미지 이름, 커밋 SHA 태그를 하나의 변수에 저장 |
| `GHCR_TOKEN` | GitHub가 작업용으로 제공한 `GITHUB_TOKEN`을 셸에서 사용할 변수 이름 |
| `GITHUB_ACTOR` | 워크플로를 실행시킨 GitHub 사용자 이름 |
| `--password-stdin` | 토큰을 명령행 인자 대신 표준 입력으로 전달해 로그인 |
| `docker build -t "$IMAGE" .` | 현재 폴더를 빌드 컨텍스트로 사용해 Dockerfile로 이미지 생성 |
| `docker push "$IMAGE"` | 생성한 이미지를 GHCR에 업로드 |

`GITHUB_TOKEN`은 GitHub Actions가 제공하므로 같은 이름의 Secret을 직접 만들 필요가 없다. 배포 job에는 `contents: read`, `packages: write` 권한을 부여했다. 로컬에서 수동으로 업로드한 기존 GHCR 패키지라면 패키지 설정의 `Manage Actions access`에서 이 저장소에 쓰기 권한이 있는지도 확인해야 한다.

이 단계가 끝나면 새 이미지가 GHCR에 저장된다. EC2에서 실행 중인 앱은 다음 SSH 배포 단계에서 교체한다.

### 10.5. SSH 접속에 사용하는 Secrets와 인증의 구분

GitHub 저장소의 `Settings → Secrets and variables → Actions`에 다음 이름으로 값을 등록한다. 실제 개인키와 비밀번호는 보고서나 저장소에 기록하지 않는다.

| Secret 이름 | 넣는 값 | 역할 |
| --- | --- | --- |
| `EC2_HOST` | EC2의 공인 IP 또는 접속할 호스트 이름 | 배포 대상 서버 지정 |
| `EC2_USER` | 현재 서버는 `ubuntu` | SSH 로그인 사용자 지정 |
| `EC2_SSH_KEY` | `.pem` 개인키 파일의 전체 내용 | EC2 사용자 인증 |
| `EC2_HOST_FINGERPRINT` | 서버 호스트 키의 `SHA256:...` 지문 | 접속한 서버의 신원 확인 |

개인키는 원본의 시작·끝 줄과 줄바꿈을 포함해 등록한다. 호스트 키 지문은 개인키 내용과 다른 값이며, 서버에서 다음 명령으로 확인할 수 있다.

```bash
sudo ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub
```

SSH 액션의 `fingerprint`에는 출력 중 `SHA256:...` 부분을 사용한다. `envs: IMAGE_TAG`는 Runner의 이미지 태그 값을 원격 명령에서 사용할 수 있도록 전달하고, `command_timeout: 10m`은 원격 명령의 실행 시간을 제한한다.

인증은 다음 세 경로에서 각각 필요하다.

| 접속 경로 | 현재 사용하는 인증 |
| --- | --- |
| GitHub Runner → GHCR 업로드 | 작업용 `GITHUB_TOKEN` |
| GitHub Runner → EC2 SSH 접속 | `EC2_SSH_KEY` |
| EC2 → GHCR 이미지 다운로드 | EC2에서 `sudo docker login ghcr.io`로 저장한 인증 정보 |

Runner에서 GHCR에 로그인해도 EC2에 로그인 정보가 전달되지는 않는다. 현재 EC2에서는 Docker 명령에 `sudo`를 사용하므로, 비공개 이미지 다운로드를 위한 로그인도 `sudo docker login ghcr.io -u taiho0303-blip`로 준비한다. 이때 입력하는 비밀번호는 GitHub 로그인 비밀번호가 아니라 패키지 읽기 권한이 있는 PAT(classic)이다.


# 6주차 미션 정리
## 1. 용어 정리

모니터링 시스템을 구축하기 전 헷갈렸던 용어를 먼저 정리하였다.

| 용어 | 정의 | CGV에서의 예시 |
| --- | --- | --- |
| **메트릭(Metric)** | 시스템의 상태나 동작을 **숫자로 측정한 데이터** | 요청 24건, 평균 처리 시간 27.6ms, 메모리 사용량 200MB |
| **Actuator** | Spring Boot 앱에 추가하는 **운영·관리 기능**. 앱 상태와 메트릭을 HTTP 주소로 확인할 수 있게 해줌 | `/actuator/health`에서 앱 상태 확인, `/actuator/prometheus`에서 메트릭 제공 |
| **Prometheus** | 앱에서 메트릭을 **주기적으로 수집하고, 시간에 따라 저장·조회하는 모니터링 시스템** | CGV의 메트릭을 15초마다 가져와서 요청 수와 응답 시간이 어떻게 변했는지 저장 |
| **Grafana** | 저장된 데이터를 조회해서 **그래프와 대시보드로 보여주는 도구** | Prometheus에 저장된 데이터로 요청 수·오류율·응답 시간 그래프 표시 |

cgv에 대입해보면:

```
CGV에서 요청 24건이 처리됨
    ↓
메트릭: COUNT = 24라는 측정 데이터가 만들어짐
    ↓
Actuator: 이 데이터를 HTTP 주소로 제공함
    ↓
Prometheus: 주기적으로 읽어서 시간별로 저장함
    ↓
Grafana: 저장된 데이터를 조회해서 그래프로 보여줌
```

### 제공하는 곳

| 대상 | 누가 제공하나? | 우리 프로젝트에서는 어떻게 사용하나? |
| --- | --- | --- |
| **Actuator** | Spring Boot 프로젝트 | Gradle 의존성으로 추가해서 **CGV 앱 내부에서 실행** |
| **Prometheus** | Prometheus 오픈소스 프로젝트 | `prom/prometheus` 이미지를 받아 **별도 컨테이너로 실행** |
| **Grafana** | Grafana Labs와 오픈소스 기여자들 | `grafana/grafana` 이미지를 받아 **별도 컨테이너로 실행** |
| **메트릭** | 앱이나 시스템을 측정해서 생성되는 데이터 | 요청 수·응답 시간 등의 숫자. CGV에서는 주로 **Micrometer가 측정** |

```
CGV 앱 — IDE에서 실행
├─ 우리가 작성한 Controller, Service 등
├─ Micrometer: 숫자 측정
└─ Actuator: 숫자를 조회할 HTTP 주소 제공

Prometheus 컨테이너 — Docker로 실행
└─ CGV에서 숫자를 수집하고 저장

Grafana 컨테이너 — Docker로 실행
└─ Prometheus의 숫자를 조회해서 그래프로 표시
```

## 2. Prometheus와 Grafana를 Docker Desktop으로 실행

Actuator로 숫자를 꺼낸다는 건, CGV 앱이 측정한 요청 수·메모리 사용량 등을 HTTP 주소로 조회할 수 있게 만드는 것이다.
그 주소를 Prometheus가 주기적으로 읽어 저장하고, Grafana가 그래프로 보여준다.

### 로컬에서 실행하고 Prometheus와 Grafana만 Docker Desktop으로 실행하는 방식

```
로컬 컴퓨터
├─ CGV
│   ├─ 8080번: 영화 조회·예매 등 기존 API
│   └─ 9091번: Actuator 메트릭 조회
│
└─ Docker Desktop
├─ Prometheus :9090 → CGV의 9091번에서 메트릭 수집
└─ Grafana    :3000 → Prometheus의 데이터를 그래프로 표시
```

### 1. CGV에 모니터링 라이브러리 추가
build.gradle의 `dependencies` 안에 두 줄을 추가한다.

```
implementation 'org.springframework.boot:spring-boot-starter-actuator'
runtimeOnly 'io.micrometer:micrometer-registry-prometheus'
```

역할:

| 라이브러리 | 역할 |
| --- | --- |
| Actuator | 앱의 상태와 메트릭을 조회할 HTTP 창구 제공 |
| Prometheus Registry | 메트릭을 Prometheus가 읽을 형식으로 제공 |

### 2. 어떤 메트릭 조회 주소를 열지 설정

application.yaml의 맨 아래에 추가한다.

```
management:
  server:
    port: 9091

  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus

  metrics:
    tags:
      application: ${spring.application.name}

    distribution:
      percentiles-histogram:
        http.server.requests: true
```

각 설정의 의미:

| 설정 | 의미 |
| --- | --- |
| `server.port: 9091` | Actuator를 기존 API와 다른 포트로 실행 |
| `health` | 앱 상태 확인 |
| `metrics` | 사람이 메트릭 목록과 값을 확인 |
| `prometheus` | Prometheus가 읽을 형식으로 메트릭 제공 |
| `application` 태그 | 메트릭에 앱 이름 `cgv` 표시 |
| `percentiles-histogram` | 나중에 p95 응답 시간을 계산할 데이터 제공 |

### 3. Spring Security에서 메트릭 조회 허용
현재 CGV는 별도로 허용하지 않은 요청에 인증을 요구하므로 Actuator 설정만 추가하면 401이 나올 수 있다.

SecurityConfig.java의 기존 `.authorizeHttpRequests(auth -> auth` 바로 다음에 아래 규칙을 넣어야 한다.

```
.requestMatchers(
        HttpMethod.GET,
        "/actuator/health",
        "/actuator/metrics",
        "/actuator/metrics/**",
        "/actuator/prometheus"
).permitAll()
```
이 설정은 해당 GET 요청을 인증 없이 읽도록 허용하는 것이다.

### 4. CGV에서 숫자를 직접 확인하기
브라우저에서 아래 순서로 확인

| 주소 | 기대하는 결과 |
| --- | --- |
| 앱 상태 | 정상이라면 `{"status":"UP"}` |
| 메트릭 목록 | `jvm.memory.used` 같은 이름 목록 |
| 메모리 사용량 | 메모리 측정값 |
| Prometheus용 메트릭 | 숫자가 포함된 긴 텍스트 |

이제 영화 조회 API를 몇 번 호출한 다음, 아래 주소에 들어가보면 요청 횟수와 처리 시간 정보가 나온다.

```
http://localhost:9091/actuator/metrics/http.server.requests
```

/actuator/prometheus 에서는 같은 정보가
```
http_server_requests_seconds_count{...,uri="/api/movies",...} 10
http_server_requests_seconds_sum{...,uri="/api/movies",...} 0.35
```

같이 보인다.
- `count`: 해당 조건의 요청이 누적 10번 처리됨
- `sum`: 그 요청들의 처리 시간을 합하면 0.35초

### 5. Prometheus가 그 숫자를 주기적으로 수집하도록 만들기
```
C:\study\CEOS\spring-cgv-24th\
├─ compose.monitoring.yaml
└─ monitoring\
   └─ prometheus.yml
```

먼저 C:\study\CEOS\spring-cgv-24th\monitoring\prometheus.yml에 작성한다.
```
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: cgv
    metrics_path: /actuator/prometheus
    static_configs:
      - targets:
          - host.docker.internal:9091
```

> “15초마다 컴퓨터의 9091번 `/actuator/prometheus`에 요청해서 메트릭을 가져와.”
>
라는 뜻이다.

다음으로 C:\study\CEOS\spring-cgv-24th\compose.monitoring.yaml을 작성한다.

```
name: cgv-monitoring

services:
  prometheus:
    image: prom/prometheus:latest
    ports:
      - "127.0.0.1:9090:9090"
    volumes:
      - ./monitoring/prometheus.yml:/etc/prometheus/prometheus.yml:ro
      - prometheus-data:/prometheus

  grafana:
    image: grafana/grafana:latest
    ports:
      - "127.0.0.1:3000:3000"
    volumes:
      - grafana-data:/var/lib/grafana

volumes:
  prometheus-data:
  grafana-data:
```

Docker Desktop을 켜고 이미지를 다운받는다.
```
docker compose -f compose.monitoring.yaml up -d
```

### 6. 실제 API를 호출하고 수집된 데이터 확인하기
http://localhost:8080/api/movies 를 여러번 호출하고 Prometheus에서 실행한 후
```
sum(
  http_server_requests_seconds_count{
    job="cgv",
    method="GET",
    uri="/api/movies"
  }
)
```
쿼리를 execute하면 영화 조회 API의 누적 요청 수가 보인다.

```
영화 조회 요청
    → CGV가 요청 수·처리 시간 측정
    → Actuator가 메트릭 제공
    → Prometheus가 읽어서 저장
```

### 7. Grafana에 연결하고 그래프 만들기
Connections → Data sources에서 Prometheus를 추가하고 서버 주소를 입력하면

![image.png](img/image.png)

다음처럼 그래프가 나온다.

## 3. Grafana에서 이상 자동 감지와 로그 연결 만들기

지금까지의 과정:
```
메트릭: CGV → Prometheus → Grafana가 조건 검사 → 알림 전송
로그:   CGV → 로그 파일 → Alloy가 수집 → Loki에 저장 → Grafana에서 검색
```

### 1. 메트릭 수집이 끊겼을 때 알림 만들기

Grafana의 Alerting → Alert rules에서 새 Grafana-managed rule을 만든다.

다음 값으로 설정했다.

| 항목 | 설정 |
| --- | --- |
| 이름 | `CGV 메트릭 수집 실패` |
| 데이터 소스 | 기존 Prometheus |
| 쿼리 | `up{job="cgv"}` |
| 쿼리 유형 | Instant |
| 조건 | 값이 **1보다 작을 때** |
| 평가 간격 | 15초 |
| Pending period | 1분 |
| 라벨 | `application=cgv` |

up은 수집에 성공하면 1, 실패하면 0 이다.
여기서 감지하는 것은 메트릭 수집 실패이다.

### 2. 알림을 받을 곳 연결하고 실제로 시험
알림 규칙만 만들면 Grafana 화면에서 상태를 확인할 수 있다.
메시지를 받으려면 Contact point인 알림 수신처가 필요하다.

- discord를 사용하여 알림 수신처를 만들었다.
1. 알림을 받을 Discord 채널의 웹훅 URL 준비
2. Grafana의 `Alerting → Contact points`에서 새 수신처 생성
3. Integration을 `Discord`로 선택하고 웹훅 URL 입력
4. `Test`로 수신 확인 후 저장
5. 앞서 만든 알림 규칙의 Notifications에서 해당 수신처 선택

![contact-point.png](img/contact-point.png)
![discord.png](img/discord.png)

### 3. CGV 로그를 JSON 파일로 남기기
알림을 받고 원인을 찾을 수 있도록 로그를 연결했다.
application.yaml에
```
logging:
  file:
    name: ./logs/cgv.log

  structured:
    format:
      file: logstash
```
을 추가한다.

CGV를 실행하면 다음 파일이 생긴다.
```
{
  "@timestamp": "...",
  "level": "ERROR",
  "message": "Unexpected exception",
  "logger_name": "..."
}
```

### 4. Alloy가 로그 파일을 읽도록 설정

> Alloy는 로그 파일을 읽어서 Loki에 보내는 수집기
>

config.alloy 파일을 생성한다.
```
C:\study\CEOS\spring-cgv-24th\monitoring\config.alloy
```

```
loki.source.file "cgv" {
  targets = [
    {
      __path__    = "/var/log/cgv/cgv.log",
      application = "cgv",
      environment = "local",
    },
  ]

  forward_to = [loki.process.cgv.receiver]
}

loki.process "cgv" {
  stage.json {
    expressions = {
      timestamp = "\"@timestamp\"",
    }
  }

  stage.timestamp {
    source = "timestamp"
    format = "RFC3339Nano"
  }

  forward_to = [loki.write.local.receiver]
}

loki.write "local" {
  endpoint {
    url = "http://loki:3100/loki/api/v1/push"
  }
}
```
- `source.file`: 지정한 파일에서 로그 읽기
- `process`: JSON 안의 실제 발생 시각 사용
- `write`: Loki로 전송

### 5. Compose에 Loki와 Alloy 추가

compose.monitoring.yaml을 다음처럼 확장
```
name: cgv-monitoring

services:
  prometheus:
    image: prom/prometheus:latest
    ports:
      - "127.0.0.1:19090:9090"
    volumes:
      - ./monitoring/prometheus.yml:/etc/prometheus/prometheus.yml:ro
      - prometheus-data:/prometheus

  grafana:
    image: grafana/grafana:latest
    ports:
      - "127.0.0.1:3000:3000"
    volumes:
      - grafana-data:/var/lib/grafana

  loki:
    image: grafana/loki:latest
    command:
      - -config.file=/etc/loki/local-config.yaml
    volumes:
      - loki-data:/loki

  alloy:
    image: grafana/alloy:latest
    command:
      - run
      - --storage.path=/var/lib/alloy/data
      - /etc/alloy/config.alloy
    volumes:
      - ./monitoring/config.alloy:/etc/alloy/config.alloy:ro
      - ./logs:/var/log/cgv:ro
      - alloy-data:/var/lib/alloy/data
    depends_on:
      - loki

volumes:
  prometheus-data:
  grafana-data:
  loki-data:
  alloy-data:
```

여기서 핵심은
```
내 컴퓨터의 ./logs
         ↕ 같은 파일을 공유
Alloy 컨테이너의 /var/log/cgv
```
이 연결이다.

Loki는 이미지에 포함된 로컬 실습용 설정을 사용하고 데이터를 /loki에 보관한다.
Alloy는 어디까지 읽었는지를 자신의 저장 공간에 보관한다.

### 6. Grafana에서 CGV 로그 검색
Grafana의 Connections → Data sources에서 Loki를 추가하고 URL을 입력한다.
```
http://loki:3100
```

연결을 저장한 뒤 Explore에서 Loki를 선택하고 아래 쿼리를 실행한다.
**CGV 로그 전체:**

```
{application="cgv"}
```

**ERROR 로그만:**

```
{application="cgv"} | json | level="ERROR"
```

**특정 메시지가 포함된 로그:**

```
{application="cgv"} |= "Unexpected exception"
```

이 언어는 로그 검색 언어인 LogQL이다.

![loki.png](img/loki.png)

### 7. 알림과 로그를 함께 사용해서 조사
실제 조사 흐름은 이렇게 된다.
```
① 14:05에 API 오류 증가 알림 수신
② Grafana에서 14:00~14:10으로 시간 범위 지정
③ Loki에서 application="cgv"의 ERROR 로그 검색
④ 예외 메시지·스택 트레이스·결제 식별자 등을 확인
```


## 4. 대시보드 만들어보기

### 1. 대시보드를 만든 목적
> CGV의 영화 조회 API에 들어오는 요청량과 서비스 이상 여부를 확인하기 위해 모니터링 환경을 구성했다.
> 우선 인증 없이 반복 호출할 수 있는 GET /api/movies를 대상으로 메트릭 수집과 시각화를 확인했다.
> 메트릭으로 이상을 감지하고 문제가 발생한 시간대와 상세 상황은 Loki에 저장한 로그로 조사하도록 구성했다.

(이후 예매·결제 API로 관측 범위를 확장할 예정)

### 2. 패널의 의미
| 패널 | 확인하려는 질문 | 구성 이유 |
| --- | --- | --- |
| 메트릭 수집 상태 | CGV에서 메트릭을 가져올 수 있는가? | 수집 실패와 요청량 감소를 구분하기 위해 |
| 영화 조회 요청 수/초 | 지금 요청이 얼마나 들어오는가? | 트래픽 증가·감소 시점을 파악하기 위해 |
| 영화 조회 5xx 오류율 | 요청 중 서버 오류가 얼마나 발생하는가? | 요청량이 달라도 실패 비중을 비교하기 위해 |
| 영화 조회 p95 응답 시간 | 일부 사용자가 오래 기다리고 있는가? | 평균에서 가려질 수 있는 느린 요청을 확인하기 위해 |
| CGV 오류 로그 | 해당 시간에 어떤 오류가 발생했는가? | 메트릭에서 발견한 이상을 상세 로그로 조사하기 위해 |


# 7주차 미션 정리


## 1. 성능 실험 환경 준비

### 1.1. 목적과 범위

쿼리 최적화, 인덱스, 캐싱의 효과를 비교하기 위해 기존 서비스와 구분되는 로컬 실험 환경을 구성한다. 우선 최적화를 적용하지 않은 코드에서 기준값을 수집한다.


### 1.2. 실행 구조

| 구성 요소 | 설정 |
| --- | --- |
| Java | 설치된 JDK 21을 스크립트가 선택. 시스템 기본 JAVA_HOME은 변경하지 않음 |
| 앱 프로필 | `perf` |
| API | `http://127.0.0.1:18080` |
| Actuator | `http://127.0.0.1:19091` |
| MySQL | Docker `mysql:8.4`, `127.0.0.1:13306`, DB·사용자 `cgv_perf` |
| Redis | Docker `redis:7.4-alpine`, `127.0.0.1:16379` |
| Compose 프로젝트 | `cgv-perf` |
| MySQL 데이터 저장 | 전용 볼륨 `cgv-perf_mysql-data` |


### 1.3. 더미 데이터

| 테이블 | 목표 건수 | 구성 이유 |
| --- | ---: | --- |
| movie | 500 | 영화 목록 조회의 반복 측정 |
| cinema | 10 | 영화관별 데이터 구분 |
| auditorium | 50 | 영화관당 5개 상영관 |
| screening | 1,000 | 상영관당 20회차. 1번 영화관 조회 시 100회차·서로 다른 영화 100개 |
| users | 1,000 | 사용자별 예매 분산. 로그인 불가한 잠금 계정 |
| reservation | 100,000 | 사용자당 100건, 예매 시각 분산 |

예매 데이터는 조회·인덱스 실험용으로 종료 상태인 `EXPIRED`를 사용한다.
결제·좌석 예매의 전체 업무 흐름을 재현한 데이터는 아니다.
결제·동시성 검증에는 기존 테스트의 별도 fixture를 사용한다.

`seed.sql`은 `cgv_perf` DB와 빈 대상 테이블을 확인하고 삽입한다. 기존 행을 삭제하거나 덮어쓰지 않으며, 데이터가 있으면 재실행을 거부한다.
상영정보의 Hibernate 테이블 기반 ID 시퀀스(`screening_seq`)도 삽입한 ID보다 큰 값으로 조정한다.
나머지 데이터의 AUTO_INCREMENT 값은 MySQL이 명시적으로 삽입한 ID에 맞춰 증가시킨다.

### 1.4. 실행 방법

프로젝트 루트에서 PowerShell로 실행한다.

```powershell
# 컨테이너 준비, 비밀값 생성, Java 21 빌드, perf 앱 실행
.\scripts\perf\Start-Perf.ps1

# 처음 한 번만 데이터 삽입
.\scripts\perf\Seed-Perf.ps1

# 최적화 전 기준값 수집
.\scripts\perf\Measure-Perf.ps1 -Label baseline -Warmup 10 -Requests 30

# 앱과 실험 컨테이너 정지. DB 데이터와 비밀값 파일 유지
.\scripts\perf\Stop-Perf.ps1
```


### 1.5. 측정 조건과 해석

- 대상: `GET /api/movies`, `GET /api/cinemas/1/screenings`.
- HTTP 시간은 로컬 클라이언트가 응답 본문을 모두 받기까지의 시간이다. 평균, 중앙값, nearest-rank 방식 p95를 기록한다.
- SQL 메트릭은 앱 전체를 집계하므로 다른 요청 없이 측정한다. 스케줄러 등 다른 DB 작업이 겹치면 다시 측정한다.
- SQL 출력은 끄고 Hibernate 통계는 켠 동일 조건을 유지한다.

## 2. 트랜잭션 전파 속성 정리와 현재 코드 분석

### 2.1. 트랜잭션 전파란?

트랜잭션 전파는 **호출된 메서드가 호출자의 트랜잭션에 참여할지, 새 트랜잭션을 시작할지, 트랜잭션 없이 실행할지 정하는 규칙**이다.

예를 들어 주문 생성 메서드가 재고 변경 메서드를 호출할 때, 두 작업이 함께 성공하거나 실패해야 한다면 같은 트랜잭션에 참여하도록 설계한다. 반면 이미 실패한 결제의 처리 상태를 별도로 남겨야 한다면 독립적인 트랜잭션이 필요할 수 있다.

- **논리적 트랜잭션 경계:** Spring이 메서드의 `@Transactional` 설정을 적용하는 범위.
- **물리적 트랜잭션:** DB에서 실제로 커밋·롤백하는 작업 단위.
- 여러 메서드에 `@Transactional`이 있어도 모두 `REQUIRED`로 참여하면 하나의 물리적 트랜잭션을 공유할 수 있다.
- 아래 설명은 현재 프로젝트의 동기식 Spring MVC·JPA 호출을 기준으로 한다. 이 방식의 트랜잭션은 새 스레드에 자동 전파되지 않는다.

### 2.2. 전파 속성 7가지 비교

표의 “트랜잭션 없이 실행”은 **해당 경계에서 트랜잭션을 만들지 않는다**는 뜻이다. 하위 메서드에 별도의 트랜잭션 설정이 있다면 그 설정에 따라 트랜잭션이 시작될 수 있다.

| 속성 | 기존 트랜잭션이 있을 때 | 없을 때 | CGV 적용·활용 판단 |
| --- | --- | --- | --- |
| `REQUIRED` | 기존 트랜잭션에 참여 | 새 트랜잭션 시작 | 기본값. 주문·재고·결제 대기 정보처럼 함께 반영할 DB 작업 |
| `REQUIRES_NEW` | 기존 트랜잭션을 일시 중단하고 독립된 새 트랜잭션 시작 | 새 트랜잭션 시작 | 결제 준비, 결과 반영, 오류 상태 기록을 각각 커밋 |
| `SUPPORTS` | 기존 트랜잭션에 참여 | 트랜잭션 없이 실행 | 현재 명시적 사용 없음. 트랜잭션이 필수가 아닌 작업에서 검토 |
| `NOT_SUPPORTED` | 기존 트랜잭션을 일시 중단하고 트랜잭션 없이 실행 | 트랜잭션 없이 실행 | `PaymentService`의 외부 PG 통신 구간 |
| `MANDATORY` | 기존 트랜잭션에 참여 | 예외 발생 | 예매 만료 처리가 호출자의 트랜잭션 안에서 실행됨을 강제 |
| `NEVER` | 예외 발생 | 트랜잭션 없이 실행 | 현재 명시적 사용 없음. 트랜잭션 안에서 호출되면 안 되는 경계를 강제할 때 검토 |
| `NESTED` | 같은 물리적 트랜잭션 안에서 savepoint 기반 중첩 범위 사용 | 새 트랜잭션 시작 | 현재 사용 없음. JPA에서 부분 롤백 목적으로 바로 적용하면 안 됨 |


### 2.3. 어노테이션을 읽을 때 함께 확인할 설정

현재 코드에서 `@Transactional`만 작성한 메서드는 기본적으로 `REQUIRED`, `readOnly=false`, `isolation=DEFAULT`를 사용한다. 별도의 롤백 규칙이 없으면 `RuntimeException`·`Error`는 롤백 대상이고, checked exception은 기본 롤백 대상이 아니다.

클래스에 `@Transactional(readOnly=true)`가 있더라도 메서드에 별도의 `@Transactional`을 선언하면 그 메서드 설정이 우선한다.
어노테이션의 속성을 클래스와 메서드에서 하나씩 합치는 것으로 이해하면 안 된다.
예를 들어 `MovieService.createMovie()`의 `@Transactional`은 쓰기 가능한 기본 `REQUIRED` 설정이다.

| 구분 | 결정하는 내용 | 현재 코드에서의 의미 |
| --- | --- | --- |
| `propagation` | 어떤 트랜잭션에 속할지 | `REQUIRED`, `REQUIRES_NEW`, `NOT_SUPPORTED`, `MANDATORY`를 명시적으로 활용 |
| `isolation` | 동시 작업의 변경을 어떤 수준으로 볼지 | 예매·좌석 조회·결제 DB 단계에 `READ_COMMITTED` 사용 |
| `readOnly` | 읽기 전용 최적화 힌트 | 일반 조회와 변경 작업의 설정 구분 |
| 롤백 규칙 | 예외 발생 시 DB 변경을 취소할지 | `BusinessException`은 `RuntimeException`의 하위 타입 |

`readOnly=true`는 쓰기 권한을 차단하는 보안 장치가 아니다.
실제 처리 방식은 JPA·DB·드라이버에 따라 달라지며, Hibernate의 flush·변경 감지 최적화 등으로 쓰기 의도가 반영되지 않을 수 있다.
수정 메서드에 조회용 설정을 그대로 적용해서는 안 된다.

또한 `REQUIRED`로 기존 트랜잭션에 참여할 때 내부 메서드의 격리 수준이나 읽기 전용 설정이 기존 트랜잭션을 새 설정으로 바꾸지는 않는다.
따라서 `READ_COMMITTED` 선언만 보고 모든 호출 경로에서 그 격리 수준이 새로 적용된다고 단정하면 안 된다.

### 2.4. 현재 서비스에 대입한 결과

아래 표는 이번에 보완한 회원정보 수정 메서드를 포함한 소스 기준이다. `DEFAULT`는 DB·트랜잭션 매니저의 기본 격리 수준을 따른다는 뜻이다.

| 대상 코드 | 적용되는 설정 | 분석 결과 |
| --- | --- | --- |
| `MovieService`, `CinemaService`의 조회 | `REQUIRED`, 읽기 전용 | 목록·상세 DTO를 만드는 조회 경계로 적절 |
| 위 서비스의 생성·삭제 | `REQUIRED`, 읽기·쓰기 | 메서드 선언으로 클래스의 읽기 전용 기본값을 재정의 |
| `AuditoriumService.createAuditorium()` | `REQUIRED`, 읽기·쓰기 | 상영관과 해당 좌석들을 한 단위로 저장 |
| `MovieFavoriteService`, `CinemaFavoriteService` | 조회는 읽기 전용, 등록·해제는 쓰기 `REQUIRED` | 찜 변경 메서드에 쓰기 경계가 명시되어 있음 |
| `UserService` | 조회는 읽기 전용, 가입·수정은 쓰기 `REQUIRED` | 수정 메서드의 쓰기 설정 누락을 발견해 보완. 2.8절 참고 |
| `RefreshTokenService` | 조회는 읽기 전용, 토큰 저장·삭제·만료 정리는 쓰기 `REQUIRED` | 변경 작업에 메서드별 쓰기 경계가 있음 |
| `PurchaseService.createPurchase()` | `REQUIRED`, 읽기·쓰기, 기본 격리 수준 | 주문·주문 항목·재고 차감·결제 대기 정보를 함께 저장 |
| `ReservationService.createReservation()` | `REQUIRED`, 읽기·쓰기, `READ_COMMITTED` | 만료 정리 후 예매·좌석 점유·결제 대기 정보를 함께 저장 |
| `ReservationService.cancelReservation()` | `REQUIRED`, 읽기·쓰기, `READ_COMMITTED` | 미결제 예매와 관련 결제 상태를 같은 경계에서 종료 |
| `ScreeningService.getSeatsByScreening()` | `REQUIRED`, 읽기·쓰기, `READ_COMMITTED` | 좌석 조회 전에 만료 상태를 변경하므로 읽기 전용으로 바꾸면 안 됨 |
| `PaymentService`의 공개 메서드 | `NOT_SUPPORTED` | 결제 조율·PG 통신을 자체 DB 트랜잭션 없이 수행 |
| `PaymentTransactionService.prepareConfirm()`, `prepareCancel()`, `complete()`, `recordError()` | `REQUIRES_NEW`, 읽기·쓰기, `READ_COMMITTED` | 클래스 설정을 적용해 DB 처리 단계별로 독립 커밋 |
| `PaymentTransactionService.getPayment()` | `REQUIRES_NEW`, 읽기 전용, `READ_COMMITTED` | 메서드 설정으로 결제 이력 조회를 읽기 전용으로 구분 |
| `PaymentTransactionService.expireUnprocessedReservation()` | `REQUIRED`, 읽기·쓰기, `READ_COMMITTED` | 클래스의 `REQUIRES_NEW` 대신 호출자의 좌석·예매 트랜잭션에 참여 |
| `ReservationHoldService.expireForScreening()` | `MANDATORY` | 호출자 트랜잭션 없이 만료 작업이 실행되는 것을 방지 |
| `PurchasePaymentHandler`, `ReservationPaymentHandler` | 자체 선언 없음 | 현재는 `PaymentTransactionService`가 연 트랜잭션 안에서 상태를 변경 |
| 두 데이터 초기화 클래스의 `run()` | 쓰기 `REQUIRED` | 초기 데이터 삽입을 트랜잭션 경계로 묶음 |



### 2.5. 결제 승인: NOT_SUPPORTED와 REQUIRES_NEW

```mermaid
flowchart TD
    A["PaymentService.confirm / NOT_SUPPORTED"] --> B["prepareConfirm / REQUIRES_NEW<br/>검증·잠금·PROCESSING 저장 후 커밋"]
    B --> C["토스 승인 요청<br/>활성 DB 트랜잭션 없음"]
    C -->|정상 응답| D["complete / REQUIRES_NEW<br/>결제·주문 또는 예매·작업 결과 반영 후 커밋"]
    D --> E["응답 반환"]
    C -->|오류·결과 불명확| F["recordError / REQUIRES_NEW<br/>실패 또는 UNKNOWN 상태 기록 후 커밋"]
    D -->|DB 반영 실패| F
    F --> G["트랜잭션 밖에서 비즈니스 예외 반환"]
```

핵심 코드는 `PaymentService.confirm()`의 다음 호출이다.

```java
return execute(transactions.prepareConfirm(username, request, idempotencyKey));
```

`transactions`는 별도 Spring Bean이므로 프록시를 통과한다. `prepareConfirm()` 호출의 커밋이 성공해 반환된 다음 `execute()`가 PG 통신을 수행한다. 결과 반영도 별도 Bean의 `complete()`를 호출하므로 새로운 트랜잭션 경계가 적용된다.

이 구조에서는 PG 응답을 기다리는 동안 앞선 결제 준비 트랜잭션의 DB 잠금을 유지하지 않는다. 대신 `PROCESSING` 작업 기록을 먼저 커밋해 중복 승인·취소를 통제한다. 단순히 잠금만 풀고 아무 기록도 남기지 않는 구조가 아니다.

현재처럼 `NOT_SUPPORTED` 구간에서 DB 메서드를 호출하면 `REQUIRED`도 새 트랜잭션을 만들 수 있다. 여기의 `REQUIRES_NEW`는 다른 호출 경로가 생겨도 결제 단계가 호출자 트랜잭션에 합쳐지지 않도록 독립성을 명시하는 의미가 있다.

다만 호출자가 이미 트랜잭션을 연 상태라면 `NOT_SUPPORTED`는 그것을 **중단할 뿐 종료하지 않는다.** 외부 트랜잭션이 잡은 연결·잠금은 남아 있을 수 있다. 따라서 외부 주문 트랜잭션을 열어 둔 채 PG 통신까지 감싸는 방식은 피하고, 커밋된 주문을 기준으로 결제 단계를 호출해야 한다. `REQUIRES_NEW`가 중첩되는 경로에서는 추가 연결과 풀 크기도 고려해야 한다. [Spring 전파·연결 풀 설명](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html)

### 2.6. 예매 만료: REQUIRED와 MANDATORY

```mermaid
flowchart TD
    subgraph TX["하나의 물리적 DB 트랜잭션"]
        A["예매 생성 또는 좌석 조회<br/>REQUIRED · 읽기/쓰기 · READ_COMMITTED"]
        B["ReservationHoldService.expireForScreening<br/>MANDATORY"]
        C["PaymentTransactionService.expireUnprocessedReservation<br/>REQUIRED"]
        D["예매·결제 만료 상태 반영"]
        E["호출한 서비스로 복귀<br/>새 예매 저장 또는 좌석 응답 구성"]
        A --> B --> C --> D --> E
    end
```

`ReservationHoldService`는 독립적으로 커밋하는 서비스가 아니라, 좌석 조회·예매 생성의 선행 작업이다. 따라서 `MANDATORY`로 기존 트랜잭션을 요구하는 것이 호출 의도를 드러낸다.

그 안에서 호출하는 `expireUnprocessedReservation()`도 메서드에 `REQUIRED`가 명시되어 있다. 클래스 기본값인 `REQUIRES_NEW`로 실행되지 않도록 한 예외 설정이다. 이 메서드의 설정을 제거하면 새 트랜잭션과 별도 연결이 필요해지고, 만료 처리만 독립 커밋되는 등 현재 작업 단위가 달라진다.

현재 구조에서 이후 예매 생성이 실패해 외부 트랜잭션이 롤백되면 같은 경계에서 수행한 만료 변경도 함께 롤백된다. 만료 정리는 다음 요청에서 다시 수행할 수 있다. 반면 좌석 조회가 성공하면 만료 변경도 커밋된다. 따라서 HTTP GET 메서드여도 현재 구현은 쓰기 트랜잭션이 필요하다.



### 2.7. Self-invocation은 현재 구조에서 어떻게 판단했는가?

기본 프록시 방식에서 같은 객체의 메서드를 직접 호출하면 호출 대상의 `@Transactional` 설정이 새로 적용되지 않는다.

현재 코드는 다음과 같이 구분할 수 있다.

| 호출 | 판단 |
| --- | --- |
| `PaymentService` → 주입된 `PaymentTransactionService` | 별도 Bean의 프록시를 통과하므로 단계별 설정 적용 |
| `ReservationService` 또는 `ScreeningService` → `ReservationHoldService` → `PaymentTransactionService` | 각각 별도 Bean 호출. `MANDATORY`와 메서드의 `REQUIRED` 적용 |
| `PaymentService` 내부의 `execute()`, `finish()`, `uncertain()` | 별도 트랜잭션 경계를 선언한 메서드가 아님. 필요한 DB 작업은 `transactions.*`로 위임 |
| 서비스 내부의 `findActiveLocalUser()`, `validateScreeningTime()`, `creatSeats()` 등 | 이미 시작한 서비스 트랜잭션 안의 보조 로직. 현재 별도 전파 속성을 기대하지 않음 |

따라서 **같은 클래스의 메서드를 호출한다는 사실만으로 문제가 되는 것은 아니다.** 내부 메서드의 어노테이션으로 새로운 경계를 만들려고 하는데 프록시를 거치지 않는 경우가 문제다. 결제 DB 처리를 조율 서비스와 별도 Bean으로 둔 현재 분리는 유지한다.

## 3. 최적화 실험 1: 상영정보 조회의 N+1 개선

### 3.1. 대상과 기존 문제

대상은 `GET /api/cinemas/{cinemaId}/screenings`이다. 활성 영화관의 상영정보를 시작 시간 오름차순으로 반환하고, 영화명·영화관명·상영관명을 함께 제공한다.

기존 [ScreeningRepository](src/main/java/com/ceos24/cgv/domain/screening/repository/ScreeningRepository.java)는 `Screening` 목록을 조회했다.
이후 [ScreeningResponse.from()](src/main/java/com/ceos24/cgv/domain/screening/dto/response/ScreeningResponse.java)이 지연 로딩된 `movie`, `auditorium`, `auditorium.cinema`의 이름을 읽으면서 추가 SQL이 실행됐다.

변경 전 MySQL이 수집한 정규화 SQL에서는 조건을 처리하기 위한 `auditorium`, `cinema` 조인은 있었지만, SELECT 목록에는 상영정보 컬럼만 있었다.

실험 데이터에서 1번 영화관의 응답은 상영정보 100개, 서로 다른 영화 100개, 상영관 5개, 영화관 1개였다. 실제 HTTP 요청당 SQL 준비 횟수는 108회였다.
코드와 데이터 구성으로 보면 존재 확인 1회 + 상영정보 목록 1회 + 영화 100개 + 상영관 5개 + 영화관 1개의 조회와 일치한다. 같은 연관 엔티티를 반복 참조하면 1차 캐시가 재사용되므로 항상 `1 + 결과 행 수`로만 계산되는 것은 아니다.

### 3.2. 적용한 방법과 선택 이유

상영정보 조회 메서드에 필요한 연관 엔티티를 함께 가져오는 fetch join 쿼리를 지정했다.

```java
@Query("""
        select s
        from Screening s
        join fetch s.movie
        join fetch s.auditorium a
        join fetch a.cinema c
        where c.id = :cinemaId
        order by s.startsAt asc
        """)
List<Screening> findAllByAuditorium_Cinema_IdOrderByStartsAtAsc(
        @Param("cinemaId") Long cinemaId);
```

`s.movie`, `s.auditorium`, `a.cinema`를 fetch join하면 해당 조회에서 연관 엔티티도 함께 로딩한다.
DTO 변환 때 이름을 읽어도 추가 SELECT가 필요하지 않도록 하는 방식이다.

영화·상영관·영화관 연결은 DB에서 NOT NULL FK로 보장하므로 inner fetch join을 사용했다.

`@EntityGraph(attributePaths={"movie", "auditorium.cinema"})`도 검토하고 실행했다. SQL은 2회로 줄었지만 이 파생 쿼리와 현재 Hibernate 조합에서는 `auditorium`, `cinema`에 조건용 조인과 로딩용 조인이 중복 생성됐다. 최종 구현은 **영화·상영관·영화관을 각각 한 번 조인하는 명시적 fetch join**으로 정리했다. 이는 EntityGraph가 항상 중복 조인을 만든다는 뜻이 아니라 이번에 수집한 SQL에 따른 선택이다.


### 3.3. 회귀 테스트

[ScreeningServiceQueryIntegrationTest](src/test/java/com/ceos24/cgv/domain/screening/service/ScreeningServiceQueryIntegrationTest.java)를 추가했다.
실제 Spring 서비스 프록시·Spring Data JPA Repository·Hibernate·H2를 사용하고, fixture 저장 트랜잭션이 끝난 뒤 새 서비스 트랜잭션에서 조회한다.

| 검증 | 내용 |
| --- | --- |
| 회차 수 1·10·100개 | 각 회차에 다른 영화·상영관을 연결해 결과 수가 증가해도 조회 SQL이 일정한지 확인 |
| 응답 내용·정렬 | DTO의 모든 필드가 예상값과 일치하고, 역순으로 넣은 회차가 시작 시간 오름차순으로 나오는지 확인 |
| 영화관 조건 | 다른 영화관의 회차를 함께 저장한 상태에서 대상 영화관 데이터만 반환하는지 확인 |
| 빈 목록 | 활성 영화관에 회차가 없으면 빈 목록 반환 |
| 기존 오류 | 존재하지 않는 영화관·비활성 영화관은 `CINEMA_NOT_FOUND` 유지 |

개선 전 회차 수 1·10·100개에서 각각 **5·23·203회**의 SQL이 발생해 2회 조건을 만족하지 못했다.

### 3.4. 변경 전후 측정 방법

기존 `cgv_perf` 데이터를 그대로 사용하고, 양쪽 모두 앱·MySQL을 재시작한 뒤 동일한 스크립트로 측정한다. 빌드·테스트가 끝난 상태에서 엔드포인트마다 준비 요청 10회 후 순차 요청 30회를 실행한다.

```powershell
# 변경 전 코드에서
.\scripts\perf\Measure-Perf.ps1 -Label query-before -Warmup 10 -Requests 30

# 코드 변경·테스트·재빌드·재시작 후
.\scripts\perf\Measure-Perf.ps1 -Label query-after -Warmup 10 -Requests 30
```

SQL 수는 앱의 `cgv.perf.sql.prepared` 메트릭 차이로 확인하고, 실제 생성된 목록 SQL의 형태는 MySQL `performance_schema.events_statements_summary_by_digest`에서 수집한다.
SQL digest의 `COUNT_STAR`는 DB 시작 이후 누적값이며 HTTP 요청당 SQL 수와 구분한다. 응답 JSON도 별도로 저장해 값과 정렬을 비교한다.

### 3.5. 최종 실측 결과


| 상영정보 조회 지표 | 변경 전 | 최종 fetch join 적용 후 | 변화 |
| --- | ---: | ---: | --- |
| 평균 응답 시간 | 153.620 ms | 14.091 ms | 약 90.83% 감소 |
| 중앙값 | 152.187 ms | 12.603 ms | 감소 |
| p95 | 203.570 ms | 18.495 ms | 약 90.91% 감소 |
| 요청당 SQL 준비 횟수 | 108 | 2 | 약 98.15% 감소 |
| 측정 요청 30건의 SQL 준비 횟수 합 | 3,240 | 60 | 감소 |
| 응답 건수 | 100 | 100 | 동일 |
| 응답 본문 크기 | 21,642 bytes | 21,642 bytes | 동일 |

최종 SQL digest에는 `movie`, `auditorium`, `cinema`가 각각 한 번 조인되고, 응답을 만드는 데 필요한 연관 컬럼이 SELECT 목록에 포함되어 있었다. 영화관 조건과 `ORDER BY starts_at`도 확인했다. 연관 데이터를 읽는 추가 SELECT가 줄어 전체 요청은 존재 확인 1회와 목록 조회 1회로 처리됐다.

응답 검증에서는 다음이 모두 일치했다.

- 응답 상태 코드·메시지와 상영정보 100건의 모든 필드.
- 상영정보 ID 100개의 중복 없는 반환과 시작 시간 오름차순.
- 변경 전후 전체 응답 본문의 SHA-256. 이번 실험 데이터에서는 동일 시각 회차를 포함한 순서도 일치했다.
- 이번에 수정하지 않은 서비스·응답 DTO·seed 스크립트의 파일 해시. Repository 쿼리와 빌드된 JAR의 해시는 달라졌다.

## 4. 최적화 실험 2: 영화 목록 Redis 캐시

### 4.1. 캐싱할 데이터와 선택 이유

대상은 `GET /api/movies`가 반환하는 전체 영화 목록이다. 사용자별로 다른 정보가 없고, 영화명·개봉일은 좌석 점유나 결제 상태보다 변경 빈도가 낮다. 따라서 여러 사용자가 동일한 목록을 반복 조회할 때 DB 조회와 DTO 변환을 줄일 수 있는 대상으로 선택했다.

### 4.2. 캐시 전략과 키·TTL

| 항목 | 적용한 정책 |
| --- | --- |
| 읽기 전략 | Look-Aside: Redis 조회 → 미스이면 DB 조회 → 결과를 Redis에 저장 |
| 쓰기 전략 | DB 변경 후 커밋이 성공하면 목록 캐시 삭제. 다음 읽기에서 다시 채움 |
| 캐시 이름 | `movies:list` |
| 메서드 키 | `all` — 현재 목록 API에는 검색·페이지·사용자별 조건이 없음 |
| 실제 Redis 키 | `cgv:v1:movies:list::all` |
| TTL | 기본 300초, 즉 5분. `cgv.cache.movie-list-ttl-seconds`로 조정 가능 |
| 키 접두사 | `cgv:v1:`. `cgv.cache.key-prefix`로 조정 가능 |
| 값 | ID 오름차순으로 정렬한 영화 응답 DTO 목록 |
| 빈 목록·null | 빈 목록도 캐싱하고 null 값은 저장하지 않음 |
| 갱신·무효화 | `createMovie()`, `deleteMovie()` 성공 커밋 후 같은 목록 키 삭제 |

캐시 히트 때 TTL을 연장하는 방식은 사용하지 않는다.
5분은 이번 영화 기본정보 실험의 초기값이며, 변경 빈도와 오래된 목록 허용 범위에 따라 조정할 수 있다.
영화 정보의 일시적인 지연은 허용하는 대상으로 잡고, 좌석·재고·결제 상태는 이번 캐시 대상에 포함하지 않았다.

### 4.3. 구현 내용

- [MovieService](src/main/java/com/ceos24/cgv/domain/movie/service/MovieService.java)의 `getMovies()`에 `@Cacheable` 적용.
- 영화 생성·삭제에는 동일 키의 `@CacheEvict` 적용.
- [MovieCacheConfig](src/main/java/com/ceos24/cgv/global/config/MovieCacheConfig.java)에 JSON 직렬화·TTL·트랜잭션 연동·통계 설정.
- [CacheNames](src/main/java/com/ceos24/cgv/global/cache/CacheNames.java)에 캐시 이름 정의.
- `cgv.cache.hits`, `cgv.cache.misses` 메트릭으로 해당 앱의 적중·미적중 횟수 제공.

```mermaid
flowchart LR
    A["영화 목록 요청"] --> B["Redis 조회"]
    B -->|Hit| F["DTO 목록 반환"]
    B -->|Miss| C["DB 조회 및 DTO 변환"]
    C --> D["조회 트랜잭션 종료"]
    D --> E["Redis에 JSON 저장 / TTL 5분"]
    E --> F
```

Spring의 캐시 advice를 서비스 트랜잭션 advice보다 먼저 실행하도록 순서를 지정했다. 따라서 캐시 적중 시에는 서비스 메서드를 실행하지 않고 캐시에서 응답한다. 미스이면 기존 ID 오름차순 조회와 DTO 변환을 실행한다.

`RedisCacheManager.transactionAware()`로 외부 트랜잭션에 참여한 경우에도 실제 커밋 후 캐시 변경을 수행하도록 했다.
메서드가 정상 반환했더라도 외부 트랜잭션이 나중에 롤백되거나 커밋에 실패하면 기존 캐시를 유지한다.

### 4.4. 실행 환경과 재현 방법

`perf` 프로필은 실험용 Redis `127.0.0.1:16379`에 연결하고 캐시를 활성화한다. 일반 프로필의 기본 `spring.cache.type`은 `none`으로 두었으며, Redis 연결을 준비한 환경에서는 `CACHE_TYPE=redis`로 활성화할 수 있다. 이번 실험에 새 외부 API 키는 필요하지 않다.

캐시 비활성·미스·히트를 같은 JAR과 영화 500개 데이터로 비교한다. 실행 중인 앱을 정지한 뒤 다음과 같이 모드를 선택해 시작할 수 있다.

```powershell
# 같은 빌드에서 캐시를 끄고 실행
.\scripts\perf\Stop-Perf.ps1
.\scripts\perf\Start-Perf.ps1 -SkipBuild -CacheType None
.\scripts\perf\Measure-MovieCache.ps1 -Mode Disabled -Warmup 10 -Requests 30

# 캐시를 켜고 실행
.\scripts\perf\Stop-Perf.ps1
.\scripts\perf\Start-Perf.ps1 -SkipBuild -CacheType Redis
.\scripts\perf\Measure-MovieCache.ps1 -Mode Miss -Warmup 10 -Requests 30
.\scripts\perf\Measure-MovieCache.ps1 -Mode Hit -Warmup 10 -Requests 30
.\scripts\perf\Measure-MovieCache.ps1 -Mode Mixed -Warmup 10 -Requests 30
```

`Miss`는 요청마다 전용 영화 목록 키만 삭제하고 조회한다. 삭제 명령의 시간은 HTTP 응답 시간에 포함하지 않는다. `Hit`는 사전 적재 후 측정하고, `Mixed`는 준비 요청 뒤 키를 한 번 삭제해 첫 요청 미스와 나머지 히트를 확인한다. 다른 사용자의 요청이 섞이지 않은 순차 요청 기준이다.

### 4.5. 실제 측정 결과


먼저 준비 요청 10회 뒤 순차 요청 30회로 비교했다.

| 모드 | 평균 응답 시간 | p95 | 측정 구간 SQL 합 | 요청당 SQL | 적중 / 미적중 | 적중률 |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| 캐시 비활성 | 15.243 ms | 20.405 ms | 30 | 1 | 해당 없음 | 해당 없음 |
| 매번 캐시 미스 | 30.273 ms | 42.045 ms | 30 | 1 | 0 / 30 | 0% |
| 캐시 히트 | 22.307 ms | 42.708 ms | 0 | 0 | 30 / 0 | 100% |
| 첫 요청 미스 후 반복 조회 | 10.206 ms | 12.195 ms | 1 | 약 0.033 | 29 / 1 | 96.67% |

초기 측정에서는 히트와 혼합 모드의 시간 차이가 컸고, 히트 평균도 비활성보다 느리게 나왔다.
따라서 초기 결과를 그대로 남기고, 예열·로컬 실행 환경의 영향을 더 확인하기 위해 준비 요청을 50회로 늘려 순차 요청 100회를 추가 비교했다.

| 추가 검증: 준비 50회·측정 100회 | 캐시 비활성 | 캐시 히트 |
| --- | ---: | ---: |
| 평균 응답 시간 | 18.949 ms | 10.031 ms |
| 중앙값 | 18.275 ms | 9.795 ms |
| p95 | 23.743 ms | 12.550 ms |
| 요청당 SQL | 1 | 0 |
| 측정 구간 SQL 합 | 100 | 0 |
| 측정 구간 적중·미적중 | 해당 없음 | 100 / 0 |
| 적중률 | 해당 없음 | 100% |

추가 검증의 동일 조건 두 행을 기준으로 평균 시간은 약 **47.06%**, p95는 약 **47.14%** 줄었다. SQL 수 감소는 두 측정 모두에서 확인됐지만, 절대 응답 시간과 감소율은 이번 로컬 환경의 결과이다. 특히 미스는 DB 조회에 Redis 확인·JSON 저장 비용까지 추가되므로, 캐시 적중률과 추가 비용을 함께 봐야 한다.

혼합 모드의 96.67%는 “같은 키를 30번 읽고 처음 한 번만 미스”인 반복 조회 시나리오의 값이다. 실제 사용자 트래픽의 적중률을 측정한 값으로 해석하지 않는다. 적중·미적중 메트릭도 Redis 서버 전체가 아닌 해당 앱의 캐시 통계이다.

# 8주차 미션 · 비동기 예매 확정 알림

## 1. 동기·비동기, 블로킹·논블로킹

동기와 비동기는 결과를 전달하는 방식의 차이다. 동기 호출에서는 호출의 반환 시점에 결과를 확인한다. 비동기 호출에서는 먼저 작업을 맡기고 나중에 콜백이나 `Future` 등으로 완료를 확인한다. 블로킹과 논블로킹은 호출한 스레드가 결과나 준비 상태를 기다리며 멈추는지에 관한 차이다.

| 조합 | 예시 | 스레드가 하는 일 |
| --- | --- | --- |
| 동기·블로킹 | JDBC 조회 | 호출 스레드가 DB 결과가 돌아올 때까지 기다린다. |
| 동기·논블로킹 | 논블로킹 `SocketChannel.read()` | 호출 스레드가 바로 현재 읽을 수 있는 바이트 수를 받는다. 준비되지 않았으면 `0`을 받는다. |
| 비동기·블로킹 | `@Async` 작업에서 JDBC 조회 | 요청 스레드는 작업을 맡기고, 작업 스레드가 DB 결과를 기다린다. |
| 비동기·논블로킹 | `WebClient`에 `subscribe()`로 콜백 등록 | 네트워크 응답은 이벤트 루프로 도착하고, 결과는 등록한 콜백으로 전달된다. |

Spring에서 `@EnableAsync`를 활성화하면, 기본 프록시 방식에서 `@Async` 메서드 호출을 가로채 지정된 `Executor`에 제출한다. 동일 빈 안에서 `this.submit()`으로 호출하면 프록시를 우회하는 self-invocation이 발생한다. 이 프로젝트는 트랜잭션 이벤트 리스너와 `ReservationNotificationAsyncDispatcher`를 별도 빈으로 두고 프록시를 통해 호출한다. 작업에는 예매 ID만 전달하고, 알림 저장 트랜잭션은 작업을 수행하는 쪽에서 시작한다. [Spring `@Async` 문서](https://docs.spring.io/spring-framework/reference/integration/scheduling.html#scheduling-annotation-support-async)

전용 `ThreadPoolTaskExecutor`에는 `corePoolSize=2`, `maxPoolSize=4`, `queueCapacity=16`을 실험 시작값으로 사용했다. 동시 작업이 코어 크기에 도달하면 다음 작업은 큐로 들어간다. 큐가 가득 차면 최대 크기까지 스레드를 늘리고, 거기까지 가득 차면 새 제출을 거절한다. 스레드 수를 정할 때 CPU, DB 커넥션 수, 외부 서비스 동시 요청 한도, 큐 대기시간을 함께 봐야 한다. `void` 작업의 실행 예외는 `AsyncUncaughtExceptionHandler`에서 기록하고, 제출 거절은 리스너에서 예매 ID와 함께 기록한다. `async`에서 실행 중 프로세스가 종료되거나 제출이 거절된 작업은 메모리 큐와 함께 유실될 수 있다. [Spring 실행기 설정](https://docs.spring.io/spring-framework/reference/integration/scheduling.html#scheduling-task-namespace)

## 2. 영화 예매 확정과 알림 생성

`POST /api/me/payments/confirm`은 토스 승인 결과 검증, 결제 상태 반영, 좌석이 확보된 예매의 확정까지 완료한 뒤 응답한다. 사용자가 응답 직후에도 확정된 예매를 조회할 수 있어야 하기 때문이다. 알림은 확정 사실을 전달하는 후속 작업이라 응답과 독립적으로 처리할 수 있다. 이번 구현에서는 `reservation_notification`에 알림 한 건이 커밋되면 작업이 완료된 것으로 정의했다.

`ReservationPaymentHandler.afterApproval()`에서 예매를 확정한 다음 `ReservationConfirmedEvent`를 발행한다. 이 호출은 `PaymentTransactionService.complete()`의 승인 트랜잭션 안에서 이루어진다. 매점 결제에는 매점 전용 핸들러가 사용되며, 동일한 멱등키로 이미 성공한 승인 결과를 재조회할 때는 승인 핸들러가 다시 실행되지 않는다.

| 모드 | 실행 방식 |
| --- | --- |
| `sync` | `AFTER_COMMIT` 리스너가 요청 스레드에서 알림을 저장할 때까지 기다린다. 실험의 기준값으로 사용한다. |
| `async` | `AFTER_COMMIT` 리스너가 전용 스레드 풀에 작업을 제출한다. 기본 모드이며 Redis 없이 실행할 수 있다. |
| `stream` | `BEFORE_COMMIT` 리스너가 승인 트랜잭션에 Outbox 행을 추가하고, 별도 스케줄러가 발행 및 소비를 진행한다. |

세 모드에서 동일한 알림 서비스를 사용한다. `cgv.notification.simulated-delay`로 작업 지연을 재현할 수 있으며 기본값은 `0ms`다. 알림 저장은 자체 트랜잭션에서 커밋된다. [Spring 트랜잭션 이벤트 문서](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html)

## 3. Redis Streams와 Transactional Outbox

RabbitMQ는 교환기와 바인딩을 사용한 메시지 라우팅에 적합하고, Kafka는 파티션에 저장된 이벤트 로그를 여러 이용자가 재처리하기에 적합하다. 이번 작업에는 예매 알림을 한 소비자 그룹이 처리하고, 중단 이후 이어서 읽으며, 처리 완료를 확인할 수 있는 기능이 필요했다. 이미 프로젝트에 Redis 의존성과 연결 설정이 있어 Redis Streams로 구현했다. [RabbitMQ Exchanges](https://www.rabbitmq.com/docs/exchanges) · [Apache Kafka](https://kafka.apache.org/intro/) · [Spring Data Redis Streams](https://docs.spring.io/spring-data/redis/reference/redis/redis-streams.html)

1. 예매 승인 트랜잭션에서 결제 결과, 예매 확정 상태, `reservation_notification_outbox` 행을 커밋한다. 롤백되면 셋이 함께 취소된다.
2. Producer인 `ReservationNotificationOutboxRelay`는 발행할 행을 조회하고, 시도 번호와 임대 만료 시간을 DB에서 갱신해 가져간다. DB 잠금은 Redis 호출 전에 해제된다. `XADD` 성공 후에 `published_at`을 기록한다.
3. Consumer인 `ReservationNotificationStream`은 `cgv:reservation:confirmed` Stream의 `reservation-notifications` 그룹에서 메시지를 읽는다. 새 그룹은 `0-0`에서 시작하므로 그룹 생성 전에 발행된 메시지도 읽을 수 있다.
4. Consumer가 알림을 저장해 커밋한 뒤 `XACK`한다. `UNIQUE(reservation_id, notification_type)`과 원자적 upsert를 사용해 같은 이벤트가 여러 번 처리돼도 기존 `CONFIRMED` 알림을 한 건 유지한다.

| 실패 지점 | 처리 방식 |
| --- | --- |
| 예매 승인 트랜잭션 롤백 | Outbox 기록도 롤백되어 확정 알림이 발행되지 않는다. |
| 예매 승인 커밋 후 `XADD` 실패 | Outbox에 마지막 오류 유형과 다음 시각을 저장하고 기본 5초 뒤 재시도한다. 프로세스가 발행 중 종료되면 임대가 만료된 뒤 다른 실행이 가져갈 수 있다. |
| `XADD` 성공 후 발행 완료 표시 실패 | 다시 발행될 수 있다. 소비 시 DB 유니크 제약이 중복 알림 생성을 막는다. |
| Consumer 처리 실패 또는 ACK 전 종료 | 읽은 메시지가 Pending Entries List에 남는다. Redis 6.2 이상에서 `XPENDING IDLE`로 오래된 항목을 찾고 `XCLAIM`으로 회수해 처리한다. 실패 원인은 메시지 ID와 함께 로그에 남긴다. |

Consumer가 중단된 동안 아직 읽지 않은 메시지는 재개 시 일반 그룹 읽기로 처리한다. 읽었지만 ACK하지 않은 메시지는 Pending 회수 대상이다. Redis에 이미 발행 완료된 데이터를 재시작 뒤 유지하려면 Redis 영속화가 필요하다. 아래 실행 예시는 AOF와 데이터 볼륨을 사용한다. 실패한 메시지는 성공할 때까지 재시도하며, 메시지와 발행 완료 Outbox 행은 실험 확인을 위해 보관된다. 실제 배포에서는 보존 기간과 반복 실패 처리 기준을 정해야 한다. [Redis `XREADGROUP`](https://redis.io/docs/latest/commands/xreadgroup/) · [Redis `XPENDING`](https://redis.io/docs/latest/commands/xpending/) · [Redis `XCLAIM`](https://redis.io/docs/latest/commands/xclaim/) · [Redis 영속화](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/)

## 4. 실행 및 검증 방법

Java 21에서 실행한다. 로컬 앱 실행에는 기존 MySQL과 `.env` 설정을 사용한다. 통합 테스트는 H2를 사용하며 토스 승인 결과는 모의 응답으로 대체한다.

```powershell
# Stream 모드용 Redis를 기존 캐시 Redis와 별도 포트에서 실행
docker run -d --name cgv-notification-redis -p 127.0.0.1:16389:6379 -v cgv-notification-redis:/data redis:7.4-alpine redis-server --appendonly yes --maxmemory-policy noeviction

# Producer만 실행하고 예매 결제를 승인한 뒤 앱을 종료
.\gradlew.bat bootRun --args="--cgv.notification.mode=stream --spring.data.redis.port=16389 --spring.data.redis.timeout=2s --cgv.notification.stream.consumer-enabled=false"

# Redis를 유지한 채 Consumer도 실행
.\gradlew.bat bootRun --args="--cgv.notification.mode=stream --spring.data.redis.port=16389 --spring.data.redis.timeout=2s"

# 동기·비동기 HTTP 측정 및 실제 Redis 장애·중복 시나리오 재현
$env:CGV_REDIS_TEST_PORT = '16389'
.\gradlew.bat test --rerun --tests '*ReservationNotificationFlowTest'
```

`CGV_REDIS_TEST_PORT` 값이 지정되면 테스트가 해당 포트의 로컬 Redis에 연결해 Stream 동작을 확인한다. Stream 테스트는 실행마다 고유 키를 사용한다. Gradle 테스트 결과에서 `WEEK8` 출력으로 확인한 시나리오와 시간을 볼 수 있다.

### 동기와 `@Async` 측정 결과

로컬 Tomcat에서 JWT를 붙여 실제 HTTP 승인 요청을 보냈다. Java 21, H2의 MySQL 호환 모드, 모의 토스 승인 응답, 알림 지연 `1s`를 사용했다. 모드당 준비 요청 한 번을 제외하고 순차 요청 세 번을 측정했다. 알림 완료 시간은 요청 시작부터 커밋된 알림 행을 확인할 때까지이며, DB 조회는 20ms 간격으로 수행했다.

| 모드 | HTTP 응답 시간 (ms) | HTTP 중앙값 | 알림 완료 시간 (ms) | 알림 완료 중앙값 |
| --- | --- | ---: | --- | ---: |
| 동기 | 1,061 / 1,054 / 1,056 | 1,056 ms | 1,061 / 1,055 / 1,057 | 1,057 ms |
| `@Async` | 51 / 37 / 42 | 42 ms | 1,076 / 1,060 / 1,062 | 1,062 ms |

이 실험에서 HTTP 응답 중앙값은 1,014ms 줄었고 알림 완료 중앙값은 양쪽 모두 약 1.06초였다. 동기 작업의 저장 로그에는 `http-nio-...-exec-*`, 비동기 작업에는 `reservation-notification-*`가 출력됐다. 작업을 요청에서 분리하면 사용자가 기다리는 시간은 줄어든다. 실제 완료 시간은 작업 소요 시간과 큐 대기에 따라 달라진다.

### Redis Streams와 Outbox 검증 결과

로컬 Redis 8.4.7과 H2에서 [예매 알림 통합 테스트](src/test/java/com/ceos24/cgv/domain/reservation/notification/ReservationNotificationFlowTest.java)를 실행했다. 발행 실패는 Stream 키에 임시로 문자열을 넣어 `XADD`가 거절되는 상황을 만들었다. 저장 실패는 테스트 DB에서 알림 테이블 이름을 임시 변경해, 해당 메시지의 전달 횟수가 2회 이상인 것을 확인한 뒤 테이블을 복구했다.

```text
WEEK8 rollback: approval=502, reservation=PENDING_PAYMENT, outbox rows=0
WEEK8 publish failure: approval=200, outbox remains queued, notification rows=0
WEEK8 consumer disabled: stream entries=1, notification rows=0
WEEK8 consumer resumed: notification rows=1, pending=0
WEEK8 duplicate XADDs acknowledged: stream entries=3, notification rows=1
WEEK8 notification write failed: pending=1, delivery count >= 2
WEEK8 pending entry reclaimed: notification rows=1, pending=0
```

Redis 통합 테스트를 켠 전체 Gradle 테스트 156건과 결제 데모 JavaScript 테스트 8건이 통과했다.

이 실험에서 발행 성공, 알림 저장 성공, ACK를 각각 확인해야 한다는 점을 배웠다. Outbox는 승인 커밋과 발행 사이의 실패를 복구하고, 알림 테이블의 유니크 제약은 발행 재시도나 ACK 전 재전달에서 같은 알림을 한 건으로 유지한다.

