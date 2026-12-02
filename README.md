# spring-cgv-24th
CEOS 24기 백엔드 스터디, CGV 클론 코딩 프로젝트

## 프로젝트 자료

<details>
<summary>ERD</summary>

![CGV 프로젝트 ERD](docs/spring-cgv-24th.png)

</details>

<details>
<summary> DB 설계서 </summary>

## CGV DB 설계서

현재 엔티티 매핑 기준으로 테이블은 **18개**다. 회차별 좌석은 `screening_seat`에 저장한다. `payment_cancellation_item`은 복합 PK를 사용하며, 나머지 테이블은 단일 `BIGINT AUTO_INCREMENT` PK를 사용한다.

### 테이블 목록

| 테이블명 | 역할 |
| --- | --- |
| `member` | 회원과 인증 정보 |
| `theater` | 영화관 지점 |
| `auditorium_type` | 상영관 유형, 공통 좌석 규격 및 기본 가격 |
| `auditorium` | 영화관 안의 실제 상영관 |
| `movie` | 영화 정보 |
| `screening` | 영화 상영 회차 |
| `screening_seat` | 회차별 좌석과 현재 예매 점유 |
| `reservation` | 예매, 총액 및 취소 상태 |
| `reservation_seat` | 예매 당시 좌석과 가격 이력 |
| `theater_favorite` | 영화관 찜 |
| `movie_favorite` | 영화 찜 |
| `product` | 모든 영화관의 공통 매점 상품 |
| `theater_stock` | 영화관별 상품 재고 |
| `store_order` | 매점 구매 |
| `store_order_item` | 구매 상품 상세 |
| `payment` | 예매/매점 구매의 결제 상태와 금액 |
| `payment_cancellation` | 결제 취소 요청별 이력 |
| `payment_cancellation_item` | 취소 요청별 상품/좌석과 수량 |

### 테이블 상세

#### 1. `member`

회원 정보와 로그인/인가 정보를 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `member_id` | BIGINT | PK, AUTO_INCREMENT | 회원 ID |
| `email` | VARCHAR(254) | NOT NULL, UNIQUE | 로그인 이메일 |
| `name` | VARCHAR(50) | NOT NULL | 회원 이름 |
| `password_hash` | VARCHAR(255) | NOT NULL, DEFAULT `!DISABLED!` | BCrypt 비밀번호 해시 |
| `role` | VARCHAR(20) | NOT NULL, DEFAULT `USER` | `USER`, `ADMIN` |
| `created_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 가입 시각 |
| `refresh_token_hash` | VARCHAR(64) | NULLABLE, UNIQUE | 현재 Refresh Token의 SHA-256 해시 |

#### 2. `theater`

CGV 지점 한 곳을 저장한다. 상영관과 재고가 이 지점에 속한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `theater_id` | BIGINT | PK, AUTO_INCREMENT | 영화관 ID |
| `name` | VARCHAR(100) | NOT NULL | 지점명 |
| `address` | VARCHAR(255) | NOT NULL | 지점 주소 |
| `created_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 등록 시각 |

#### 3. `auditorium_type`

상영관 종류별 공통 좌석 규격과 기본 좌석 가격을 저장한다. 일반관/특별관 분류와 표시명은 enum에서 관리한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `auditorium_type_id` | BIGINT | PK, AUTO_INCREMENT | 상영관 유형 ID |
| `kind` | VARCHAR(30) | NOT NULL, UNIQUE | `GENERAL`, `IMAX`, `FOUR_DX` |
| `row_count` | SMALLINT | NOT NULL | 좌석 행 수 |
| `column_count` | SMALLINT | NOT NULL | 좌석 열 수 |
| `base_price` | INT | NOT NULL | 회차 좌석 생성에 사용할 기본 가격 |

`GENERAL`은 일반관, `IMAX`와 `FOUR_DX`는 특별관이다. 초기 데이터는 모두 8행 × 8열이며, 일반관은 14,000원, IMAX, 4DX는 18,000원으로 등록한다.

#### 4. `auditorium`

영화관 안의 1관, 2관 같은 실제 상영 공간을 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `auditorium_id` | BIGINT | PK, AUTO_INCREMENT | 상영관 ID |
| `theater_id` | BIGINT | FK → `theater.theater_id`, NOT NULL | 소속 영화관 |
| `type_id` | BIGINT | FK → `auditorium_type.auditorium_type_id`, NOT NULL | 상영관 유형 |
| `name` | VARCHAR(50) | NOT NULL | 상영관명, 예: 1관 |

#### 5. `movie`

영화 작품의 기본 정보를 저장한다. 상영 일정과 좌석 점유 상태는 이 테이블에 두지 않는다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `movie_id` | BIGINT | PK, AUTO_INCREMENT | 영화 ID |
| `title` | VARCHAR(200) | NOT NULL | 제목 |
| `description` | TEXT | NULLABLE | 줄거리 |
| `duration_minutes` | SMALLINT | NOT NULL | 러닝타임(분) |
| `age_rating` | VARCHAR(20) | NOT NULL | 관람 등급 표시값 |
| `release_date` | DATE | NULLABLE | 개봉일 |
| `poster_url` | VARCHAR(2048) | NULLABLE | 포스터 이미지 주소 |
| `created_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 등록 시각 |

#### 6. `screening`

영화 한 편이 특정 상영관에서 상영되는 회차를 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `screening_id` | BIGINT | PK, AUTO_INCREMENT | 상영 회차 ID |
| `movie_id` | BIGINT | FK → `movie.movie_id`, NOT NULL | 상영 영화 |
| `auditorium_id` | BIGINT | FK → `auditorium.auditorium_id`, NOT NULL | 실제 상영관 |
| `starts_at` | TIMESTAMP(6) | NOT NULL | 시작 시각 |
| `ends_at` | TIMESTAMP(6) | NOT NULL | 종료 시각 |

**UNIQUE:** (`auditorium_id`, `starts_at`)

서비스는 시작 시각에 영화의 `duration_minutes`를 더해 종료 시각을 계산하고, 같은 상영관의 시간 구간이 겹치는지 확인한다. 이 조회에 복합 인덱스 `idx_screening_auditorium_ends_starts` (`auditorium_id`, `ends_at`, `starts_at`)를 사용한다.

#### 7. `screening_seat`

한 회차의 좌석 좌표, 확정된 가격, 현재 점유 예매를 저장한다. 좌석 배치를 위한 별도 `seat` 테이블은 없다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `screening_seat_id` | BIGINT | PK, AUTO_INCREMENT | 회차 좌석 ID |
| `screening_id` | BIGINT | FK → `screening.screening_id`, NOT NULL | 소속 회차 |
| `row_no` | SMALLINT | NOT NULL | 행 번호 |
| `column_no` | SMALLINT | NOT NULL | 열 번호 |
| `price` | INT | NOT NULL | 회차 좌석 생성 시 확정한 판매가 |
| `reservation_id` | BIGINT | FK → `reservation.reservation_id`, NULLABLE | 현재 이 좌석을 점유한 예매 |

**UNIQUE:** (`screening_id`, `row_no`, `column_no`)

회차 생성 시 상영관 유형의 `row_count × column_count` 좌석을 만들고 `base_price`를 각 좌석의 `price`에 복사한다. `reservation_id`가 `NULL`이면 현재 예매 가능한 좌석이다.

#### 8. `reservation`

예매 한 건의 회원, 상영 회차, 총액과 상태를 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `reservation_id` | BIGINT | PK, AUTO_INCREMENT | 예매 ID |
| `member_id` | BIGINT | FK → `member.member_id`, NOT NULL | 예매 회원 |
| `screening_id` | BIGINT | FK → `screening.screening_id`, NOT NULL | 예매한 상영 회차 |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT `CONFIRMED` | 새 예매는 `PENDING_PAYMENT`로 생성하고 승인 성공 시 `CONFIRMED`로 변경 |
| `reserved_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 예매 시각 |
| `cancelled_at` | TIMESTAMP(6) | NULLABLE | 취소 시각 |
| `total_price` | BIGINT | NOT NULL | 예매 당시 좌석 가격 합계 |
| `payment_order_id` | VARCHAR(64) | NULLABLE, UNIQUE | 토스에 주문번호로 전달하는 UUID |
| `expires_at` | TIMESTAMP(6) | NULLABLE | 새 예매의 결제 대기 만료 시각 |

한 예매가 여러 `screening_seat`을 점유할 수 있다. 취소 시 `status`와 `cancelled_at`을 변경하고 현재 점유 좌석의 `reservation_id`를 비우지만, `reservation_seat`의 이력은 유지한다.

#### 9. `reservation_seat`

예매 당시 선택한 좌석과 가격을 저장해 취소 후에도 예매 상세 이력을 보존한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `reservation_seat_id` | BIGINT | PK, AUTO_INCREMENT | 예매 좌석 이력 ID |
| `reservation_id` | BIGINT | FK → `reservation.reservation_id`, NOT NULL | 소속 예매 |
| `screening_seat_id` | BIGINT | FK → `screening_seat.screening_seat_id`, NOT NULL | 예매한 회차 좌석 |
| `price` | INT | NOT NULL | 예매 당시 좌석 가격 |
| `cancelled` | BOOLEAN | NOT NULL, DEFAULT FALSE | 결제 취소로 해당 좌석이 취소됐는지 표시 |

**UNIQUE:** (`reservation_id`, `screening_seat_id`)

`screening_seat.reservation_id`는 현재 점유 상태를 나타낸다. `reservation_seat`에는 예매 당시 좌석과 가격을 보존하고 좌석별 취소 여부를 기록한다.

#### 10. `theater_favorite`

회원이 영화관을 찜한 관계를 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `theater_favorite_id` | BIGINT | PK, AUTO_INCREMENT | 영화관 찜 ID |
| `member_id` | BIGINT | FK → `member.member_id`, NOT NULL | 찜한 회원 |
| `theater_id` | BIGINT | FK → `theater.theater_id`, NOT NULL | 찜한 영화관 |
| `created_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 찜한 시각 |

**UNIQUE:** (`member_id`, `theater_id`)

#### 11. `movie_favorite`

회원이 영화를 찜한 관계를 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `movie_favorite_id` | BIGINT | PK, AUTO_INCREMENT | 영화 찜 ID |
| `member_id` | BIGINT | FK → `member.member_id`, NOT NULL | 찜한 회원 |
| `movie_id` | BIGINT | FK → `movie.movie_id`, NOT NULL | 찜한 영화 |
| `created_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 찜한 시각 |

**UNIQUE:** (`member_id`, `movie_id`)

#### 12. `product`

모든 영화관에서 공통으로 제공하는 매점 상품과 가격을 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `product_id` | BIGINT | PK, AUTO_INCREMENT | 상품 ID |
| `name` | VARCHAR(100) | NOT NULL | 상품명 |
| `price` | INT | NOT NULL | 공통 판매가 |
| `description` | VARCHAR(500) | NULLABLE | 상품 설명 |
| `image_url` | VARCHAR(2048) | NULLABLE | 상품 이미지 주소 |
| `created_at` | TIMESTAMP(6) | NOT NULL, DEFAULT CURRENT_TIMESTAMP(6) | 등록 시각 |

지점별 메뉴 테이블은 두지 않고, 지점별 수량만 `theater_stock`에서 관리한다.

#### 13. `theater_stock`

한 영화관이 보유한 상품 한 종류의 현재 수량을 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `theater_stock_id` | BIGINT | PK, AUTO_INCREMENT | 재고 ID |
| `theater_id` | BIGINT | FK → `theater.theater_id`, NOT NULL | 재고를 보유한 영화관 |
| `product_id` | BIGINT | FK → `product.product_id`, NOT NULL | 상품 |
| `quantity` | INT | NOT NULL | 현재 수량 |
| `updated_at` | TIMESTAMP(6) | NOT NULL | 재고 변경 시각 |

**UNIQUE:** (`theater_id`, `product_id`)

엔티티는 `quantity >= 1`을 확인한다. 구매 시 재고 행을 잠그고 차감하며, 구매 후에도 최소 1개가 남아야 한다.

#### 14. `store_order`

회원이 특정 영화관 매점에서 진행한 구매 한 건을 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `store_order_id` | BIGINT | PK, AUTO_INCREMENT | 매점 구매 ID |
| `member_id` | BIGINT | FK → `member.member_id`, NOT NULL | 구매 회원 |
| `theater_id` | BIGINT | FK → `theater.theater_id`, NOT NULL | 구매 영화관 |
| `purchased_at` | TIMESTAMP(6) | NOT NULL | 구매 시각 |
| `status` | VARCHAR(30) | NOT NULL, DEFAULT `COMPLETED` | 새 주문은 `PENDING_PAYMENT`로 생성하고 승인 성공 시 `COMPLETED`로 변경 |
| `payment_order_id` | VARCHAR(64) | NULLABLE, UNIQUE | 토스에 주문번호로 전달하는 UUID |
| `expires_at` | TIMESTAMP(6) | NULLABLE | 새 주문의 결제 대기 만료 시각 |

#### 15. `store_order_item`

한 구매에 포함된 상품 한 종류의 수량과 구매 당시 단가를 저장한다.

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `store_order_item_id` | BIGINT | PK, AUTO_INCREMENT | 구매 상세 ID |
| `order_id` | BIGINT | FK → `store_order.store_order_id`, NOT NULL | 소속 구매 |
| `product_id` | BIGINT | FK → `product.product_id`, NOT NULL | 구매 상품 |
| `quantity` | INT | NOT NULL | 구매 수량 |
| `unit_price` | INT | NOT NULL | 구매 당시 상품 단가 |
| `cancelled_quantity` | INT | NOT NULL, DEFAULT 0 | 상품별 누적 취소 수량 |

**UNIQUE:** (`order_id`, `product_id`)

구매 합계는 각 상세의 `quantity × unit_price`를 합산한다.

#### 16. `payment`

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `payment_id` | BIGINT | PK, AUTO_INCREMENT | 내부 결제 ID |
| `target_type` | ENUM | NOT NULL | `RESERVATION` 또는 `STORE_ORDER` |
| `target_id` | BIGINT | NOT NULL | 예매 또는 매점 주문의 PK |
| `payment_order_id` | VARCHAR(64) | NOT NULL | 결제 대상에서 가져온 토스 주문번호 |
| `payment_key` | VARCHAR(200) | NOT NULL, UNIQUE | 토스 결제 키 |
| `amount` | BIGINT | NOT NULL | 최초 결제 요청 금액 |
| `balance_amount` | BIGINT | NOT NULL | 취소 후 남은 결제 금액 |
| `status` | VARCHAR(30) | NOT NULL | 결제 처리 상태 |
| `method` | VARCHAR(255) | NULLABLE | 결제 수단 |
| `approved_at` | DATETIME(6) | NULLABLE | 승인 시각 |
| `cancel_reason` | VARCHAR(200) | NULLABLE | 결제에 기록된 취소 사유 |

**UNIQUE** (`target_type`, `target_id`)

미확정 결제 복구 배치는 `status`에 선언한 `idx_payment_status`를 활용할 수 있다.

#### 17. `payment_cancellation`

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `payment_cancellation_id` | BIGINT | PK, AUTO_INCREMENT | 취소 이력 ID |
| `payment_id` | BIGINT | FK → `payment.payment_id`, NOT NULL | 취소 대상 결제 |
| `request_id` | VARCHAR(36) | NOT NULL | 결제별 취소 요청 식별자 |
| `cancel_reason` | VARCHAR(200) | NOT NULL | 취소 사유 |
| `amount` | BIGINT | NOT NULL | 이번 요청에서 취소할 금액 |
| `balance_before` | BIGINT | NOT NULL | 요청 직전 남은 결제 금액 |
| `full_cancellation` | BIT(1) | NOT NULL | 남은 금액 전체 취소 요청 여부 |
| `requested_at` | DATETIME(6) | NOT NULL | 취소 요청 시각 |
| `completed_at` | DATETIME(6) | NULLABLE | 취소 완료 시각 |
| `failed_at` | DATETIME(6) | NULLABLE | 취소 거절을 확인한 시각 |

**UNIQUE** (`payment_id`, `request_id`)

#### 18. `payment_cancellation_item`

| 컬럼 | 타입 | 제약 | 설명 |
| --- | --- | --- | --- |
| `payment_cancellation_id` | BIGINT | 복합 PK, FK → `payment_cancellation.payment_cancellation_id` | 소속 취소 요청 |
| `item_id` | BIGINT | 복합 PK | 매점 상품 ID 또는 상영 좌석 ID |
| `quantity` | INT | NOT NULL | 상품 취소 수량. 좌석은 1 |

### 관계 및 구현 규칙

| 관계 | 의미 |
| --- | --- |
| `theater` 1:N `auditorium` | 한 영화관에 여러 상영관 |
| `auditorium_type` 1:N `auditorium` | 같은 유형의 상영관이 좌석 규격과 기본 가격 공유 |
| `movie` 1:N `screening` | 한 영화에 여러 상영 회차 |
| `auditorium` 1:N `screening` | 한 상영관에 여러 상영 회차 |
| `screening` 1:N `screening_seat` | 회차별 직사각형 좌석 생성 |
| `screening` 1:N `reservation` | 한 회차에 여러 예매 |
| `member` 1:N `reservation` | 인증된 회원의 예매 소유권 연결 |
| `reservation` 1:N `screening_seat` | 현재 점유 좌석; 취소 후 연결 해제 |
| `reservation` 1:N `reservation_seat` | 예매 당시 좌석, 가격 이력 |
| `screening_seat` 1:N `reservation_seat` | 취소 후에도 남는 좌석별 예매 이력 |
| `member`, `theater` → `theater_favorite` | 회원, 영화관 찜 연결 |
| `member`, `movie` → `movie_favorite` | 회원, 영화 찜 연결 |
| `theater`, `product` → `theater_stock` | 지점별 공통 상품 재고 |
| `member`, `theater` → `store_order` | 회원의 지점별 매점 구매 |
| `store_order` 1:N `store_order_item` | 구매별 상품 상세 |
| `product` 1:N `store_order_item` | 상품별 구매 상세 |
| `reservation` 또는 `store_order` 1:0..1 `payment` | `target_type`과 `target_id`로 연결하는 논리 관계 |
| `payment` 1:0..N `payment_cancellation` | 한 결제에 여러 취소 요청을 기록 |
| `payment_cancellation` 1:0..N `payment_cancellation_item` | 요청별 상품/좌석을 기록 |

</details>

<details>
<summary> API 명세서 </summary>

## API 명세서


### 공통 규칙

- Base URL: `/api`
- 요청/응답 Content-Type: `application/json`
- 인증 방식: `Authorization: Bearer {accessToken}`
- 날짜: `YYYY-MM-DD`
- 날짜,시각: ISO 8601 형식의 `YYYY-MM-DDTHH:mm:ss`
- `로그인`은 유효한 Access Token이 필요하다는 뜻이며, `ADMIN`은 추가로 관리자 권한이 필요하다.

#### 성공 응답

```json
{
  "success": true,
  "code": "COMMON200",
  "message": "성공입니다.",
  "data": {}
}
```


#### 실패 응답

```json
{
  "success": false,
  "code": "COMMON400",
  "message": "잘못된 요청입니다."
}
```

| HTTP 상태 | 코드 | 의미                                |
| --- | --- |-----------------------------------|
| `400` | `COMMON400` | 요청 형식 또는 검증 실패                    |
| `401` | `TOKEN_NOT_EXIST401` | Access Token이 없음                  |
| `401` | `TOKEN_EXPIRED401` | Access Token이 만료됨                 |
| `401` | `TOKEN_INVALID401` | Access Token 형식/서명/Claim이 올바르지 않음 |
| `401` | `REFRESH_TOKEN_EXPIRED401` | Refresh Token이 만료됨 |
| `401` | `REFRESH_TOKEN_INVALID401` | Refresh Token 형식/서명/Claim이 올바르지 않거나 저장된 토큰과 일치하지 않음 |
| `403` | `ACCESS_DENIED403` | 필요한 권한이 없음                        |
| `500` | `COMMON500` | 처리되지 않은 서버 오류                     |

오류 응답의 `code`는 오류 식별자 뒤에 HTTP 상태 번호를 붙이는 형식으로 통일한다.
기존 `TOKEN_EXPIRED` 등의 응답 코드를 사용하는 클라이언트는 변경된 값을 기준으로 오류 분기를 수정해야 한다.

### API 목록

| 분류 | 기능 | Method | Endpoint | 인증 |
| --- | --- | --- | --- | --- |
| 인증 | 회원가입 | `POST` | `/api/auth/signup` | 불필요 |
| 인증 | 로그인 | `POST` | `/api/auth/login` | 불필요 |
| 관리자 | 관리자 권한 확인 | `GET` | `/api/admin/check` | ADMIN |
| 영화 | 영화 생성 | `POST` | `/api/movies` | ADMIN |
| 영화 | 영화 목록 조회 | `GET` | `/api/movies` | 불필요 |
| 영화 | 영화 상세 조회 | `GET` | `/api/movies/{movieId}` | 불필요 |
| 영화관 | 영화관 등록 | `POST` | `/api/theaters` | ADMIN |
| 영화관 | 영화관 목록 조회 | `GET` | `/api/theaters` | 불필요 |
| 영화관 | 영화관 상세 조회 | `GET` | `/api/theaters/{theaterId}` | 불필요 |
| 상영관 | 상영관 등록 | `POST` | `/api/theaters/{theaterId}/auditoriums` | ADMIN |
| 상영관 | 영화관별 상영관 조회 | `GET` | `/api/theaters/{theaterId}/auditoriums` | 불필요 |
| 상영 | 상영 회차 생성 | `POST` | `/api/screenings` | ADMIN |
| 상영 | 상영 회차 목록 조회 | `GET` | `/api/screenings` | 불필요 |
| 상영 | 상영 회차 상세 조회 | `GET` | `/api/screenings/{screeningId}` | 불필요 |
| 상영 | 회차별 좌석 조회 | `GET` | `/api/screenings/{screeningId}/seats` | 불필요 |
| 영화 찜 | 영화 찜 추가 | `POST` | `/api/movies/{movieId}/favorites` | 로그인 |
| 영화 찜 | 영화 찜 해제 | `DELETE` | `/api/movies/{movieId}/favorites` | 로그인 |
| 영화 찜 | 영화 찜 목록 조회 | `GET` | `/api/movies/favorites` | 로그인 |
| 영화관 찜 | 영화관 찜 추가 | `POST` | `/api/theaters/{theaterId}/favorites` | 로그인 |
| 영화관 찜 | 영화관 찜 해제 | `DELETE` | `/api/theaters/{theaterId}/favorites` | 로그인 |
| 영화관 찜 | 영화관 찜 목록 조회 | `GET` | `/api/theaters/favorites` | 로그인 |
| 예매 | 영화 예매 | `POST` | `/api/reservations` | 로그인 |
| 예매 | 영화 예매 취소 | `DELETE` | `/api/reservations/{reservationId}` | 로그인 |
| 매점 | 공통 매점 메뉴 조회 | `GET` | `/api/store/products` | 불필요 |
| 매점 | 영화관별 상품/재고 조회 | `GET` | `/api/theaters/{theaterId}/store/products` | 불필요 |
| 매점 | 영화관별 재고 등록/보충 | `PATCH` | `/api/theaters/{theaterId}/store/products/{productId}/stock` | ADMIN |
| 매점 | 매점 주문 생성 | `POST` | `/api/theaters/{theaterId}/store/orders` | 로그인 |
| 결제 | 결제 승인 | `POST` | `/api/payments/{targetType}/{targetId}/confirm` | 로그인 |
| 결제 | 결제 조회 | `GET` | `/api/payments/{targetType}/{targetId}` | 로그인 |
| 결제 | 전체 취소 | `POST` | `/api/payments/{targetType}/{targetId}/cancel` | 로그인 |
| 결제 | 부분 취소 | `POST` | `/api/payments/{targetType}/{targetId}/cancel/partial` | 로그인 |

### 상세 명세

#### 인증

<details>
<summary><code>POST</code> <code>/api/auth/signup</code> — 회원가입</summary>

- **인증:** 불필요
- **성공:** `201 Created`

#### 요청 예시

```json
{
  "email": "member@example.com",
  "name": "홍길동",
  "password": "password123"
}
```
#### Response

```json
{
  "success": true,
  "code": "COMMON201",
  "message": "생성되었습니다.",
  "data": {
    "memberId": 1,
    "email": "member@example.com",
    "name": "홍길동",
    "role": "USER"
  }
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `409` | `MEMBER_EMAIL409` | 이미 사용 중인 이메일 |

</details>

<details>
<summary><code>POST</code> <code>/api/auth/login</code> — 로그인</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `email` | String | O | 이메일 형식 |
| `password` | String | O | 빈 문자열 불가 |

```json
{
  "email": "member@example.com",
  "password": "password123"
}
```

```json
{
  "success": true,
  "code": "COMMON200",
  "message": "성공입니다.",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9..."
  }
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `401` | `AUTH401` | 이메일 또는 비밀번호가 올바르지 않음 |

</details>

#### 관리자

<details>
<summary><code>GET</code> <code>/api/admin/check</code> — 관리자 권한 확인</summary>

- **인증:** ADMIN
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

```json
{
  "success": true,
  "code": "COMMON200",
  "message": "성공입니다.",
  "data": "관리자 권한이 확인되었습니다."
}
```

</details>

#### 영화

<details>
<summary><code>POST</code> <code>/api/movies</code> — 영화 생성</summary>

- **인증:** ADMIN
- **성공:** `201 Created`

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `title` | String | O | 최대 200자 |
| `description` | String | X | 줄거리 |
| `durationMinutes` | Integer | O | 1 이상 32,767 이하 |
| `ageRating` | String | O | 최대 20자 |
| `releaseDate` | String | X | `YYYY-MM-DD` |
| `posterUrl` | String | X | 최대 2,048자 |

```json
{
  "title": "예시 영화",
  "description": "영화 줄거리",
  "durationMinutes": 120,
  "ageRating": "12세 이상 관람가",
  "releaseDate": "2026-09-16",
  "posterUrl": "https://example.com/poster.jpg"
}
```

**응답 `data`:** 요청한 영화 정보에 생성된 `movieId`를 더한 객체

```json
{
  "movieId": 1,
  "title": "예시 영화",
  "description": "영화 줄거리",
  "durationMinutes": 120,
  "ageRating": "12세 이상 관람가",
  "releaseDate": "2026-09-16",
  "posterUrl": "https://example.com/poster.jpg"
}
```

</details>

<details>
<summary><code>GET</code> <code>/api/movies</code> — 영화 목록 조회</summary>

- **인증:** 불필요
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

**응답 `data`:** 영화 객체 배열. `movieId` 오름차순으로 반환한다.

```json
[
  {
    "movieId": 1,
    "title": "예시 영화",
    "description": "영화 줄거리",
    "durationMinutes": 120,
    "ageRating": "12세 이상 관람가",
    "releaseDate": "2026-09-16",
    "posterUrl": "https://example.com/poster.jpg"
  }
]
```

</details>

<details>
<summary><code>GET</code> <code>/api/movies/{movieId}</code> — 영화 상세 조회</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `movieId` | Long | O | 영화 ID |

**응답 `data`:** 영화 객체

```json
{
  "movieId": 1,
  "title": "예시 영화",
  "description": "영화 줄거리",
  "durationMinutes": 120,
  "ageRating": "12세 이상 관람가",
  "releaseDate": "2026-09-16",
  "posterUrl": "https://example.com/poster.jpg"
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MOVIE404` | 존재하지 않는 영화 |

</details>

#### 영화관

<details>
<summary><code>POST</code> <code>/api/theaters</code> — 영화관 등록</summary>

- **인증:** ADMIN
- **성공:** `201 Created`

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `name` | String | O | 최대 100자 |
| `address` | String | O | 최대 255자 |

```json
{
  "name": "CGV 강남",
  "address": "서울특별시 강남구 예시로 1"
}
```

**응답 `data`:** `{ "theaterId": 1, "name": "CGV 강남", "address": "서울특별시 강남구 예시로 1" }`

</details>

<details>
<summary><code>GET</code> <code>/api/theaters</code> — 영화관 목록 조회</summary>

- **인증:** 불필요
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

**응답 `data`:** 영화관 객체 배열. `theaterId` 오름차순으로 반환한다.

```json
[
  {
    "theaterId": 1,
    "name": "CGV 강남",
    "address": "서울특별시 강남구 예시로 1"
  }
]
```

</details>

<details>
<summary><code>GET</code> <code>/api/theaters/{theaterId}</code> — 영화관 상세 조회</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID |

**응답 `data`:** `{ "theaterId": 1, "name": "CGV 강남", "address": "서울특별시 강남구 예시로 1" }`

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `THEATER404` | 존재하지 않는 영화관 |

</details>

#### 상영관

<details>
<summary><code>POST</code> <code>/api/theaters/{theaterId}/auditoriums</code> — 상영관 등록</summary>

- **인증:** ADMIN
- **성공:** `201 Created`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID, 양수 |

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `name` | String | O | 최대 50자 |
| `kind` | String | O | `GENERAL`, `IMAX`, `FOUR_DX` |

```json
{
  "name": "1관",
  "kind": "GENERAL"
}
```

**응답 `data`:**

```json
{
  "auditoriumId": 1,
  "name": "1관",
  "kind": "GENERAL",
  "category": "GENERAL",
  "rowCount": 8,
  "columnCount": 8,
  "totalSeats": 64
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `THEATER404` | 존재하지 않는 영화관 |
| `404` | `AUDITORIUM_TYPE404` | 존재하지 않는 상영관 유형 |

</details>

<details>
<summary><code>GET</code> <code>/api/theaters/{theaterId}/auditoriums</code> — 영화관별 상영관 조회</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID |

**응답 `data`:** 상영관 객체 배열. `auditoriumId` 오름차순으로 반환한다.

```json
[
  {
    "auditoriumId": 1,
    "name": "1관",
    "kind": "GENERAL",
    "category": "GENERAL",
    "rowCount": 8,
    "columnCount": 8,
    "totalSeats": 64
  }
]
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `THEATER404` | 존재하지 않는 영화관 |

</details>

#### 상영 회차와 좌석

<details>
<summary><code>POST</code> <code>/api/screenings</code> — 상영 회차 생성</summary>

- **인증:** ADMIN
- **성공:** `201 Created`

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `movieId` | Long | O | 양수 |
| `auditoriumId` | Long | O | 양수 |
| `startsAt` | String | O | `YYYY-MM-DDTHH:mm:ss` |

```json
{
  "movieId": 1,
  "auditoriumId": 1,
  "startsAt": "2026-10-01T14:00:00"
}
```

종료 시각은 영화의 러닝타임으로 계산하고, 생성과 함께 상영관 규격만큼 회차 좌석을 만든다.

**응답 `data`:**

```json
{
  "screeningId": 1,
  "movieId": 1,
  "movieTitle": "예시 영화",
  "theaterId": 1,
  "theaterName": "CGV 강남",
  "auditoriumId": 1,
  "auditoriumName": "1관",
  "auditoriumKind": "GENERAL",
  "startsAt": "2026-10-01T14:00:00",
  "endsAt": "2026-10-01T16:00:00",
  "totalSeats": 64
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MOVIE404` | 존재하지 않는 영화 |
| `404` | `AUDITORIUM404` | 존재하지 않는 상영관 |
| `409` | `SCREENING409` | 같은 상영관의 다른 회차와 상영 시간이 겹침 |
| `500` | `MOVIE_DURATION500` | 저장된 영화의 상영 시간이 올바르지 않음 |
| `500` | `AUDITORIUM_CONFIG500` | 저장된 상영관 좌석 규격이 올바르지 않음 |
| `500` | `TICKET_PRICE_CONFIG500` | 영화표 가격 설정이 없거나 올바르지 않음 |

</details>

<details>
<summary><code>GET</code> <code>/api/screenings</code> — 상영 회차 목록 조회</summary>

- **인증:** 불필요
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

**응답 `data`:** 상영 회차 객체 배열. `startsAt`, `screeningId` 오름차순으로 반환한다.

</details>

<details>
<summary><code>GET</code> <code>/api/screenings/{screeningId}</code> — 상영 회차 상세 조회</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `screeningId` | Long | O | 상영 회차 ID |

**응답 `data`:** 상영 회차 생성 응답과 같은 구조

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `SCREENING404` | 존재하지 않는 상영 회차 |

</details>

<details>
<summary><code>GET</code> <code>/api/screenings/{screeningId}/seats</code> — 회차별 좌석 조회</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `screeningId` | Long | O | 상영 회차 ID |

**응답 `data`:** 행/열 순으로 정렬된 좌석 배열

```json
[
  {
    "screeningSeatId": 1,
    "rowNo": 1,
    "columnNo": 1,
    "price": 14000,
    "available": true
  }
]
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `SCREENING404` | 존재하지 않는 상영 회차 |

</details>

#### 영화 찜

<details>
<summary><code>POST</code> <code>/api/movies/{movieId}/favorites</code> — 영화 찜 추가</summary>

- **인증:** 로그인
- **성공:** `201 Created`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `movieId` | Long | O | 영화 ID, 양수 |

**응답 `data`:** `{ "movieFavoriteId": 1, "movieId": 1 }`

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MEMBER404` | 로그인한 회원을 찾을 수 없음 |
| `404` | `MOVIE404` | 존재하지 않는 영화 |
| `409` | `MOVIE_FAVORITE409` | 이미 찜한 영화 |

</details>

<details>
<summary><code>DELETE</code> <code>/api/movies/{movieId}/favorites</code> — 영화 찜 해제</summary>

- **인증:** 로그인
- **성공:** `200 OK`, `data` 없음

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `movieId` | Long | O | 영화 ID, 양수 |

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MOVIE_FAVORITE404` | 해당 회원의 영화 찜이 존재하지 않음 |

</details>

<details>
<summary><code>GET</code> <code>/api/movies/favorites</code> — 영화 찜 목록 조회</summary>

- **인증:** 로그인
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

**응답 `data`:** 최근 찜한 순서의 영화 객체 배열

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MEMBER404` | 로그인한 회원을 찾을 수 없음 |

</details>

#### 영화관 찜

<details>
<summary><code>POST</code> <code>/api/theaters/{theaterId}/favorites</code> — 영화관 찜 추가</summary>

- **인증:** 로그인
- **성공:** `201 Created`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID, 양수 |

**응답 `data`:** `{ "theaterFavoriteId": 1, "theaterId": 1 }`

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MEMBER404` | 로그인한 회원을 찾을 수 없음 |
| `404` | `THEATER404` | 존재하지 않는 영화관 |
| `409` | `THEATER_FAVORITE409` | 이미 찜한 영화관 |

</details>

<details>
<summary><code>DELETE</code> <code>/api/theaters/{theaterId}/favorites</code> — 영화관 찜 해제</summary>

- **인증:** 로그인
- **성공:** `200 OK`, `data` 없음

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID, 양수 |

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `THEATER_FAVORITE404` | 해당 회원의 영화관 찜이 존재하지 않음 |

</details>

<details>
<summary><code>GET</code> <code>/api/theaters/favorites</code> — 영화관 찜 목록 조회</summary>

- **인증:** 로그인
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

**응답 `data`:** 최근 찜한 순서의 영화관 객체 배열

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `MEMBER404` | 로그인한 회원을 찾을 수 없음 |

</details>

#### 예매

<details>
<summary><code>POST</code> <code>/api/reservations</code> — 영화 예매</summary>

- **인증:** 로그인
- **성공:** `201 Created`

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `screeningId` | Long | O | 상영 회차 ID, 양수 |
| `screeningSeatIds` | Long[] | O | 하나 이상의 서로 다른 좌석 ID |

```json
{
  "screeningId": 1,
  "screeningSeatIds": [1, 2]
}
```

**응답 `data`:**

```json
{
  "reservationId": 1,
  "screeningId": 1,
  "status": "PENDING_PAYMENT",
  "reservedAt": "2026-09-28T16:30:00",
  "screeningSeatIds": [1, 2],
  "totalPrice": 28000,
  "expiresAt": "2026-09-28T16:40:00",
  "paymentOrderId": "32e8f20d-a429-4775-b904-0fb91f8994d5"
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `400` | `COMMON400` | 좌석 ID가 중복되었거나 좌석 목록이 올바르지 않음 |
| `404` | `MEMBER404` | 로그인한 회원을 찾을 수 없음 |
| `404` | `SCREENING404` | 존재하지 않는 상영 회차 |
| `404` | `SEAT404` | 선택한 좌석이 해당 상영 회차에 존재하지 않음 |
| `409` | `SEAT409` | 이미 예매된 좌석 |
| `409` | `SCREENING_STARTED409` | 이미 시작된 상영 회차 |

</details>

<details>
<summary><code>DELETE</code> <code>/api/reservations/{reservationId}</code> — 영화 예매 취소</summary>

- **인증:** 로그인
- **성공:** `200 OK`, `data` 없음

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `reservationId` | Long | O | 예매 ID, 양수 |

결제 대기 중인 예매를 취소하면 현재 좌석 점유를 해제하고 좌석과 가격 이력을 보존한다. 승인된 결제가 있는 예매는 결제 취소 API를 사용한다.

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `403` | `RESERVATION403` | 로그인한 회원의 예매가 아님 |
| `404` | `RESERVATION404` | 존재하지 않는 예매 |
| `409` | `RESERVATION409` | 이미 취소된 예매 |
| `409` | `RESERVATION_CLOSED409` | 상영이 시작되어 취소할 수 없음 |
| `409` | `RESERVATION_PAYMENT409` | 결제 진행 중이거나 결제 취소 API로 처리해야 하는 예매 |

</details>

#### 매점

<details>
<summary><code>GET</code> <code>/api/store/products</code> — 공통 매점 메뉴 조회</summary>

- **인증:** 불필요
- **요청 본문, 파라미터:** 없음
- **성공:** `200 OK`

**응답 `data`:** `productId` 오름차순의 상품 배열

```json
[
  {
    "productId": 1,
    "name": "고소팝콘",
    "price": 7000,
    "description": "고소한 팝콘",
    "imageUrl": "https://example.com/popcorn.jpg"
  }
]
```

</details>

<details>
<summary><code>GET</code> <code>/api/theaters/{theaterId}/store/products</code> — 영화관별 상품/재고 조회</summary>

- **인증:** 불필요
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID, 양수 |

**응답 `data`:** 상품 ID 오름차순의 상품/재고 배열

```json
[
  {
    "productId": 1,
    "name": "고소팝콘",
    "price": 7000,
    "description": "고소한 팝콘",
    "imageUrl": "https://example.com/popcorn.jpg",
    "quantity": 20
  }
]
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `404` | `THEATER404` | 존재하지 않는 영화관 |

</details>

<details>
<summary><code>PATCH</code> <code>/api/theaters/{theaterId}/store/products/{productId}/stock</code> — 재고 등록/보충</summary>

- **인증:** ADMIN
- **성공:** `200 OK`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 영화관 ID, 양수 |
| `productId` | Long | O | 상품 ID, 양수 |

| Request Body | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `quantity` | Integer | O | 현재 재고에 추가할 양수 수량 |

```json
{
  "quantity": 10
}
```

**응답 `data`:** 보충 후 수량을 포함한 상품/재고 객체

```json
{
  "productId": 1,
  "name": "고소팝콘",
  "price": 7000,
  "description": "고소한 팝콘",
  "imageUrl": "https://example.com/popcorn.jpg",
  "quantity": 30
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `400` | `COMMON400` | 추가할 재고 수량이 올바르지 않음 |
| `404` | `THEATER404` | 존재하지 않는 영화관 |
| `404` | `PRODUCT404` | 존재하지 않는 매점 상품 |

</details>

<details>
<summary><code>POST</code> <code>/api/theaters/{theaterId}/store/orders</code> — 매점 상품 구매</summary>

- **인증:** 로그인
- **성공:** `201 Created`

| Path Parameter | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `theaterId` | Long | O | 구매 영화관 ID, 양수 |

| Request Body | 타입 | 필수 | 제약 |
| --- | --- | --- | --- |
| `items` | Object[] | O | 하나 이상의 상품, 같은 `productId` 중복 불가 |
| `items[].productId` | Long | O | 상품 ID, 양수 |
| `items[].quantity` | Integer | O | 구매 수량, 양수 |

```json
{
  "items": [
    {
      "productId": 1,
      "quantity": 2
    }
  ]
}
```

**응답 `data`:**

```json
{
  "orderId": 1,
  "memberId": 1,
  "theaterId": 1,
  "purchasedAt": "2026-09-28T16:40:00",
  "items": [
    {
      "productId": 1,
      "name": "고소팝콘",
      "quantity": 2,
      "unitPrice": 7000
    }
  ],
  "totalPrice": 14000,
  "status": "PENDING_PAYMENT",
  "expiresAt": "2026-09-28T16:50:00",
  "paymentOrderId": "6765bbad-08cb-4e41-9603-0c1046120321"
}
```

**오류 코드**

| HTTP Status | 코드 | 상황 |
| --- | --- | --- |
| `400` | `COMMON400` | 요청에 같은 상품 ID가 중복됨 |
| `404` | `MEMBER404` | 로그인한 회원을 찾을 수 없음 |
| `404` | `THEATER404` | 존재하지 않는 영화관 |
| `404` | `PRODUCT404` | 존재하지 않는 매점 상품 |
| `404` | `THEATER_STOCK404` | 해당 영화관에 상품 재고가 없음 |
| `409` | `STORE_STOCK409` | 구매 가능한 재고가 부족함 |

</details>

#### 결제

모든 결제 API는 로그인한 회원 본인의 예매나 매점 주문에 대해 호출한다. 성공하면 `200 OK`와 공통 응답의 `data`로 결제 정보를 반환한다.

| 경로 변수 | 값 |
| --- | --- |
| `targetType` | `RESERVATION` 또는 `STORE_ORDER` |
| `targetId` | 예매 응답의 `reservationId` 또는 매점 주문 응답의 `orderId`에 해당하는 양의 정수 |

<details>
<summary>결제 승인 / 조회 / 전체 취소 / 부분 취소 상세</summary>

**승인 `POST /api/payments/{targetType}/{targetId}/confirm`**

토스 인증 성공 URL의 `orderId`를 본문의 `paymentOrderId`로 전달한다. `amount`는 생성 응답의 `totalPrice`와 일치해야 한다.

```json
{
  "paymentKey": "sandbox-payment-key",
  "paymentOrderId": "6765bbad-08cb-4e41-9603-0c1046120321",
  "amount": 14000
}
```

**조회 `GET /api/payments/{targetType}/{targetId}`**

요청 본문 없이 호출한다. 저장된 결제를 반환하며, 승인 또는 취소 결과가 미확정이면 토스 API로 결과를 확인한다.

**전체 취소 `POST /api/payments/{targetType}/{targetId}/cancel`**

남은 결제 금액을 모두 취소한다. `cancelReason`은 공백을 제외한 내용이 있어야 하며 최대 200자다.

```json
{ "cancelReason": "주문 취소" }
```

**부분 취소 `POST /api/payments/{targetType}/{targetId}/cancel/partial`**

매점은 `items`에 상품 ID와 수량을, 예매는 `screeningSeatIds`에 상영 좌석 ID를 전달한다. 서버가 취소 금액을 계산한다. `cancelReason`은 전체 취소와 같은 규칙을 따르고, 동일 요청을 재시도할 때는 같은 UUID `requestId`와 요청 내용을 사용한다. 이미 실패로 확정한 부분 취소를 같은 ID와 내용으로 다시 보내면 기존 거절 결과를 반환한다. 새 취소에는 새 ID를 사용한다.

매점 주문

```json
{
  "requestId": "d057624a-2a93-4929-a215-da7bb0b9b778",
  "cancelReason": "상품 일부 취소",
  "items": [{ "productId": 1, "quantity": 1 }]
}
```

영화 예매

```json
{
  "requestId": "b49bca55-4a68-4c8f-a316-5d3c45f75f36",
  "cancelReason": "예매 좌석 일부 취소",
  "screeningSeatIds": [1]
}
```

**공통 응답 `data` 예시**

```json
{
  "targetType": "STORE_ORDER",
  "targetId": 1,
  "paymentOrderId": "6765bbad-08cb-4e41-9603-0c1046120321",
  "paymentKey": "sandbox-payment-key",
  "status": "PARTIALLY_CANCELLED",
  "amount": 14000,
  "balanceAmount": 7000,
  "method": "카드",
  "approvedAt": "2026-09-28T07:41:00Z",
  "cancelReason": "상품 일부 취소"
}
```

| HTTP 상태 | 코드 | 상황 |
| --- | --- | --- |
| `400` | `PAYMENT_AMOUNT400` | 승인 요청 금액이 서버에 저장된 금액과 다름 |
| `400` | `PAYMENT_FAILED400` | 토스에서 결제 승인을 거절함 |
| `400` | `PAYMENT_CANCEL400` | 취소 대상 또는 수량이 올바르지 않음 |
| `400` | `PAYMENT_CANCEL_REJECTED400` | 토스의 취소 거절이 확인됐거나 실패한 부분 취소를 같은 내용으로 재시도함 |
| `403` | `PAYMENT403` | 본인의 결제 대상이 아님 |
| `404` | `PAYMENT_TARGET404` / `PAYMENT404` | 결제 대상 또는 결제 기록을 찾을 수 없음 |
| `409` | `PAYMENT_TARGET409` / `PAYMENT_CANCEL409` | 현재 상태나 기한상 승인 또는 취소를 진행할 수 없음 |
| `409` | `PAYMENT_REQUEST409` / `PAYMENT_CANCEL_REQUEST409` | 승인 정보가 일치하지 않거나 같은 취소 요청 ID에 다른 내용이 전달됨 |
| `409` | `PAYMENT_PENDING409` | 승인 또는 취소 결과를 결제 조회로 확인해야 함 |
| `502` | `PAYMENT_GATEWAY502` | 토스 응답을 확인할 수 없어 결제 조회가 필요함 |

</details>

</details>

---

<details>
<summary>2주차 미션</summary>

## DB 모델링과 API 구현에서 내린 결정

이 프로젝트는 한 영화관 지점에 일반관과 특별관이 함께 있고, 같은 유형의 상영관은 좌석 규격이 같다는 조건에서 출발했다. 좌석은 통로나 빈칸이 없는 직사각형이며, 취소된 예매는 취소 여부만 남기고 좌석 상세 이력은 보관하지 않는다. 아래에는 현재 코드의 선택과 그 대안을 함께 기록했다.

### 영화관 지점, 실제 상영관, 상영관 유형을 분리

`Theater`는 CGV 지점, `Auditorium`은 지점 안의 1관, 2관 같은 공간, `AuditoriumType`은 `GENERAL`, `IMAX`, `FOUR_DX` 종류와 좌석 행/열 수를 나타낸다. 유형의 종류와 일반/특별 분류는 `AuditoriumKind` enum에 고정하고, 공통 좌석 규격은 유형 테이블에 둔다.

영화관 지점에 `type` 컬럼 하나를 두는 방법도 생각할 수 있지만, 한 지점에 여러 종류의 상영관이 동시에 존재한다는 요구사항을 표현하지 못한다. 반대로 각 상영관에 종류와 행/열 수를 모두 저장하면 같은 유형의 좌석 규격이 상영관마다 달라질 수 있다. 그래서 지점, 공간, 공통 유형을 각각 분리했다. 현재 유형별 기본 규격은 애플리케이션 시작 시 8행 × 8열로 등록한다.

### 영화 정보와 상영 회차를 분리

`Movie`는 제목, 러닝타임 같은 작품 정보이고, `Screening`은 영화가 어느 상영관에서 언제 상영되는지를 나타낸다. 영화에 `상영 중` 같은 상태값만 추가하는 대안으로는 같은 영화의 여러 상영 시간과 상영관, 회차별 좌석 현황을 표현할 수 없다. 따라서 예매의 기준은 영화 ID가 아니라 상영 회차 ID다.

같은 상영관, 시작 시각의 중복은 `(auditorium_id, starts_at)` 유니크 제약으로 막고, 시작 시각이 달라도 상영 구간이 겹치는지는 서비스에서 확인한다. 다만 현재 구현은 겹침을 조회한 뒤 회차를 저장하므로, **동시에 두 회차를 등록할 때 둘 다 검사를 통과하는 경쟁 상황**까지 막지는 못한다. 이 보장이 필요해지면 상영관 행 잠금 등으로 등록 과정을 직렬화해야 한다.

### 회차마다 좌석을 생성하고 가격을 확정

`ScreeningSeat`에 회차 ID, 행/열 번호, 가격을 저장한다. 회차를 만들 때 상영관 유형의 `row_count × column_count`만큼 좌석을 생성하고 `(screening_id, row_no, column_no)` 유니크 제약으로 같은 좌표의 중복을 막는다.

상영관이나 유형에 `Seat` 원본 테이블을 두고 회차별 점유 정보만 연결하는 대안도 있었다. 하지만 현재 좌석에는 통로, 빈칸이나 독립적으로 관리할 속성이 없고, 모든 좌표가 직사각형으로 생성된다. 별도 원본 좌석과 이를 참조하는 테이블을 유지하기보다 회차별 좌석 한 행에서 가격과 예매 가능 여부를 조회하는 편이 단순했다. 대신 같은 좌표가 회차마다 반복 저장되는 비용은 받아들였다.

현재 가격은 유형에 따라 일반관 14,000원, IMAX, 4DX 18,000원으로 계산해 좌석 생성 시 저장하고 이후 변경하지 않는다. 가격을 예매 요청에서 받거나 조회할 때마다 다시 계산하면 서버의 가격 규칙과 실제 예매 가격이 달라질 수 있다. 나중에 뒤쪽 행 할증이 필요하면 좌석을 생성할 때 행 번호를 이용해 가격을 계산할 수 있다.

### 좌석의 현재 점유와 예매 취소 이력을 분리

`ScreeningSeat.reservation_id`가 `NULL`이면 빈 좌석이고, 값이 있으면 해당 예매가 현재 점유한 좌석이다. 별도의 `BOOKED` 상태 컬럼을 두면 같은 점유 정보를 두 곳에 저장해야 하므로 사용하지 않았다. 하나의 `Reservation`을 여러 좌석이 참조해 다좌석 예매를 표현한다.

처음에는 예매와 좌석의 연결, 당시 가격을 기록하는 `reservation_seat` 테이블도 고려했다. 이 방식은 취소 후에도 어떤 좌석을 예매했는지 보존할 수 있지만, 현재 요구사항에는 **취소 여부만 확인하면 되고 취소된 예매의 좌석 상세 조회는 필요하지 않다**. 그래서 연결 테이블을 제거했다. 취소 시 `Reservation.status`와 `cancelled_at`을 남기고, 해당 예매가 점유한 좌석의 `reservation_id`를 비운다. 그 좌석은 다시 예매할 수 있지만, 취소된 예매의 좌석, 금액 상세는 복원할 수 없다. 영수증이나 상세 이력 요구가 생기면 별도 이력 모델을 다시 검토해야 한다.

### 단일 대리키와 복합 유니크 제약을 함께 사용

각 테이블의 PK는 단일 `BIGINT` 대리키이며, FK는 PK에 포함하지 않는 비식별 관계다. `(member_id, movie_id)` 같은 복합 PK를 사용하면 연결 행 자체를 단일 ID로 참조하거나 다른 속성을 추가할 때 식별자가 길어진다. 대신 `movie_favorite`, `theater_favorite`, `theater_stock`, `store_order_item`에는 업무상 중복되면 안 되는 컬럼 조합의 복합 유니크 제약을 두었다. 단일 PK를 사용해도 중복 방지 규칙은 유지된다.

JPA 연관관계는 필요한 자식 쪽의 단방향 `@ManyToOne(fetch = LAZY)`를 기본으로 했다. 모든 부모에 양방향 컬렉션을 두는 대안은 탐색하기 편하지만, 컬렉션과 FK를 함께 관리해야 한다. 현재 조회는 Repository로 필요한 자식을 찾고, 연관 객체가 함께 필요한 화면에서는 `@EntityGraph`를 지정하는 방식으로 처리한다.

### 예매와 매점 구매는 행 잠금과 트랜잭션으로 처리

예매 서비스는 요청 좌석 ID의 중복을 검사한 뒤 ID 순서대로 좌석 행에 쓰기 잠금을 건다. 모두 빈 좌석인지 확인하고 예매 생성과 좌석 점유를 한 트랜잭션으로 처리한다. 잠금 없이 빈 좌석을 조회하기만 하면 두 요청이 동시에 같은 좌석을 비어 있다고 판단할 수 있다. 취소도 예매와 **현재 그 예매가 점유한 좌석**을 잠근 뒤 좌석 해제와 상태 변경을 함께 처리한다.

매점 상품은 모든 지점이 공유하는 `Product`에 두고, 지점별 수량만 `TheaterStock`에 둔다. 지점마다 상품을 별도로 만들면 공통 메뉴와 가격을 중복 관리해야 하고, 매점에 별도 속성이 없어 지점당 `Store` 테이블도 두지 않았다. `(theater_id, product_id)` 유니크 제약으로 지점, 상품당 재고를 하나로 제한한다. 구매할 때는 재고 행을 상품 ID 순서로 잠그고, 구매 후에도 최소 1개가 남는지 확인한다. `StoreOrderItem.unit_price`에는 구매 당시 상품 가격을 복사해 이후 상품 가격이 달라져도 구매 금액이 바뀌지 않게 했다.

### API에는 요청/응답 DTO와 공통 응답 형식을 사용

영화관, 영화, 회차를 `/api/theaters`, `/api/movies`, `/api/screenings`로 나누고, 회차의 좌석은 `/api/screenings/{screeningId}/seats`, 영화관 매점 구매는 `/api/theaters/{theaterId}/store/orders`처럼 소속 자원이 드러나도록 배치했다. 엔티티를 그대로 응답하는 대신 DTO를 사용해 API 계약이 JPA 연관관계나 테이블 변경에 직접 묶이지 않도록 했다.

응답은 `ApiResponse`의 `success`, `code`, `message`, `data`로 통일하고, 서비스의 `CustomException`은 `ErrorCode`와 전역 예외 처리기에서 HTTP 상태와 메시지로 변환한다. 엔드포인트마다 다른 성공, 오류 JSON을 직접 만드는 대안보다 클라이언트가 공통으로 처리하기 쉽다.

현재 인증 기능은 없어서 찜 API는 임시로 `memberId` 쿼리 파라미터를 받고, 구매 API는 요청의 회원 ID를 사용한다. 예매는 회원을 연결하지 않고 생성하며 `reservation.member_id`도 nullable이다. 따라서 **예매 소유자 확인이나 인증된 회원 기반 권한 검사가 완성된 API라고 볼 수는 없다.** 인증을 추가할 때 요청의 회원 ID 대신 인증 정보를 사용하고 예매 소유권 정책을 정해야 한다.

현재 영화관 생성은 기존 상품의 재고 행을 만들지만 일반관/특별관을 각각 하나 이상 생성하지는 않는다. 또한 새 상품을 기존 모든 지점의 재고에 반영하는 흐름도 아직 없다. 두 조건은 DB의 FK나 유니크 제약만으로 보장되지 않으므로 등록 흐름을 확장할 때 함께 처리해야 한다.

---

## 세션 중간중간에 있었던 ❓ 질문에 답하기

### Dirty Checking과 UPDATE

> Dirty Checking으로 인한 UPDATE는 변경 여부와 상관없이 모든 컬럼을 업데이트합니다. 개선이 필요할까요? 개선한다면 어떤 방법이 있을까요?

Dirty Checking은 변경된 엔티티를 찾는 과정입니다. **값이 바뀌지 않았다면 `UPDATE` 자체가 실행되지 않습니다.** 다만 Hibernate는 기본적으로 변경된 엔티티의 `UPDATE` 문에 변경되지 않은 컬럼도 함께 포함합니다.

실제로 불필요한 컬럼 갱신이 성능 문제를 일으킨다면 `@DynamicUpdate`로 변경된 컬럼만 갱신할 수 있습니다. 대신 변경 조합마다 SQL이 달라져 SQL 재사용과 JDBC 배치 효율이 떨어질 수 있으므로, 먼저 실행 SQL과 성능을 확인하는 편이 좋습니다. 동시 수정 충돌은 별개의 문제이므로 필요하면 `@Version`으로 낙관적 락을 적용합니다.

### flush가 발생하는 시점

> flush의 발생하는 시점은 언제일까요?

- `em.flush()`  직접 호출
- 트랜잭션 commit 시
- JPQL 쿼리 실행 직전

기본 `AUTO` 모드에서는 직접 `flush()`를 호출할 때와 트랜잭션 커밋 전에 변경 사항이 DB로 전송됩니다. JPQL/HQL 쿼리 직전에는 **그 쿼리 결과에 미반영 변경 사항이 영향을 줄 수 있을 때** 자동으로 flush합니다. 따라서 모든 JPQL 실행 전에 반드시 flush하는 것은 아닙니다. `EntityManager`의 네이티브 SQL 쿼리 실행 전에도 자동 flush가 일어날 수 있습니다.

flush는 SQL을 실행해 영속성 컨텍스트와 DB를 동기화하는 과정이며, **트랜잭션 커밋은 아닙니다.** flush 후에도 롤백하면 변경 사항은 취소됩니다. `COMMIT` 같은 flush 모드에서는 쿼리 전 자동 flush 동작이 달라집니다.

### 영속성 컨텍스트와 트랜잭션의 관계

> 영속성 컨텍스트와 엔티티 매니저, 엔티티 매니저와 트랜잭션은 항상 1:1로 대응할까요?

직접 생성한 `EntityManager`는 각각 별도의 영속성 컨텍스트를 가집니다. 하지만 주입받은 `EntityManager`가 공유 프록시라면 같은 참조가 트랜잭션마다 다른 실제 `EntityManager`와 영속성 컨텍스트에 접근할 수 있습니다. 컨테이너 관리 방식에서는 같은 트랜잭션과 영속성 단위에 속한 여러 `EntityManager` 참조가 하나의 영속성 컨텍스트를 공유할 수도 있습니다.

`EntityManager`와 트랜잭션도 항상 1:1은 아닙니다. 확장 영속성 컨텍스트나 직접 관리하는 `EntityManager`는 여러 트랜잭션에 걸쳐 살아 있을 수 있고, 한 JTA 트랜잭션에는 여러 `EntityManager`가 참여할 수 있습니다.

### 양방향 매핑

> 양방향 매핑이 항상 좋을까요?

항상 좋지는 않습니다. 양방향 매핑은 양쪽에서 연관 객체를 탐색해야 할 때 편리하지만, 두 객체의 관계를 함께 맞춰야 하는 관리 부담이 생깁니다. DB의 외래 키는 **연관 관계의 주인 쪽**이 관리하므로, 반대쪽 컬렉션만 바꾸면 DB 관계가 변경되지 않습니다. 한쪽 방향으로만 조회한다면 단방향 매핑이 더 단순하고, 양방향이 필요하다면 연관 관계를 설정하는 메서드에서 양쪽 값을 함께 갱신하는 편이 좋습니다.

### PK 참조와 UUID 참조

> PK 참조 vs UUID 참조

| 비교 기준 | 숫자 PK 참조 | UUID 참조 |
| --- | --- | --- |
| 대표 타입 | `BIGINT` | `UUID`, `BINARY(16)` 등 |
| 저장 공간 | 보통 8바이트로 작음 | 바이너리 기준 16바이트로 더 큼 |
| 생성 방식 | 주로 DB의 Identity, Sequence 사용 | 애플리케이션에서 분산 생성 가능 |
| 인덱스, 조인 | 인덱스가 작고 비교 비용이 낮음 | 인덱스와 외래 키가 커져 상대적으로 비용이 증가함 |
| 삽입 성능 | 순차 증가 값은 인덱스 지역성이 좋음 | 랜덤 UUID v4는 지역성이 낮고, 시간 순 UUID v7은 이를 개선함 |
| 외부 노출 | 값이 짧고 다루기 쉽지만 순서를 추측하기 쉬움 | 식별자를 추측하기 어렵지만 접근 권한 검증을 대신하지는 못함 |
| 적합한 경우 | 단일 DB 중심 시스템, 내부 연관관계 | 분산 시스템, 클라이언트 선발급, 시스템 간 데이터 병합 |

두 방식은 반드시 하나만 선택해야 하는 관계가 아닙니다. **내부 관계는 숫자 PK로 연결하고, 외부 API나 시스템 간 교환에는 별도의 UUID를 쓰는 방식**도 가능합니다. UUID 자체를 PK로 삼을 수도 있으며, 선택 기준은 식별자를 어디에서 생성하고 공유해야 하는지와 조회 및 저장 비용입니다.

### `mappedBy` 없는 양방향 매핑

> mappedBy 없이, 양쪽 모두에 @JoinColumn을 걸면 어떻게 될까요?

`mappedBy`가 없으면 Hibernate는 양쪽을 하나의 양방향 관계로 연결하지 못하고, **각각 별개의 단방향 연관관계이자 연관관계의 주인**으로 해석합니다. 매핑 방식에 따라 외래 키나 조인 테이블이 중복으로 생성될 수 있으며, 한쪽을 변경해도 다른 쪽의 관계가 자동으로 맞춰지지 않아 서로 다른 데이터를 가리킬 수 있습니다.

양쪽 `@JoinColumn`이 같은 DB 컬럼을 가리키면 하나의 컬럼에 두 매핑이 쓰기를 시도해 중복 컬럼 매핑 오류가 발생할 수도 있습니다. 한쪽에 `insertable = false, updatable = false`를 지정하면 쓰기 충돌은 피할 수 있지만, 정상적인 양방향 매핑을 대신하는 방법은 아닙니다.

양방향 관계에서는 **한쪽만 연관관계의 주인**으로 정해야 합니다. 외래 키를 관리하는 쪽에 `@JoinColumn`을 두고, 반대쪽에는 주인 엔티티의 필드명을 가리키는 `mappedBy`를 사용합니다.

```java
// 연관관계의 주인
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "team_id")
private Team team;

// 연관관계의 반대쪽
@OneToMany(mappedBy = "team")
private List<Member> members = new ArrayList<>();
```

### 프록시란?

> Proxy란?

**Proxy**는 실제 객체를 대신해 먼저 놓이는 대리 객체입니다. Hibernate는 지연 로딩 대상 엔티티의 식별자만 가진 프록시를 두고, 데이터가 필요한 시점에 조회하여 초기화합니다.

### 프록시와 N+1 문제

> Proxy와 N+1 문제의 관계

프록시가 N+1의 직접적인 원인은 아닙니다. 부모 목록 1회 조회 후 각 부모의 지연 로딩 연관 객체를 차례로 사용하면 추가 조회가 부모 수만큼 발생할 수 있습니다. 필요한 관계를 fetch join이나 `@EntityGraph`로 한 번에 읽거나, 배치 로딩으로 조회 횟수를 줄일 수 있습니다.

### Hibernate Proxy와 Spring AOP Proxy

> Hibernate Proxy와 Spring AOP Proxy의 차이?

**Hibernate Proxy**는 엔티티의 지연 로딩을 위한 것이고, **Spring AOP Proxy**는 메서드 호출을 가로채 트랜잭션이나 부가 기능을 적용하기 위한 것입니다. 둘 다 프록시라는 형태를 쓰지만 목적과 초기화 시점이 다릅니다.

### 양방향 `@OneToOne`의 프록시 문제

> 양방향 매핑 + `@OneToOne` + `nullable=true`에서의 프록시 문제는 왜 발생했나? @Diggindie

특히 `@OneToOne(mappedBy = ...)`인 **반대쪽**은 자신의 테이블에 외래 키가 없습니다. 연관 엔티티가 없을 수도 있다면(`nullable=true`), Hibernate는 프록시를 둘 대상이 있는지와 그 식별자가 무엇인지 부모 행만 보고 알 수 없습니다. 그래서 연관 엔티티의 존재 여부를 확인하는 추가 조회가 발생하고 지연 로딩이 기대대로 작동하지 않을 수 있습니다. 외래 키를 가진 쪽에서 단방향으로 조회하거나, 필요할 때 명시적으로 fetch하고, 양방향 지연 로딩이 꼭 필요하면 바이트코드 향상을 고려할 수 있습니다.

### 지연 로딩은 항상 좋은가?

지연 로딩은 사용하지 않는 연관 객체를 불필요하게 읽지 않도록 해주지만, **필요한 데이터를 언제, 몇 번 조회할지**까지 자동으로 최적화하지는 않습니다. 목록에서 연관 객체를 하나씩 사용하면 N+1 조회가 생길 수 있고, 영속성 컨텍스트가 닫힌 뒤 초기화되지 않은 객체를 사용하면 `LazyInitializationException`이 발생합니다.

따라서 연관 관계는 지연 로딩을 기본으로 두되, 조회 목적에 따라 필요한 데이터만 fetch join, 엔티티 그래프, 배치 로딩 또는 DTO 조회로 미리 가져오는 것이 좋습니다. 매번 꼭 필요한 작은 관계라면 즉시 로딩도 고려할 수 있지만, 엔티티에 고정된 즉시 로딩은 다른 조회에서도 적용되므로 쿼리별로 가져올 대상을 정하는 편이 유연합니다.

### 컬렉션 fetch join과 페이징

> fetch join을 사용하면서 페이징을 적용할 때 발생하는 문제에 대해 알아보아요!

**단일 연관 객체(`@ManyToOne`, `@OneToOne`)의 fetch join**은 대체로 DB 페이징과 함께 사용할 수 있습니다. 문제는 **컬렉션 fetch join**입니다. 부모 1개가 자식 여러 개와 조인되면 SQL 결과에 부모 행이 반복됩니다. DB에서 이 결과를 그대로 `LIMIT/OFFSET`으로 자르면 부모의 컬렉션이 일부만 로딩될 수 있어, Hibernate는 전체 결과를 가져온 뒤 메모리에서 페이징할 수 있습니다. 데이터가 많을수록 메모리와 응답 시간이 크게 늘어납니다.

보통은 **부모 ID를 먼저 DB에서 페이징**하고, 해당 ID의 부모와 컬렉션을 두 번째 쿼리에서 fetch join합니다. 이때 첫 쿼리의 정렬 순서를 최종 결과에도 유지해야 합니다. 다른 방법으로는 부모만 페이징한 뒤 컬렉션을 배치 로딩하는 방식이 있습니다.

### 싱글톤 Repository와 `EntityManager`

> `SimpleJpaRepository`는 싱글톤인데, 매번 다른 `EntityManager`를 어떻게 생성자 주입으로 받을 수 있을까요?

`SimpleJpaRepository` 같은 싱글톤에 주입되는 것은 보통 **실제 `EntityManager`가 아니라 공유 프록시**입니다. 프록시 참조는 그대로 유지되지만, 메서드 호출은 현재 트랜잭션에 연결된 실제 `EntityManager`로 전달됩니다. 따라서 생성자 주입과 트랜잭션별 영속성 컨텍스트가 양립합니다. `EntityManager`를 요청이나 DB 연결마다 생성한다고 이해할 필요는 없습니다.

### 컬렉션 fetch join과 `distinct`

> fetch join 할 때 distinct를 안하면 생길 수 있는 문제

컬렉션 fetch join에서는 한 부모가 자식 수만큼 SQL 행에 나타납니다. **Hibernate 5 등 예전 버전**에서는 `distinct`가 없으면 결과 목록에 같은 부모 엔티티가 중복될 수 있었습니다. **Hibernate 6 이상**은 fetch join으로 생긴 중복 부모를 결과 목록에서 자동 제거하므로, 이를 위해 `distinct`를 추가할 필요는 없습니다. 다만 SQL 조인 행 자체가 늘어나는 비용은 남고, 컬렉션을 조인한 `count` 쿼리에는 별도로 `count(distinct 부모.id)`가 필요할 수 있습니다.

### fetch join 경고와 오류

> fetch join을 할 때 생기는 3가지 메시지의 원인과 해결 방법

#### 컬렉션 페이징 경고

> `HHH000104: firstResult/maxResults specified with collection fetch; applying in memory!`

컬렉션 fetch join과 페이징을 함께 사용해 DB 페이징 대신 메모리 페이징이 적용된다는 경고입니다. 부모 ID를 먼저 페이징한 뒤 컬렉션을 조회하거나 배치 로딩을 사용합니다. Hibernate 버전에 따라 경고 코드가 달라질 수 있습니다.

#### fetch join 대상 엔티티 누락

> `query specified join fetching, but the owner of the fetched association was not present in the select list`

**fetch join 대상 연관 필드를 가진 엔티티가 조회 결과에 없는** 쿼리입니다. 예를 들어 DTO나 컬럼만 `select`하면서 `join fetch`를 사용한 경우입니다. 엔티티를 조회하도록 바꾸거나, DTO 조회와 `count` 쿼리에서는 일반 `join`을 사용하고 `fetch`를 제거합니다.

#### 여러 bag 컬렉션 동시 fetch

> `org.hibernate.loader.MultipleBagFetchException: cannot simultaneously fetch multiple bags`

순서 정보가 없는 `List` 같은 **bag 컬렉션 여러 개를 동시에 fetch join**하려는 경우입니다. 컬렉션을 각각 다른 쿼리에서 읽거나 배치 로딩합니다. 도메인 의미에 맞는다면 `Set` 또는 `@OrderColumn`으로 매핑을 바꿀 수도 있지만, 여러 컬렉션을 한 번에 조인할 때 생기는 행 수 증가까지 해결되지는 않습니다.

</details>

---

<details>
<summary>3주차 미션</summary>

## JWT와 Spring Security로 인증/인가 구현

### 인증 방식과 JWT의 역할

HTTP 요청은 기본적으로 이전 요청의 로그인 상태를 기억하지 않는다. 

세션 방식은 서버에 로그인 상태를 저장하고 클라이언트가 세션 ID를 전달한다. 

이번 미션에선 **매 요청의 `Authorization: Bearer <access-token>` 헤더**로 사용자를 확인했다. 

쿠키는 브라우저가 값을 저장/전송하는 수단, 세션은 서버가 상태를 유지하는 방식, JWT는 서명된 토큰 형식이므로 서로 같은 개념이 아니다.

JWT의 Header에는 토큰 유형과 서명 알고리즘, Payload에는 Claim, Signature에는 Header와 Payload의 위조나 변조를 확인할 서명값이 들어간다. 

Payload는 암호화된 공간이 아니므로 비밀번호나 비밀번호 해시를 넣지 않는다. 

Access Token은 보호 API에 접근할 때 사용된다.

현재 Access Token의 Claim

| Claim | 값과 목적 |
| --- | --- |
| `sub` | 회원 ID. 요청을 보낸 사용자를 식별한다. |
| `role` | `USER` 또는 `ADMIN`. 인가에 사용할 권한이다. |
| `iat`, `exp` | 발급 시각과 만료 시각이다. |
| `iss` | 토큰 발급 주체다. 사용자마다 달라지는 값이 아니다. |
| `aud` | 토큰을 사용할 대상으로 지정한 서비스다. 사용자 권한과는 별개다. |
| `tokenType` | `ACCESS`. 다른 용도의 토큰과 구분한다. |

서명은 외부 설정의 Base64 인코딩 키를 이용한 HS256으로 만들고, 검증할 때 허용 알고리즘,서명,만료 시각,`iss`,`aud`,`tokenType`을 확인한다. 

`iss`와 `aud`는 선택사항이었는데, 향후 결제 기능 등 다른 시스템과 토큰을 주고받을 때 **어느 서비스가 발급했고 어느 서비스용인지** 식별하기 편할거 같아서 추가했다.

( 결제 기능이라도 같은 서버 안에만 있다면 별도의 대상 값이 반드시 필요한 것은 아니다. )

현재 환경변수를 통해 설정하고 있는 값은 `JWT_SECRET`, `JWT_ISSUE`, `JWT_AUDIENCE`, `JWT_ACCESS_TOKEN_EXPIRATION` 이다.

### 회원가입과 로그인

회원가입 `POST /api/auth/signup`은 회원을 `USER`로만 만들도록 설계했다.

비밀번호는 `BCryptPasswordEncoder`로 해시하여 `member.password_hash`에 저장한다.

로그인 `POST /api/auth/login`의 흐름

```text
 AuthenticationManager 
 → DaoAuthenticationProvider 
 → CustomUserDetailsService(회원 조회) 
 → PasswordEncoder의 비밀번호 검증 
 → Access Token 발급
 ```

존재하지 않는 계정과 잘못된 비밀번호는 같은 `401 AUTH401` 응답을 반환해 어느 경우인지 노출하지 않는다. 

로그인용 `CustomUserDetails`에는 해시가 필요하지만, JWT 검증 후 요청에 만드는 인증 객체에는 비밀번호를 넣지 않는다.

### 요청 인증과 API 접근 규칙

`JwtAuthenticationFilter`가 Bearer 토큰을 추출 및 검증하고, 검증된 Claim으로 `Authentication`을 만들어 새 `SecurityContext`에 설정한다. 

토큰이 없으면 인증 객체를 만들지 않고 다음 필터로 넘기며, 최종 허용 여부는 경로별 인가 규칙이 결정한다. 

토큰 검증에 실패하면 인증 정보를 비우고 실패 원인을 요청 속성에 저장한 뒤 Security 체인을 계속 진행한다.

토큰이 없거나 검증에 실패한 경우, 인증 없이 접근 가능한 API는 익명 요청으로 처리한다. 따라서 공개 조회 API는 만료되거나 잘못된 토큰이 함께 전달되어도 조회할 수 있다. 유효한 Access Token을 전달하면 공개 API에서도 인증 객체를 만든다.

보호 API는 인증이 없으므로 `AuthenticationEntryPoint`에서 `401`을 반환하며, 요청에 저장한 실패 원인에 따라 만료, 무효 오류 코드를 구분한다.

회원가입/로그인/재발급/로그아웃도 별도의 필터 제외 목록 없이 공개 POST 접근 규칙을 따른다. 로그인 정보나 본문의 Refresh Token 검증은 각 API에서 수행한다.

필터는 Spring Security 체인에 한 번만 추가한다. 

권한은 `MemberRole`에서 `ROLE_USER`, `ROLE_ADMIN`으로 변환하고, 관리자 경로에는 `hasRole("ADMIN")`을 적용한다.

`/api/admin/**` 전체는 HTTP 메서드와 무관하게 `ADMIN` 권한이 필요하다. 새 관리자 API를 추가해도 일반 로그인 사용자에게 허용되지 않도록 개별 API가 아닌 경로 prefix 단위로 보호한다.

| 접근 조건 | 적용 API                                                       |
| --- |--------------------------------------------------------------|
| 인증 불필요 | 회원가입, 로그인, 영화, 영화관, 상영 회차, 좌석, 매점 상품 조회                           |
| 로그인 필요 | 영화, 영화관 찜 추가, 해제, 목록, 영화 예매, 취소, 매점 구매                           |
| `ADMIN` 필요 | 영화, 영화관, 상영관, 상영 회차 생성, 매점 재고 변경, `/api/admin/**` 전체(권한 체크 포함) |

인증 없이 접근할 수 있는 업무 API는 아래 HTTP 메서드 경로만 명시적으로 허용한다. 

ID 변수는 숫자(`[0-9]+`)로 제한해 `/api/movies/favorites` 같은 보호 경로와 겹치지 않도록 한다.

| HTTP 메서드 | 인증 없이 접근 가능한 경로 |
| --- | --- |
| `POST` | `/api/auth/signup`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout` |
| `GET` | `/api/movies`, `/api/movies/{movieId}` |
| `GET` | `/api/theaters`, `/api/theaters/{theaterId}` |
| `GET` | `/api/theaters/{theaterId}/auditoriums`, `/api/theaters/{theaterId}/store/products` |
| `GET` | `/api/screenings`, `/api/screenings/{screeningId}`, `/api/screenings/{screeningId}/seats` |
| `GET` | `/api/store/products` |

찜 목록을 포함해 위 목록에 없는 업무 API는 기본적으로 인증이 필요하다. 따라서 새로운 하위 GET API가 `/api/theaters/**` 같은 넓은 공개 규칙에 의해 자동으로 허용되지 않는다. Swagger UI, API 문서와 오류 처리 경로의 기존 허용 규칙은 유지한다.

찜,예매,구매 API 요청은 `@AuthenticationPrincipal`에서 인증된 회원 ID를 사용한다. 

예매 취소는 상태 변경 전에 예매 소유자를 검사한다.

Swagger의 보호 API에는 `bearerAuth` 요구사항을 표시했다.

---
### CSRF 비활성화 이유

미션의 사항에 따라 지금은 인증 정보를 Bearer 헤더로만 전달하고 세션 및 인증 쿠키를 사용하지 않는 구성이다. 

이 전제에서는 브라우저가 인증 정보를 자동으로 붙이는 방식을 사용하지 않으므로 별도의 CSRF 토큰 검사를 비활성화했다.
```java
// SpringSecurity
    .csrf(AbstractHttpConfigurer::disable)
// 해당 사항을 추가하였다.
```
미션에 적혀있는 것 처럼 만약 나중에 인증 쿠키를 도입한다면 이 설정을 다시 검토해야할거 같다.

---

### 예매 데이터와 인증 실패 응답

예매는 인증된 `Member`와 연결한다. 

`ScreeningSeat.reservation_id`는 **현재 점유한 예매**를 가리키므로 빈 좌석이나 취소 후 좌석에서는 `NULL`이다.

2주차 코드리뷰 피드백을 통해서 `ReservationSeat`를 추가해 예매 당시의 좌석과 가격을 취소 후에도 기록하고, `Reservation.total_price`에 예매 총액을 저장한다. 

인증/인가 실패는 기존 `ApiResponse`의 `success`, `code`, `message`, `data` 형식으로 응답한다. 

필터 계층의 예외는 `@RestControllerAdvice`가 자동 처리하지 않으므로 `AuthenticationEntryPoint`와 `AccessDeniedHandler`에서 공통 예외 처리기로 연결한다.

| 상황 | HTTP 상태 | 코드 |
| --- | --- | --- |
| 보호 API에 토큰 없음 | `401` | `TOKEN_NOT_EXIST401` |
| 보호 API의 Access Token 만료 | `401` | `TOKEN_EXPIRED401` |
| 보호 API의 인증 헤더 형식 오류, 토큰 변조, 잘못된 서명 | `401` | `TOKEN_INVALID401` |
| Refresh Token 만료 | `401` | `REFRESH_TOKEN_EXPIRED401` |
| Refresh Token 검증 실패, 저장된 토큰 불일치 | `401` | `REFRESH_TOKEN_INVALID401` |
| 인증은 됐지만 권한 부족 | `403` | `ACCESS_DENIED403` |

### 테스트 기록

`AuthenticationFlowIntegrationTest`는 MockMvc 요청으로 다음 결과를 확인했다.

아래 통합 테스트 결과는 기존 실행 기록이며, 오류 코드 표기는 코드리뷰 반영 후의 현재 형식으로 갱신했다.
이번 오류 코드 변경에서는 통합 테스트를 다시 실행하지 않고, `JwtAuthenticationFilterTest`에서 실제 인증/인가 핸들러와 공통 예외 처리기를 연결한 응답 및 재발급, 로그아웃 오류 응답의 6개 코드를 DB 없이 검증했다.
HTTP 상태와 오류 메시지는 기존 값을 유지한다.

`JwtProviderTest`, `JwtAuthenticationFilterTest`, `AuthServiceTest`와 기존 도메인 서비스 테스트는 각 단위의 정상/실패 경로를 검증한다.

| 테스트 상황 | 실제 테스트 결과                                     |
| --- |-----------------------------------------------|
| 올바른 로그인 정보 | `200`, Access Token 발급 확인                     |
| 없는 계정 / 잘못된 비밀번호 | 모두 `401 AUTH401`, 응답 본문 동일, 토큰 미발급 확인         |
| 토큰 없이 공개 API 호출 | `200` 확인                                      |
| 정상 토큰으로 보호된 API 호출 | `200` 확인                                      |
| 토큰 없이 보호된 API 호출 | `401 TOKEN_NOT_EXIST401`와 공통 JSON 확인             |
| 만료된 토큰으로 보호된 API 호출 | `401 TOKEN_EXPIRED401`와 공통 JSON 확인               |
| 변조된 토큰으로 보호된 API 호출 | `401 TOKEN_INVALID401`와 공통 JSON 확인               |
| 다른 키로 서명한 토큰 | `401 TOKEN_INVALID401`와 공통 JSON 확인               |
| 일반 사용자로 관리자 API 호출 | `403 ACCESS_DENIED403`와 공통 JSON 확인               |
| 관리자로 관리자 API 호출 | `200` 확인                                      |
| 정상 인증 요청 직후, 토큰 없이 보호된 API 호출 | `401 TOKEN_NOT_EXIST401` 확인 — 이전 요청의 인증이 유지되지 않음 |

공개 API의 JWT 실패 처리 변경은 DB 연결 없이 실제 `SecurityConfig`, JWT 필터, 검증기, 인증/인가 핸들러와 컨트롤러를 연결하고 서비스만 대체한 임시 테스트 51개로 확인했다. 공개 GET 10개는 만료 토큰에도 `200`을 반환하고, 변조, 잘못된 서명, 형식 오류, Refresh Token 헤더 역시 공개 조회에서는 인증을 만들지 않았다. 보호 API의 기존 `401` 코드, USER의 관리자 접근 `403`, ADMIN의 접근 `200`, 요청 간 인증 초기화도 확인했다.

회원가입, 로그인, 재발급, 로그아웃은 만료된 Access Token 헤더와 무관하게 본문으로 처리됐으며, 로그인 정보나 본문 Refresh Token의 검증 실패 코드와 요청 검증의 `400`도 유지됐다. 임시 테스트는 실행 후 제거했고, 기존 DB 없는 단위 테스트 173개도 모두 통과했다. 이 변경에서는 DB를 사용하는 `@SpringBootTest` 통합 테스트를 다시 실행하지 않았다.

소유권 검사에서는 다른 회원의 찜 삭제가 `404`로 거부되고 기존 찜이 유지되며, 타인의 찜 목록이 조회되지 않는 것을 확인했다. 

`ReservationServiceTest`에서는 다른 회원의 예매 취소가 거부되고 예매 상태와 좌석 점유가 바뀌지 않는 것을 확인했다.

3주차 초기 구현 당시 DB를 사용하지 않는 단위 테스트는 61개, `@SpringBootTest` 테스트는 6개였다.

테스트 프로세스에 `.env` 값을 전달하고, 테스트 설정에 없는 `jwt.issuer`를 위해 `JWT_ISSUE`와 같은 값을 `JWT_ISSUER` 환경변수로도 전달한 뒤 실행했다. 

토큰 검증 시 매번 회원 DB를 조회하지 않으므로, 발급 후 변경된 권한은 기존 토큰의 만료 전까지 즉시 반영되지 않는다는 점을 알게되었다.

### 새롭게 알게 된 점!!

JWT의 Payload는 암호화된 정보가 아니어서 누구나 내용을 읽을 수 있고, Signature는 내용을 숨기는 대신 변조 여부를 확인한다는 점을 알게 되었다. 

또한 서명이 유효하다는 사실만으로 요청을 처리하는 것이 아니라, 검증된 Claim으로 `Authentication`을 만들고 현재 요청의 `SecurityContext`에 넣어야 Spring Security의 인가 규칙이 동작한다는 점을 이해했다. 

필터에서 발생한 인증 오류는 컨트롤러의 예외 처리로 자동 전달되지 않아 `AuthenticationEntryPoint`나 `AccessDeniedHandler`를 통해 공통 응답으로 연결해야 한다는 것도 새로 배웠다.

처음에는 `iss`와 `aud`가 회원마다 달라지거나 `role`처럼 권한을 나타내는 값인지 헷갈렸다. 

하지만 `iss`는 **누가 토큰을 발급했는지**, `aud`는 **어느 서비스가 이 토큰을 받도록 발급했는지**를 나타내며, 회원의 권한은 별도의 `role` Claim이 담당한다. 

`iss`와 `aud`를 발급할 때 넣는 데서 그치지 않고 검증할 때 기대한 값과 비교해야 의미가 있다는 점이 인상적이었다. 

현재는 하나의 CGV API에서 사용하지만, 나중에 미션으로 결제 기능을 추가하는걸로 알고있는데, 결제 서비스처럼 별도 서비스와 연동할 때 그 서비스가 우리 토큰을 받아서 사용한다면, 사용 범위를 명확히 하는 데 도움이 될 수 있다고 느꼈다.

## 코드리뷰에서 추천받은 JsonMapper

Spring Boot 4는 Jackson 3 JsonMapper를 기본 JSON 라이브러리로 사용하다고 한다.

기존 테스트에서 사용하던 Jackson 2의 `ObjectMapper` 대신 Jackson 3의 `JsonMapper`를 사용해, JSON 처리 기준을 맞추고 버전별 기본 동작 차이로 생길 수 있는 혼란을 줄일 수 있다. [Spring Boot 공식 문서](https://docs.spring.io/spring-boot/reference/features/json.html)

또한 Jackson 3의 mapper는 생성 후 설정을 변경할 수 없는 구조이므로, 여러 테스트에서 같은 인스턴스를 재사용하더라도 실행 중 설정 변경이 다른 테스트에 영향을 주는 문제를 예방할 수 있다는걸 알게 되었다.

| 항목 | 기존 `ObjectMapper` — Jackson 2 | 변경한 `JsonMapper` — Jackson 3 |
| --- | --- | --- |
| 역할 | 데이터 매핑의 공통 기능을 제공하는 클래스 | JSON 처리에 특화된 클래스 |
| 관계 | 부모 클래스 | `ObjectMapper`를 상속한 자식 클래스 |
| JSON 변환 | 직렬화, 역직렬화 지원 | 동일하게 지원 |
| 주요 메서드 | `readValue`, `writeValueAsString`, `readTree` 등 | 같은 메서드 사용 가능 |
| 패키지 | `com.fasterxml.jackson.databind` | `tools.jackson.databind.json` |
| 설정 방식 | 생성 후에도 설정 변경 가능 | Builder에서 설정하고, 생성 후에는 설정 변경 불가 |
| 이번 적용 이유 | 애플리케이션과 다른 Jackson 버전 사용 | Spring Boot 4의 기본 JSON 처리 방식과 일치 |

## 요청 종료까지 EntityManager를 유지하지 않도록 설정

### 설정을 검토하게 된 계기

로그인 서비스의 불필요한 트랜잭션을 제거하는 과정에서 다음과 같은 코드리뷰를 받았다.

> 추가로, 아마 트랜잭션만 제거해서 DB 커넥션이 반환되지 않을 것 같습니다.
> 이 부분에 대해서는 서버를 시작하면 아래와 같은 로그가 나오는데 이에 대해서 알아보시면 좋을 것 같아용!

```text
spring.jpa.open-in-view is enabled by default.
Therefore, database queries may be performed during view rendering.
Explicitly configure spring.jpa.open-in-view to disable this warning
```

이 리뷰를 계기로 open-in-view라는 설정, Open Session In View, 다른 이름으로 Open EntityManager In View를 알게되었다.

OSIV는 쉽게 말해 서비스의 트랜잭션이 끝나도, HTTP 요청 처리가 끝날 때까지 EntityManager를 열어 두는 기능임을 학습했다.

말씀해주셨던 로그는 OSIV가 기본 활성화되어 응답 단계에서도 DB 조회가 가능하다는 안내이다.

즉, 현재 코드가 서비스 트랜잭션 안에서 필요한 조회와 DTO 변환을 완료하고 있어서 요청 종료까지 영속성 컨텍스트를 유지할 필요가 적었다. 
따라서 OSIV 비활성화를 통해서 DB가 필요 없는 계산 중에도 커넥션을 계속 점유하는 낭비를 줄일 수 있다는 조언이었다.

### OSIV란

영속성 컨텍스트는 JPA가 조회한 엔티티를 관리하는 공간이다. 

OSIV를 이해할 때 중요한 것은 **트랜잭션이 끝나는 시점과 영속성 컨텍스트가 닫히는 시점이 같을 수도, 다를 수도 있다는 점**이다.

아래 그림은 서비스에 `@Transactional`을 적용한 일반적인 동기 요청 흐름을 기준으로 한다.

- **초록색 점선:** 서비스의 트랜잭션 범위
- **주황색 테두리:** 영속성 컨텍스트의 생존 범위
- **View:** 화면을 만드는 단계. 즉, JSON 응답을 만드는 단계

#### OSIV 활성화: `open-in-view: true`

![OSIV 활성화](docs/3주차/osiv-enabled.png)

1. 요청이 들어오면 `EntityManager`를 열고 영속성 컨텍스트를 유지한다.
2. 서비스에서는 트랜잭션 안에서 Repository를 통해 DB 작업을 수행한다.
3. 서비스 트랜잭션이 끝나도 영속성 컨텍스트는 닫히지 않는다. 따라서 컨트롤러나 응답 생성 단계에서도 아직 읽지 않은 연관 데이터를 지연 로딩할 수 있다.
4. 요청 처리가 끝날 때 `EntityManager`를 닫는다.

즉, **트랜잭션은 끝났지만 엔티티는 계속 관리되는 상태**가 될 수 있다. 이것이 그림에서 주황색 범위가 초록색 범위보다 넓은 이유다.

#### OSIV 비활성화: `open-in-view: false`

![OSIV 비활성화](docs/3주차/osiv-disabled.png)

1. 서비스 트랜잭션이 시작되면 `EntityManager`를 열고 DB 작업을 수행한다.
2. 필요한 연관 데이터 조회와 DTO 변환을 이 트랜잭션 안에서 완료한다.
3. 트랜잭션이 끝나면 `EntityManager`도 닫힌다. 조회했던 엔티티는 더 이상 관리되지 않는 준영속 상태가 된다.
4. 컨트롤러에서는 완성된 DTO를 반환하고 JSON 응답을 만든다.

[자료출처](https://wildeveloperetrain.tistory.com/315)

준영속 상태가 되어도 **이미 읽은 값은 사용할 수 있다.** 다만 아직 로딩하지 않은 연관 데이터를 뒤늦게 읽으려 하면 `LazyInitializationException`이 발생할 수 있다. 

따라서 OSIV를 끄는 것은 **지연 로딩을 없애는 것이 아니라, 필요한 지연 로딩을 서비스 트랜잭션 안에서 끝내는 것**이다. 응답에 엔티티 대신 이미 읽은 값으로 구성한 DTO를 사용하면, 응답을 만들기 위해 영속성 컨텍스트를 계속 열어 둘 필요가 없다.

### 이 프로젝트에 적용한 이유와 앞으로 주의할 점

OSIV에 대해서 공부하면서 서비스 계층에서 모든 데이터를 명확히 로드한 후, 뷰에서는 이미 로드된 데이터를 활용하는 것이 성능 측면에서 더 효율적임을 알게 되었다.

현재 영화나 영화관 등의 조회 서비스에는 `@Transactional(readOnly = true)`가 적용되어 있다. 

서비스 안에서 엔티티를 조회한 뒤 `MovieResDTO.from(...)`, `TheaterResDTO.from(...)` 등을 호출해 DTO를 완성하고, 컨트롤러는 이 DTO를 공통 응답으로 감싸 반환한다.

이미 **조회와 DTO 변환을 서비스 트랜잭션 안에서 완료하는 구조**이므로, 응답 단계까지 영속성 컨텍스트를 유지할 필요가 적다고 판단해서 OSIV를 비활성화 했다.

```yaml
// application.yaml
spring:
  jpa:
    open-in-view: false
```

`EntityManager`와 DB 커넥션은 같은 개념이 아니다. OSIV를 켰다고 항상 요청 전체 동안 커넥션을 점유하는 것은 아니며 실제 반환 시점은 커넥션 관리 설정 등에 따라 달라진다. 

이번 변경은 요청 종료까지 영속성 컨텍스트를 유지하지 않고, DB 자원을 필요한 작업 범위에서 관리하려는 선택이다.

앞으로도 **필요한 연관 데이터 조회와 DTO 생성을 서비스 트랜잭션 안에서 끝낸다**는 원칙을 유지하려고 한다.


- 엔티티나 초기화되지 않은 지연 로딩 객체를 응답에 직접 포함하지 않는다.
- 복잡한 조회에서는 `EntityGraph`, fetch join, DTO 조회 등을 검토해 필요한 데이터를 명시적으로 가져온다.
- 지연 로딩 오류를 피하려고 모든 연관 관계를 `EAGER`로 바꾸거나 컨트롤러까지 트랜잭션을 넓히지는 않는다.


</details>

---

<details>
<summary>4주차 미션</summary>

## 동시성 문제와 결제 시스템 연동

이번 미션에서는 여러 요청이 같은 좌석이나 재고를 동시에 사용하면 어떻게 되는지 살펴보고, 매점 주문과 영화 예매에 토스페이먼츠 테스트 결제를 연결했다.

결제가 성공하는 경우뿐 아니라 **응답을 받지 못한 경우, 같은 요청이 다시 들어온 경우, 취소 후 재고와 좌석을 복원하는 경우**까지 함께 생각해야 했다.

### 책임을 나누면서 리팩토링한 이유

매점과 영화 예매는 구매 대상은 다르지만 결제 승인, 조회, 취소와 오류 처리 흐름은 비슷하다.

이 흐름을 각 서비스에 따로 작성하면 결제 정책을 바꿀 때 두 곳을 함께 수정해야 한다. 그래서 결제에 공통으로 필요한 처리는 `PaymentService`에서 조정하고, 재고와 좌석처럼 대상마다 다른 작업은 기존 도메인 서비스에서 처리하도록 나누었다.

| 구성 요소 | 현재 맡고 있는 책임 |
| --- | --- |
| `PaymentController` | 요청 형식과 인증된 회원 정보를 받아 서비스에 전달한다. |
| `PaymentService` | 승인/조회/취소의 처리 순서, 트랜잭션 경계와 결제 상태를 관리한다. |
| `StoreService` | 상품별 취소 가능 수량과 금액을 확인하고 재고를 복원한다. |
| `ReservationService` | 취소할 좌석과 예매 당시 가격을 확인하고 좌석을 해제한다. |
| Entity | 데이터를 보관하고 자신의 수량이나 상태를 변경한다. |
| `PaymentGateway` | 서비스에서 필요한 승인/조회/취소 기능을 정의한다. |
| `TossPaymentGateway` | 토스의 URL, 인증 헤더, 요청/응답 형식을 이용해 통신한다. |

서비스는 여러 Repository와 객체를 사용해 업무의 순서를 결정하고, 엔티티에는 자신의 상태를 변경하는 메서드를 둔다. 엔티티가 다른 Repository를 조회하거나 토스 API를 호출하지는 않는다.

또한 결제 대상을 매점 주문에만 직접 연결하지 않고 `PaymentTargetType`과 대상 ID로 구분했다. `PaymentTarget`에는 결제 시작, 완료, 실패와 취소 가능 여부를 확인하는 공통 동작을 정의했다.

**결제 처리 방식은 공유하면서도 상품 수량과 좌석 해제 규칙은 각 도메인에서 관리하려는 선택**이었다.

전체 취소와 부분 취소도 요청 검증, 처리 중 상태 저장, Payment Gateway 호출, 결과 반영을 공유한다. Gateway에서는 두 취소 방식의 공통 HTTP 호출을 한곳에서 처리한다. 반복되는 코드를 줄이되, 금액 계산이나 상태 전이의 의미까지 숨기지 않으려고 했다.

---

### 동시성 문제란 무엇이고 왜 발생할까?

하나의 요청만 실행할 때는 문제가 없어도, 같은 데이터를 사용하는 여러 요청의 실행 순서가 겹치면 예상과 다른 결과가 나올 수 있다.

재고를 차감하는 코드도 실제로는 다음 과정을 거친다.

```text
재고 조회
→ 구매 가능한 수량인지 확인
→ 수량 차감
→ 변경 내용 저장
```

두 요청이 모두 변경 전의 재고를 읽으면 각각은 구매 가능하다고 판단할 수 있다. 이후 같은 값을 기준으로 변경 내용을 저장하면 주문은 여러 건인데 재고는 그만큼 줄지 않는 상황이 생길 수 있다. 이런 갱신 유실과 경쟁 상태를 고려해야 한다.

좌석 예매에서도 두 요청이 모두 같은 좌석을 비어 있다고 판단하면, 예매 기록과 실제 좌석 점유가 일치하지 않을 수 있다.

처음에는 트랜잭션으로 묶으면 이런 문제도 해결되는지 생각해봤다. 하지만 `@Transactional`로 변경을 함께 커밋하거나 롤백하는 것과 **여러 트랜잭션이 같은 데이터를 사용하는 순서를 조정하는 것**은 구분해야 한다.

#### 어떤 해결 방법을 사용할 수 있을까?

| 방법 | 원리 | 장점 | 단점과 적합한 상황 |
| --- | --- | --- | --- |
| `synchronized`, `ReentrantLock` | 같은 JVM에서 동일한 잠금 객체를 사용하는 스레드의 접근을 조정한다. | 메모리의 공유 상태를 보호하기 쉽다. | 서버 인스턴스마다 잠금이 분리된다. 단일 프로세스 내부의 자원에 적합하다. |
| 낙관적 락 (Optimistic Locking, JPA `OPTIMISTIC`) | `@Version` 등의 버전을 비교해 다른 요청의 변경을 감지한다. | 충돌이 드물 때 조회 단계의 명시적인 잠금 대기를 줄일 수 있다. | 충돌 시 실패 처리나 재시도가 필요하다. 변경 충돌이 적은 데이터에 적합하다. |
| 비관적 락 (Pessimistic Locking, JPA `PESSIMISTIC_READ`, `PESSIMISTIC_WRITE`) | 데이터를 처리하기 전에 DB 잠금을 획득한다. | 동일 DB를 사용하는 서버들이 변경 순서를 조정할 수 있다. | 잠금 대기와 교착 상태를 고려해야 한다. 경합하는 데이터의 짧은 처리에 적합하다. |
| 조건부 원자적 UPDATE (Conditional Atomic Update) | 조건 검사와 변경을 하나의 UPDATE 문에서 수행한다. | 단순한 수량 차감 등을 간결하게 처리할 수 있다. | 영향받은 행 수로 성공 여부를 판단해야 한다. 여러 상태를 함께 바꾸는 흐름은 추가 설계가 필요하다. |
| 분산 락 (Distributed Lock) | Redis 같은 공통 저장소로 여러 서버의 접근을 조정한다. | DB 밖의 공유 자원까지 조정할 수 있다. | 잠금 만료, 소유권과 장애 처리가 필요하다. 여러 시스템의 자원을 조정할 때 검토할 수 있다. |
| 유니크 제약 (Unique Constraint) | DB에서 같은 업무 키의 중복 저장을 거부한다. | 중복 데이터 저장을 최종적으로 막을 수 있다. | 수량 차감이나 복잡한 상태 변경 전체를 보호하지는 못한다. 다른 방법과 함께 사용한다. |

### 우리 서비스에서 같은 좌석을 동시에 예매한다면?

동일한 상영 회차의 좌석을 여러 사용자가 선택할 수 있다. 잠금 없이 점유 여부를 조회하면 두 요청이 모두 예약 가능하다고 판단할 수 있다.

그래서 `ScreeningSeatRepository`에서 좌석을 `PESSIMISTIC_WRITE`로 조회하고, 잠금을 획득한 상태에서 점유 여부를 확인하도록 했다. 예매 생성, 좌석 점유와 예매 당시 좌석, 가격 기록은 같은 트랜잭션에서 처리한다.

여러 좌석을 선택한 경우에는 좌석 ID 순서로 잠근다. 요청마다 서로 다른 순서로 잠가 상대방의 잠금 해제를 기다리는 상황을 줄이기 위해서다. 다만 잠금 순서를 맞췄다고 모든 교착 상태가 없어지는 것은 아니다.

잠금을 기다리는 동안 상영이 시작될 수도 있으므로 좌석을 확보한 뒤에도 상영 시각을 다시 확인한다.

그래서 통합 테스트에서 동일 좌석에 여러 예매 요청을 함께 보내고, **하나의 예매만 좌석을 점유하며 예매 좌석 이력도 그 결과와 일치하는지** 확인했다.

### 같은 상품을 동시에 구매한다면?

여러 주문이 같은 상품의 재고를 동시에 읽으면, 각각은 수량 조건을 통과해도 전체 구매 수량이 허용 범위를 넘을 수 있다.

`TheaterStockRepository`에서 영화관, 상품에 해당하는 재고 행을 잠근 뒤 구매 가능 여부를 확인하고 차감한다. 주문과 주문 상품 저장도 같은 트랜잭션에서 처리하므로 중간에 실패하면 재고 차감도 롤백된다.

여러 상품을 주문할 때는 상품 ID 순서로 재고를 잠근다. 최초 입고처럼 아직 재고 행이 없는 경우에는 영화관 행을 잠가 같은 영화관의 재고 생성 요청을 조정한다.

기존의 **구매 후에도 최소 재고 1개를 유지하는 조건**은 유지했다. 수량 검증은 구매 정책을 확인하고, 잠금은 여러 요청이 그 정책을 같은 시점에 적용하면서 충돌하지 않도록 한다.

동시 구매 테스트에서는 허용 범위의 주문만 성공하고, 성공한 주문 상품 수량과 실제 재고 차감량이 일치하는지 확인했다.

### 왜 `LockModeType.PESSIMISTIC_WRITE`를 사용했는가!

좌석과 재고는 조회한 뒤 바로 변경하는 데이터다. 같은 좌석이나 인기 상품에 요청이 몰릴 가능성이 있고, 충돌이 발생한 뒤 재시도하는 흐름보다 **짧은 DB 처리 구간의 순서를 먼저 조정하는 방식**이 현재 구조에 적합하다고 판단했다.

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
```

`PESSIMISTIC_READ`는 여러 트랜잭션의 읽기 공유를 허용하는 용도로 사용할 수 있다. 지금은 조회 후 수량이나 점유 상태를 변경하므로 처음부터 쓰기 잠금을 요청했다.

`OPTIMISTIC`은 버전 충돌 후 재시도 처리가 필요하고, 
<br>`OPTIMISTIC_FORCE_INCREMENT`와 `PESSIMISTIC_FORCE_INCREMENT`처럼 버전 증가를 강제할 필요는 현재 모델에 없었다. 
<br>`LockModeType.READ`와 `WRITE`는 각각 낙관적 락의 별칭이므로 `PESSIMISTIC_READ`, `PESSIMISTIC_WRITE`와 구분해야 한다.

`synchronized`는 같은 JVM의 동일한 잠금 객체를 사용하는 요청을 조정하지만, 여러 서버가 사용하는 DB 자원을 공통으로 보호하지 못한다. 현재 DB에서 조정할 수 있는 작업에 Redis 운영과 잠금 만료 관리까지 도입할 필요는 적다고 생각했다.

조건부 UPDATE도 재고 차감에 사용할 수 있는 대안이다. 다만 현재는 주문/예매 기록과 상태를 함께 변경하고 있어 기존 JPA 트랜잭션 흐름 안에서 행 잠금을 적용했다. 

이 선택이 항상 더 빠르다는 의미는 아니며, 성능 비교는 별도로 측정해야할 것 같다.

---

### 동시 요청 재현 및 확인

`ConcurrencyIntegrationTest`에서 실제 MySQL을 사용하고, 여러 스레드를 준비한 뒤 `CountDownLatch`로 시작 시점을 맞추었다.

요청이 성공했는지만 확인하면 데이터가 잘못 저장되어도 놓칠 수 있으니 처리 후 DB의 주문 수량, 좌석 점유와 결제 상태도 함께 확인했다. 

| 상황 | 발생 가능한 문제 | 현재 검증하는 해결 결과 |
| --- | --- | --- |
| 동일 좌석의 동시 예매 | 여러 예매가 같은 좌석을 사용할 수 있다. | 하나의 예매만 점유하고 좌석 이력이 일치한다. |
| 같은 상품의 동시 구매 | 주문 수량과 재고 차감량이 달라질 수 있다. | 허용 범위의 주문만 성공하고 수량이 일치한다. |
| 같은 주문의 승인 요청 반복 | 승인 요청이 중복 실행될 수 있다. | 주문/예매 행을 잠그고 승인 처리 중 상태를 먼저 저장한다. 동시 요청에서 승인 호출이 한 번만 실행되고, 완료 후 재요청은 저장된 결과를 반환하는지 확인한다. |
| 전체/부분 취소 요청 반복 | 같은 금액을 다시 취소하거나 자원을 중복 복원할 수 있다. | 같은 요청을 이력과 멱등키로 구분하고, 결과를 반영할 때 대상 행을 다시 잠근다. 같은 취소로 잔액과 재고/좌석이 한 번만 변경되는지 확인한다. |
| 만료 작업의 동시 실행 | 재고나 좌석을 여러 번 복원할 수 있다. | 대상 행을 잠근 뒤 해제 가능한 상태인지 다시 확인하고, 상태 변경과 자원 복원을 한 트랜잭션에서 처리한다. |

매점은 만료 후보의 주문 ID를 조회하고 주문별 트랜잭션에서 재고를 복원한다. 주문 간에 재고 잠금을 계속 잡지 않으며, 한 주문의 복원이 실패하면 해당 주문만 롤백하고 나머지 주문은 계속 처리한다.
| 이전 조회 응답의 지연 도착 | 다음 취소 요청의 상태를 덮어쓸 수 있다. | 현재 취소 요청 ID와 일치하는 결과만 반영한다. |

#### 같은 좌석에 동시 예매를 요청한 결과

전용 MySQL 테스트 DB에서 빈 좌석 하나에 예매 요청 10개를 동시에 보냈다. 
<br>두 실행 모두 `ConcurrencyIntegrationTest.sameSeatCanOnlyBeReservedOnce`를 사용했다. 
<br>`ScreeningSeatRepository.findByIdAndScreeningIdForUpdate`의 `@Lock(PESSIMISTIC_WRITE)`만 제거한 뒤 실행하고, 같은 위치에 락을 복원해 다시 실행했다. 

두 실행에 같은 집계 코드를 넣어 이미 예매된 좌석 오류와 MySQL 교착 상태를 구분해보았다.

| 좌석 조회 조건 | 성공 | 이미 예매된 좌석 | MySQL 교착 상태 | 예매 기록 / 점유 좌석 / 좌석 이력 |
| --- | ---: | ---: | ---: | --- |
| 쓰기 락 제거 | 1 | 0 | 9 | 1 / 1 / 1 |
| 쓰기 락 적용 | 1 | 9 | 0 | 1 / 1 / 1 |

```text
[쓰기 락 제거] 테스트 실패
SEAT_RACE requests=10 success=1 alreadyReserved=0 deadlocks=9 reservations=1 occupiedSeats=1 seatHistory=1

[쓰기 락 적용] 테스트 통과
SEAT_RACE requests=10 success=1 alreadyReserved=9 deadlocks=0 reservations=1 occupiedSeats=1 seatHistory=1
```

락을 제거한 첫 실행에서는 `screening_seat.reservation_id`를 갱신할 때 MySQL의 `Deadlock found when trying to get lock` 오류가 발생했다. 
<br>실패한 트랜잭션이 롤백돼 최종 예매는 한 건이었지만, 동시에 들어온 요청이 좌석 점유 여부를 판단하는 단계에서 걸러지지 않고 DB 갱신까지 진행했다.

락을 적용한 실행에서는 먼저 잠금을 얻은 요청이 좌석을 점유했다. 
<br>뒤따른 요청은 잠금이 풀린 뒤 갱신된 좌석을 읽고 `SEAT_ALREADY_RESERVED`로 처리됐다. 

이 테스트를 통해서 **예매 실패를 DB 교착 상태 대신 이미 점유된 좌석으로 처리했다는 점**을 알 수 있었다.

### 주문과 예매에 결제를 연결한 흐름

결제 후 상품이나 좌석을 제공할 수 없는 상황을 줄이기 위해 주문/예매를 생성할 때 재고나 좌석을 먼저 확보한다. 결제 대기 기한은 10분이며, 기한이 지난 미결제 주문의 자원은 다음 만료 작업에서 복원한다.

![매점 주문 생성부터 샌드박스 인증과 Swagger 승인/조회까지의 흐름](docs/4주차/store-payment-sandbox-sequence.png)

#### 성공 URL에서 받은 결제 정보

카드 인증이 끝나면 토스가 성공 URL에 아래 세 값을 전달한다. 우리 서버는 주문번호와 금액을 검증한 뒤 토스 승인 API를 호출한다.

| 값 | 의미와 사용 방법 |
| --- | --- |
| `paymentKey` | 토스가 발급한 결제 식별자다. 승인에 사용하고 이후 조회/취소를 위해 저장한다. |
| `orderId` | 결제창을 열 때 전달한 결제용 주문번호다. 우리 승인 API 본문의 `paymentOrderId`에 넣는다. |
| `amount` | 인증을 마친 결제의 승인 요청 금액이다. 우리 승인 API 본문의 `amount`에 넣는다. |

경로의 `targetType`은 `STORE_ORDER` 또는 `RESERVATION`이다. `targetId`에는 매점 주문 응답의 숫자형 `orderId`나 영화 예매 응답의 `reservationId`를 넣는다.

| API | 역할 |
| --- | --- |
| `POST /api/payments/{targetType}/{targetId}/confirm` | 결제 승인 |
| `GET /api/payments/{targetType}/{targetId}` | 저장된 결제 조회와 미확정 결과 확인 |
| `POST /api/payments/{targetType}/{targetId}/cancel` | 남은 결제 금액 전체 취소 |
| `POST /api/payments/{targetType}/{targetId}/cancel/partial` | 상품/수량 또는 좌석 단위 부분 취소 |

#### 샌드박스에서 결제 승인과 조회를 확인한 과정

샌드박스의 기본 제공 예제는 `widgets()`로 결제수단과 약관 UI를 표시한다. 해당 방식이 아니라 API 개별 연동 테스트 키로 `tossPayments.payment()`를 초기화해 카드 결제창을 열었다.

1. 매점 주문을 생성하고 응답의 `paymentOrderId`와 `totalPrice`를 아래 코드에 넣어 카드 인증을 진행한다.
2. 인증 성공 URL에서 세 값을 확인하고, Swagger에서 `POST /api/payments/STORE_ORDER/{targetId}/confirm`을 호출한다.
3. 같은 `targetId`로 `GET /api/payments/STORE_ORDER/{targetId}`를 호출해 결제 상태와 금액을 확인한다.

```javascript
const paymentOrderId = "YOUR_PAYMENT_ORDER_ID"; // 매점 주문 생성 응답의 paymentOrderId
const totalPrice = 7000; // 매점 주문 생성 응답의 totalPrice 예시
const tossPayments = await loadTossPayments("YOUR_TEST_CLIENT_KEY");
const payment = tossPayments.payment({ customerKey: crypto.randomUUID() });

await payment.requestPayment({
  method: "CARD",
  orderId: paymentOrderId,
  orderName: "매점 테스트 주문",
  amount: { currency: "KRW", value: totalPrice },
  successUrl: window.location.origin + "/sandbox/success",
  failUrl: window.location.origin + "/sandbox/fail",
});
```

#### 토스 테스트 환경 실행 결과

**매점 주문**

매점 주문 11번으로 카드 결제를 승인하고, 7,000원을 부분 취소한 뒤 남은 18,000원을 전체 취소했다. 최초 결제 금액은 25,000원으로 유지됐고, 취소할 수 있는 잔액은 25,000원에서 18,000원, 마지막에 0원으로 바뀌었다.

| 단계 | 응답 상태 | 확인한 금액 |
| --- | --- | --- |
| 매점 주문 생성 | `PENDING_PAYMENT` | 주문 총액 25,000원 |
| 카드 결제 승인 | `COMPLETED` | 최초 결제 25,000원, 잔액 25,000원 |
| 상품 부분 취소 | `PARTIALLY_CANCELLED` | 취소 7,000원, 잔액 18,000원 |
| 남은 금액 전체 취소 반영 | `CANCELLED` | 취소 18,000원, 잔액 0원 |

<details>
<summary>1. 매점 주문 생성 응답</summary>

감자튀김, 카라멜팝콘, 고소한팝콘을 각각 한 개씩 주문했다. 응답 상단에서 `orderId`와 상품 내역을, 하단에서 `paymentOrderId`, `totalPrice`, 결제 대기 상태를 확인했다.

![매점 주문 생성 응답의 주문 ID와 상품 내역](docs/4주차/toss-test-order-items.png)

![매점 주문 생성 응답의 총액과 결제 주문번호](docs/4주차/toss-test-order-total.png)

</details>

<details>
<summary>2. 카드 결제 승인 결과</summary>

샌드박스에서 카드 인증을 마친 뒤 Swagger로 승인했다. 결제 상태는 `COMPLETED`였고 최초 금액과 잔액이 모두 25,000원이었다.

![승인된 매점 결제의 상태와 잔액](docs/4주차/toss-test-approved.png)

</details>

<details>
<summary>3. 상품 부분 취소 결과</summary>

상품 일부를 취소한 뒤 `PARTIALLY_CANCELLED` 응답을 확인했다. 최초 결제 금액은 25,000원이고, 잔액은 18,000원이었다.

![상품 부분 취소 후 잔액 18,000원](docs/4주차/toss-test-partial-cancel.png)

</details>

<details>
<summary>4. 남은 금액 전체 취소 후 확인한 결과</summary>

남은 18,000원의 전체 취소를 요청했을 때 최초 응답은 502였다. 토스 조회에서는 두 취소가 모두 완료돼 잔액이 0원이었지만, 상태는 `PARTIAL_CANCELED`였다. 서버가 이 상태에서 잔액 0원을 허용하도록 수정한 뒤 재조회로 취소를 반영했다. 아래 화면은 복구 이후의 최종 결제 상태와 잔액을 보여준다.

![전체 취소 반영 후 CANCELLED 상태와 잔액 0원](docs/4주차/toss-test-full-cancel.png)

</details>

**영화 예매**

4번 상영 회차에서 좌석 ID `193`, `194`를 선택해 예매 3번을 생성했다. 승인과 취소 요청은 `targetType=RESERVATION`, `targetId=3`으로 진행했다. 좌석 한 장을 부분 취소한 뒤 남은 금액을 전체 취소해 잔액이 **28,000원 → 14,000원 → 0원**으로 바뀌는 것을 확인했다.

| 단계 | 응답 상태 | 확인한 금액 |
| --- | --- | --- |
| 예매 생성 | `PENDING_PAYMENT` | 두 좌석 총액 28,000원 |
| 카드 결제 승인 | `COMPLETED` | 최초 결제 28,000원, 잔액 28,000원 |
| 좌석 부분 취소 | `PARTIALLY_CANCELLED` | 취소 14,000원, 잔액 14,000원 |
| 남은 금액 전체 취소 | `CANCELLED` | 취소 14,000원, 잔액 0원 |

<details>
<summary>1. 영화 예매 생성 응답</summary>

예매 ID, 선택한 좌석 ID, 결제 대기 상태와 주문 총액을 확인했다.

![두 좌석을 선택한 영화 예매 생성 응답](docs/4주차/toss-test-reservation-created.png)

</details>

<details>
<summary>2. 카드 결제 승인 결과</summary>

예매 3번의 결제 상태가 `COMPLETED`이고, 최초 결제 금액과 잔액이 모두 28,000원이었다.

![영화 예매 카드 승인 후 잔액 28,000원](docs/4주차/toss-test-reservation-approved.png)

</details>

<details>
<summary>3. 좌석 부분 취소 결과</summary>

좌석 한 장의 금액이 취소돼 `PARTIALLY_CANCELLED` 상태와 잔액 14,000원을 확인했다.

![영화 예매 좌석 부분 취소 후 잔액 14,000원](docs/4주차/toss-test-reservation-partial-cancel.png)

</details>

<details>
<summary>4. 남은 금액 전체 취소 결과</summary>

같은 예매의 남은 14,000원을 취소해 `CANCELLED` 상태와 잔액 0원을 확인했다.

![영화 예매 전체 취소 후 CANCELLED 상태와 잔액 0원](docs/4주차/toss-test-reservation-full-cancel.png)

</details>

### 결제 승인 전에 무엇을 검증해야 할까?

클라이언트가 보낸 주문번호와 금액은 서버의 주문 정보와 비교해야 한다. 
<br>정상적인 인증 결과를 받았더라도 다른 주문의 정보이거나 금액이 변경된 요청일 수 있기 때문이다.

| 검증 대상 | 확인하는 이유 |
| --- | --- |
| 로그인 회원과 대상 소유자 | 다른 사람의 결제를 처리하지 못하도록 한다. |
| `paymentOrderId` | 서버에서 만든 결제 주문번호와 같은지 확인한다. |
| 결제 금액 | 주문 상품, 예매 당시 가격으로 계산한 서버 금액과 비교한다. |
| `paymentKey` | 기존 결제와 다른 키를 사용하거나 다른 대상의 키를 재사용하지 못하도록 한다. |
| 현재 결제, 대상 상태 | 완료, 취소, 처리 중인 대상에 새 승인을 시작하지 않도록 한다. |
| 만료 시각과 상영 시각 | 결제할 수 없는 주문/예매를 처리하지 않도록 한다. |


서로 다른 대상에 같은 결제 키를 사용하는 경우에는 대상 행의 잠금만으로 막을 수 없다.

그래서 `payment_key`에는 단독 유니크 제약을, `(target_type, target_id)`에는 복합 유니크 제약을 함께 사용했다.

토스 응답도 그대로 저장하지 않고 결제 키, 주문번호, 총액, 통화와 상태별 필수 값이 예상한 내용인지 검증했다.

### 결제 상태와 주문/예매 상태를 나눈 이유

토스 응답을 받지 못했다고 주문을 취소하면 실제로는 결제된 자원을 다른 사람에게 제공할 수 있다. 그래서 결과를 확인할 수 없는 상태를 실패와 구분했다.

| 상황 | 결제 상태 | 매점 주문, 영화 예매 상태 |
| --- | --- | --- |
| 결제 대기 | 아직 결제 행 없음 | `PENDING_PAYMENT` |
| 승인 요청 시작 | `PROCESSING` | `PAYMENT_PROCESSING` |
| 승인 결과 미확정 | `UNKNOWN` | `PAYMENT_PROCESSING` 유지 |
| 승인 완료 | `COMPLETED` | 매점 `COMPLETED`, 예매 `CONFIRMED` |
| 명확한 승인 거절 | `FAILED` | `PAYMENT_FAILED` |
| 취소 요청 시작 | `CANCEL_PROCESSING` | 기존 완료, 부분 취소 상태 유지 |
| 취소 결과 미확정 | `CANCEL_UNKNOWN` | 기존 완료, 부분 취소 상태 유지 |
| 취소 거절 확인 중 | `CANCEL_REJECTED_VERIFY` | 기존 완료, 부분 취소 상태 유지 |
| 부분 취소 완료 | `PARTIALLY_CANCELLED` | `PARTIALLY_CANCELLED` |
| 전액 취소 완료 | `CANCELLED` | `CANCELLED` |

미결제 대기 대상이 만료되면 대상은 `EXPIRED`로 변경된다. 명확히 승인에 실패한 대상은 다음 자원 해제 작업에서 `CANCELLED`로 변경하며 재고/좌석을 복원한다.

결제 행은 최초 승인 요청을 검증한 뒤 생성한다. 따라서 주문/예매만 만들고 아직 승인을 요청하지 않았다면 결제 조회에서 결제 정보가 없다는 응답을 받을 수 있다.

---

### 토스에서 받은 정보 중 어떤 것을 저장할까?

토스 응답 전체를 저장하기보다 서비스 조회, 중복 요청 처리와 복구에 필요한 정보를 골랐다.

| 저장 정보 | 필요한 이유 |
| --- | --- |
| 대상 타입, ID, `paymentOrderId` | 우리 주문/예매와 토스 결제를 연결한다. |
| `paymentKey` | 이후 Payment Gateway 조회와 취소에 사용한다. |
| 최초 결제 금액 `amount` | 승인 검증과 누적 취소 금액 계산의 기준이다. |
| 남은 금액 `balanceAmount` | 여러 번 취소한 뒤 환불 가능한 잔액을 관리한다. |
| 상태, 결제 수단, 승인 시각, 취소 사유 | 처리 결과와 현재 결제 정보를 조회한다. |
| 취소 요청 ID, 금액, 취소 전 잔액, 항목, 요청/완료 시각 | 같은 취소를 구분하고 미확정 결과를 복구한다. |

토스의 `totalAmount`는 최초 금액으로 유지되고 `balanceAmount`는 취소 후 남은 금액을 나타낸다.

`PaymentCancellation`에 요청별 이력을 저장하고, `payment_cancellation_item`에는 매점 상품 ID, 수량 또는 상영 좌석 ID, 수량 1을 기록한다. 전체 취소 이력을 응답에 모두 넣지는 않고 중복 방지와 결과 반영에 사용한다.

카드번호 같은 결제수단의 원본 정보는 현재 서비스 기능에 필요하지 않아 저장하지 않는다.

#### 우리 서비스와 Payment Gateway가 관리할 데이터

우리 서비스는 회원이 어떤 상품, 좌석을 구매했는지, 언제까지 자원을 확보할지, 취소 후 무엇을 복원할지 관리한다. PG는 결제수단을 통한 실제 승인/취소를 처리한다.

따라서 **우리 DB를 롤백해도 PG에서 이미 성공한 결제나 취소가 함께 되돌아가는 것은 아니다.** 두 시스템의 결과를 확인하고 맞추는 과정이 필요하다.

#### 결제를 조회할 때마다 토스 API를 호출해야 할까?

현재는 `COMPLETED`, `PARTIALLY_CANCELLED`, `FAILED`, `CANCELLED`처럼 처리가 확정된 상태는 DB에서 조회한다. 진행 중이거나 결과가 미확정이면 토스 API로 승인이나 취소 여부를 다시 확인한다(PG 재조회).

모든 조회가 외부 통신을 기다리면 서비스의 조회 속도와 가용성이 결제사의 응답에 직접 영향을 받기 때문이다.

### 전체 취소와 부분 취소는 어떻게 처리할까?

전체 취소는 현재 남은 결제 금액을 취소한다. 부분 취소를 먼저 했다면 이미 복원한 상품과 좌석을 제외하고 남은 항목만 복원해야 한다.

부분 취소에서는 클라이언트에게 환불 금액을 직접 받지 않는다. 매점은 취소할 상품/수량, 영화 예매는 취소할 상영 좌석 ID를 받고 **서버가 구매 당시 가격으로 금액을 계산한다.**

매점은 `StoreOrderItem.unitPrice`, 예매는 `ReservationSeat.price`를 사용하므로 현재 상품, 좌석 가격이 바뀌어도 실제 구매 금액을 기준으로 취소한다.

토스 취소 API에는 `paymentKey`와 취소 사유를 전달하며, 부분 취소에는 계산한 `cancelAmount`를 함께 보낸다.
```json
{
  "requestId": "d057624a-2a93-4929-a215-da7bb0b9b778",
  "cancelReason": "상품 일부 취소",
  "items": [
    { "productId": 1, "quantity": 1 }
  ]
}
```

영화 예매의 부분 취소에서는 `items` 대신 `screeningSeatIds`를 전달한다. 새로운 취소에는 새 `requestId`를, 같은 취소의 재시도에는 기존 ID를 사용한다.

#### 여러 번 부분 취소하면 남은 금액은 어떻게 관리할까?

```text
최초 결제 금액 20,000원
→ 8,000원 취소: 잔액 12,000원
→ 5,000원 취소: 잔액  7,000원
```

최초 금액은 변경하지 않고 취소가 확인될 때 잔액을 변경한다. 누적 취소 금액은 최초 금액과 잔액의 차이로 계산할 수 있다.

Payment Gateway 응답의 잔액이 `취소 전 잔액 - 이번 취소 금액`과 일치하는지도 확인한다. 잔액이 남으면 `PARTIALLY_CANCELLED`, 0원이 되면 `CANCELLED`로 변경한다.

| 상황 | 현재 처리 |
| --- | --- |
| 이미 취소된 결제의 전체 취소 재요청 | 저장된 결과를 반환하고 취소, 복원을 반복하지 않는다. |
| 이미 취소한 좌석 또는 남은 수량을 초과한 요청 | 좌석별 취소 여부와 상품별 누적 취소 수량을 기준으로 거부한다. |
| 서버 계산 금액이 현재 잔액보다 큰 요청 | Payment Gateway 호출 전에 거부한다. |
| 같은 요청 ID로 다른 사유, 항목 전달 | 기존 요청과 비교해 충돌로 처리한다. |
| 이전 취소 결과가 미확정인데 새로운 취소 요청 | 이전 결과가 확인될 때까지 새 취소를 시작하지 않는다. |
| 취소 요청 중 Payment Gateway 통신 실패 | 미확정 상태를 남기고 자원을 유지한 뒤 조회나 같은 요청의 재시도로 확인한다. |

취소 결과를 반영할 때는 대상 행을 다시 잠그고 결제 잔액, 취소 완료 기록, 주문/예매 상태와 자원 복원을 같은 트랜잭션에서 처리한다.

부분 취소로 해제한 좌석을 다른 예매가 다시 점유한 경우도 고려했다. 이후 원래 예매를 전체 취소해도 이미 취소한 좌석은 다시 해제하지 않고, 현재 남은 좌석만 처리한다.

영화 예매의 새로운 취소 요청은 상영 시작 전에 접수되어야 한다. 이미 접수한 요청의 재시도는 최초 요청을 이어서 처리한다.

---

### 결제 요청의 멱등성

#### 멱등성이란 무엇이고, 결제에서 왜 필요할까?

멱등성은 같은 요청을 여러 번 보내도 승인이나 취소가 한 번만 반영되는 성질이다. 토스에서 결제를 처리했지만 응답이 끊기면 사용자는 같은 요청을 다시 보낼 수 있다. 이때 이중 결제, 중복 환불, 재고나 좌석의 중복 복원을 막기 위해 멱등성이 필요하다.

#### 같은 승인이나 취소 요청이 다시 들어오면 어떻게 처리할까?

| 요청 | 우리 서버의 처리 | 토스에 보내는 멱등키 |
| --- | --- | --- |
| 승인 | 완료된 결제는 저장된 결과를 반환한다. 승인 결과가 미확정이면 토스 API로 결과를 다시 확인한다. | `confirm-{paymentOrderId}` |
| 전체 취소 | 완료된 취소는 저장된 결과를 반환한다. 미확정 요청은 기존 사유와 키를 재사용하고, 거절 확정 후 시작하는 새 요청에는 서버가 새 요청 ID를 발급한다. | 최초 `cancel-{paymentOrderId}` / 새 요청 `cancel-{paymentOrderId}-{requestId}` |
| 부분 취소 | 클라이언트는 새 취소마다 `requestId`를 만들고, 재시도할 때는 요청 내용과 ID를 유지한다. 서버는 결제와 요청 ID로 기존 취소 이력을 확인한다. | `cancel-{paymentOrderId}-{requestId}` |

#### 토스는 멱등성을 어떻게 제공할까?

토스 API의 POST 요청에 `Idempotency-Key` 헤더를 보낸다. 최초 요청부터 15일 동안 같은 키로 같은 작업을 다시 보내면 토스가 중복 처리를 방지한다. 첫 요청이 처리 중이면 `IDEMPOTENT_REQUEST_PROCESSING` 오류를 받을 수 있다. 

### 동시성 제어와 멱등성은 어떤 차이가 있을까?

동시성 제어는 **여러 요청이 같은 자원을 동시에 변경할 때** 처리 순서를 조정한다. 예를 들어 두 사람이 같은 좌석을 예매하면 좌석 행을 잠가 한 요청씩 점유 여부를 확인한다.

멱등성은 **같은 요청이 반복될 때** 그 효과를 한 번만 반영한다. 예를 들어 부분 취소의 응답이 끊겨 같은 `requestId`로 다시 요청하면, 이미 처리한 취소 이력을 확인해 환불과 좌석 해제를 반복하지 않는다.

### 외부 API 통신 방식

#### Feign Client, RestClient, WebClient의 특징과 장단점은 무엇일까?

| 방식 | 특징 | 장점 | 단점 |
| --- | --- | --- | --- |
| Feign Client | 인터페이스에 경로, 메서드, 요청과 응답 타입을 선언하면 구현체가 HTTP 요청을 보낸다. | 여러 API의 호출 규격을 인터페이스에서 한눈에 볼 수 있고 반복되는 호출 코드를 줄일 수 있다. | Spring Cloud OpenFeign 의존성과 설정을 관리해야 한다. 인증, 타임아웃, 오류 처리 설정은 인터페이스 선언과 별도로 살펴봐야 한다. |
| RestClient | 메서드 체인으로 URL, 헤더, 본문을 구성하는 동기 HTTP 클라이언트다. | 요청 구성과 응답 처리 순서가 코드에 드러난다. 기존 Spring MVC 구성에서 사용할 수 있다. | 응답을 기다리는 동안 호출 스레드가 대기한다. 호출이 늘면 API별 요청 코드를 직접 관리해야 한다. |
| WebClient | Reactor 기반의 논블로킹 HTTP 클라이언트다. | 여러 외부 호출을 비동기로 조합하거나 스트리밍 응답을 처리하기 좋다. | Reactor의 실행 및 오류 처리 흐름을 이해해야 한다. JPA 같은 블로킹 호출과 함께 사용할 때 실행 경계를 고려해야 한다. |

### 현재 프로젝트에서는 어떤 방식을 선택했고, 왜 적절할까?

**RestClient를 선택했다.** 

현재 프로젝트는 Spring MVC와 JPA를 사용한다. 결제 승인과 취소는 DB에 처리 중 상태를 저장하고, 토스 응답을 받은 뒤 새 트랜잭션에서 결과를 반영하는 순서로 진행된다. RestClient를 쓰면 이 순서에 맞춰 요청 구성과 응답 검증, 오류 처리 지점을 읽을 수 있다.

또한 연동 대상이 토스 한 곳이고 승인, 조회, 취소 세 가지 호출만 필요했다. 기존 Spring MVC 구성에서 RestClient를 사용할 수 있었고, 요청별 헤더와 본문, 응답 처리를 TossPaymentGateway에서 직접 확인하기 쉬워 이 방식을 선택했다.
### 토스 API가 실패하면 주문도 바로 실패로 바꿔야 할까?

명확한 승인 거절과 결과를 알 수 없는 통신 실패를 구분해야 한다고 생각했다. 
<br>인증 오류나 서버 오류까지 모두 결제 거절로 처리하면 이미 승인된 결제의 자원을 복원할 수 있기 때문이다.

| 상황 | 현재 처리와 이유 |
| --- | --- |
| 명확한 승인 거절 | 결제와 대상을 실패 상태로 바꾸고 다음 자원 해제 작업에서 복원한다. |
| 승인 타임아웃 | 실제 승인 여부를 모르므로 `UNKNOWN`으로 두고 자원을 유지한다. |
| 취소 타임아웃 | `CANCEL_UNKNOWN`으로 두고 취소가 확인될 때까지 복원하지 않는다. |
| 명확한 취소 거절 | `CANCEL_REJECTED_VERIFY`로 저장한 뒤 토스 잔액을 확인한다. 잔액이 그대로면 해당 요청을 실패로 기록하고 새 취소를 허용한다. 조회가 실패하면 다음 복구 주기에 확인을 이어간다. |
| 주문번호나 금액이 다르거나 잔액이 누락된 응답 | 미확정 상태로 관리한다. 실제 잔액 0원은 값이 들어온 경우에만 인정한다. |
| PG는 성공했지만 DB 반영 실패 | 남아 있는 처리 중 상태를 재조회하여 확인한 결과를 다시 반영한다. |
| 이전 요청의 응답이 늦게 도착 | 처리 단계와 현재 취소 요청 ID를 비교해 다음 요청을 덮어쓰지 않도록 한다. |

#### 외부 호출을 DB 트랜잭션 밖에서 실행하는 이유

토스 응답을 기다리는 동안 잠금을 유지하면 결제사의 지연이 다른 주문과 예매의 잠금 대기로 이어질 수 있다.

```text
첫 번째 트랜잭션
대상 잠금 → 요청 검증 → 처리 중 상태 저장 → 커밋

트랜잭션 밖
토스 API 호출

두 번째 트랜잭션
대상 잠금 → 현재 요청/응답 검증 → 결제 상태, 자원 반영 → 커밋
```

`PaymentService`는 외부 호출을 트랜잭션 없이 수행하고, 필요한 DB 구간만 `TransactionTemplate`으로 묶는다. 외부 결제와 DB 변경을 함께 롤백할 수 없으므로 중간 상태를 남겨 나중에 확인할 수 있게 했다.

#### 미확정 상태를 자동으로 다시 조회하는 이유

주문 기한이 지났다는 이유만으로 `PAYMENT_PROCESSING`의 자원을 해제하면 실제로 승인된 주문의 자원을 다른 사람에게 제공할 수 있다.

승인 결과가 미확정이면 주문/예매 만료 시각 이후에 토스 API로 승인 여부를 확인한다. 토스 조회가 `NOT_FOUND_PAYMENT`를 반환하고 만료 시각에서 30분이 더 지났다면 승인 실패로 확정한다. 좌석/재고는 자원 해제 작업에서 반환한다. 취소 결과가 미확정이면 다음 복구 주기부터 토스 API로 취소 여부를 확인한다(PG 재조회).

각 스케줄 작업은 처리가 끝난 뒤 30초 후 다시 실행한다. 대상이 없어도 후보를 찾는 DB 조회는 발생하지만, Payment Gateway 조회는 대상이 있을 때만 수행한다. 자동 복구에서 승인/취소 POST 요청을 반복하지는 않는다.

Payment Gateway 취소 성공 후 재고 복원 중 DB 처리가 실패하는 상황도 모의하여, 롤백된 처리 상태를 다음 조회에서 복구할 수 있는지 확인한다. 잘못된 키나 설정처럼 조회만으로 해결되지 않는 원인은 수정과 별도 재처리가 필요하다.

---

### Webhook을 적용한다면 어떤 역할을 맡게 될까?

>Webhook은 상태가 바뀐 시스템이 등록된 수신 서버로 이벤트를 보내주는 방식이다. 
>>우리 서버가 계속 조회해야만 변경을 아는 구조를 보완할 수 있다.

현재 일반 결제 흐름에서는 `PAYMENT_STATUS_CHANGED`를 중심으로 검토할 수 있다. 

예를 들어 토스에서 승인은 끝났는데 우리 서버가 응답을 받지 못하면 결제는 `UNKNOWN`으로 남을 수 있다. 현재는 결제 조회와 스케줄러로 결과를 확인한다. 

Webhook을 도입하면 토스에서 상태 변경 이벤트가 도착했을 때 결제 결과를 확인해 우리 DB에 반영할 수 있다. 

미확정 결제가 없어도 스케줄러가 30초 간격으로 DB에서 복구 대상을 찾는 점이 신경 쓰였다. Webhook을 도입하면 상태 변경 이벤트가 도착한 결제를 확인하는 방식으로 바꿔, 이 주기적 조회 작업을 없앨 수 있겠다고 생각했다. 

Webhook은 아직 구현하지 않았지만 추후에 구현해야겠다고 생각했다. 

### 새롭게 알게 된 점!!

이번 결제 연동에서는 **요청이 실패한 것과 결과를 모르는 것이 다르다**는 점을 알게 되었다. 응답을 받지 못했다고 재고를 복원하거나 새 취소를 실행하면 실제 결제 결과와 서비스 데이터가 달라질 수 있다.

또한 DB 트랜잭션으로 외부 결제까지 함께 롤백할 수는 없어서, 처리 중 상태와 요청 이력을 저장하고 나중에 결과를 확인하는 과정이 필요하다는 점을 이해했다.

락은 같은 데이터를 사용하는 요청의 순서를 조정하고, 멱등성은 같은 업무의 반복 실행을 막는다는 점을 알게되었고. 상황에 맞도록 각각을 알맞는 전략을 잘 사용해야겠다고 생각했다.


</details>

---

<details>
<summary>5주차 미션</summary>

## Docker로 실행 환경을 만들고 GitHub Actions로 배포하기

Spring Boot 앱을 Docker 이미지로 만들고, 로컬에서는 Compose로 앱과 MySQL을 함께 실행했다. 
<br>배포 환경은 EC2에서 Nginx와 앱을 컨테이너로 실행하고 MySQL은 RDS를 사용하도록 구성했다.

배포된 Swagger UI : http://15.165.195.218/swagger-ui/index.html#/

```text
로컬: 브라우저 → localhost:8080 → Spring Boot(app) → MySQL(db:3306)
배포: 브라우저 → EC2 Nginx(:80) → Spring Boot(cgv-app:8080) → RDS MySQL(:3306)
```

### Dockerfile

>`Dockerfile` 은 Gradle의 `bootJar`로 만든 실행용 JAR을 Java 21 런타임 이미지에 복사한다. 

Gradle 빌드는 이미지 밖에서 실행하기 때문에 최종 이미지에는 앱을 실행하는 데 필요한 JAR과 런타임만 들어간다. .dockerignore에서도 실행용 JAR 하나만 빌드 컨텍스트에 포함하도록 했다.

### 로컬에서 앱과 MySQL 실행

`docker-compose.yaml`에는 `app`과 `db`를 정의했다. 
<br>Compose 네트워크에서 앱은 MySQL에 `db:3306`으로 접속한다. 

DB 헬스체크가 앱 계정으로 `SELECT 1`을 실행해 성공한 뒤 앱을 시작하도록 했다.

저장소 루트의 `.env`에 `COMPOSE_MYSQL_ROOT_PASSWORD`와 `COMPOSE_MYSQL_PASSWORD`, JWT·토스 테스트 설정을 넣고 아래 명령으로 실행한다. 호스트에서는 `127.0.0.1:8080`으로 앱에 접속한다.

```bash
bash ./gradlew bootJar
docker compose up -d --build
docker compose ps
curl -i http://127.0.0.1:8080/api/movies
```

`db`가 `healthy`이고 앱이 `200`을 반환하면 연결된 것이다. 새 DB라면 영화 목록이 비어 있을 수 있다. `docker compose down`으로 종료해도 이름이 지정된 DB 볼륨은 남는다.

![Docker Desktop에서 실행 중인 spring-cgv-24th Compose 프로젝트](docs/5주차/docker-desktop-containers.png)

- `spring-cgv-24th` : 앱과 MySQL을 묶은 Compose 프로젝트
- `spring-cgv-local` : 단독 실행을 확인할 때 만든 앱 컨테이너

### CI, CD

| 워크플로 | 실행 조건 | 하는 일 |
|------| --- | --- |
| CI   | `master`를 대상으로 PR을 열거나 업데이트할 때 | Java 21과 테스트 전용 MySQL로 `test bootJar`를 실행하고, Docker 이미지 빌드와 Compose 설정을 확인한다. 테스트가 실패하면 Gradle 리포트를 보관한다. |
| CD   | PR이 실제로 `master`에 병합됐을 때 | 병합된 커밋으로 CI를 다시 호출한다. 통과하면 CI가 만든 JAR로 `linux/amd64` 이미지를 빌드하고, 병합 커밋 SHA를 태그로 붙여 Docker Hub에 올린다. 이후 EC2에 배포한다. |

```text
PR 열기 or 업데이트 → Gradle 테스트 → Docker 빌드·Compose 설정 검사
PR 병합 → 병합 커밋 테스트 → JAR 전달 → Docker Hub 게시 → EC2 배포 → API 응답 확인
```

PR을 열었을 때 테스트한 코드와 최종 병합 커밋이 달라질 수 있으니 배포 직전에 실제 병합 커밋을 다시 검증하고, 그때 만든 JAR을 이미지에 넣어 테스트한 버전과 배포하는 버전을 맞췄다.

### 환경변수 설정 값

| 위치 | 설정                                                                                                  |
| --- |-----------------------------------------------------------------------------------------------------|
| GitHub Actions Variables | `DOCKERHUB_USERNAME`, `EC2_HOST`                                                                    
| GitHub Actions Secrets | `DOCKERHUB_TOKEN`,`EC2_SSH_KEY`,`EC2_KNOWN_HOSTS`                                                   
| EC2의 `~/cgv-deploy/.env` | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, JWT,TOSS 시크릿 키 |

### 검증 결과

| 확인 항목             | 결과 |
|-------------------| --- |
| 로컬 Docker,Compose | 앱 컨테이너가 비관리자 계정으로 실행되고, Compose의 MySQL에 연결한 상태에서 `GET /api/movies`가 HTTP `200`을 반환했다. |
| PR CI             | Gradle 테스트, Docker 이미지 빌드, Compose 설정 검사를 통과했다. [CI 실행 기록](https://github.com/9dongs/spring-cgv-24th/actions/runs/42796552971) |
| 병합 후 테스트와 이미지 게시  | `master` 병합으로 CD가 시작됐고, 병합 커밋 테스트와 Docker Hub 이미지 게시를 통과했다. [CD 실행 기록](https://github.com/9dongs/spring-cgv-24th/actions/runs/42801466207) |
| EC2 배포            | 환경변수 파일을 수정하고 CD를 다시 실행했다. Nginx를 통한 `GET /api/movies`가 HTTP `200`을 반환해 배포를 통과했고, 브라우저에서 공개 Swagger 화면이 열리는 것도 확인했다. [성공한 배포 기록](https://github.com/9dongs/spring-cgv-24th/actions/runs/42801466207/job/129793286692) |

Swagger에서 `GET /api/movies`를 펼치고 **Try it out → Execute**를 누르면 배포된 API의 응답을 확인할 수 있었다.

### 겪었던 오류 
#### 첫 배포에서 `502`가 발생

첫 배포에서는 Nginx 설정 검사를 통과했지만, Nginx가 앱의 `8080`번 포트에 접속할 때 `Connection refused`가 발생했다. EC2에서 RDS에 직접 접속해 `SELECT 1`이 성공하는 것을 확인한 뒤, 같은 이미지로 앱을 실행해 시작 로그를 확인했다.

EC2의 `.env`에서 줄바꿈이 깨져 사용자명과 비밀번호 등 다음 줄의 설정이 `SPRING_DATASOURCE_URL` 값에 이어져 있었다. MySQL 드라이버가 이 JDBC URL을 거부하면서 Spring Boot가 기동하지 못했다. `.env`를 `KEY=value` 한 줄에 하나씩 다시 저장하고 CD를 재실행하자 `GET /api/movies`가 HTTP `200`을 반환했다.

### 무중단 배포 방식 비교

| 방식    | 트래픽을 전환하는 방법 | 검토할 점 |
|-------| --- | --- |
| 롤링    | 여러 앱 인스턴스를 한 번에 일부씩 새 버전으로 교체한다. | 교체 중에도 요청을 받을 인스턴스가 남아 있어야 한다. |
| 블루/그린 | 기존 앱을 실행한 채 새 앱을 띄워 검증한 뒤 트래픽을 한 번에 전환한다. | 앱 두 개를 동시에 띄울 자원이 필요하다. 문제가 생기면 연결을 이전 앱으로 되돌릴 수 있다. |
| 카나리   | 일부 트래픽만 새 앱에 보내고, 응답과 오류를 확인한 뒤 비율을 늘린다. | 트래픽 비율을 조절하고 버전별 상태를 관찰할 수 있어야 한다. |

현재 CD는 앱 컨테이너 하나를 교체하므로 교체 중에 요청이 잠시 끊길 수 있다. 

단일 EC2에서 무중단으로 확장한다면 새 앱을 먼저 실행하고 정상 응답을 확인한 뒤 Nginx의 연결 대상을 바꾸는 블루/그린 방식을 고려할 수 있다. 

두 버전이 함께 떠 있는 동안에는 DB 스키마 호환성과 결제 만료 스케줄러의 동시 실행을 확인해야 한다고 한다.

### 새롭게 알게 된 점

배포 플로우를 알게 되었다.
```text
브라우저 → EC2의 Nginx 컨테이너 → Spring Boot 컨테이너 → AWS RDS(MySQL) 
```

컨테이너에서 `localhost`는 그 컨테이너 자신을 가리킨다. 

앱 컨테이너에서 Mac의 MySQL에 접근할 때는 `host.docker.internal`을 썼고, Compose에서는 `db`, EC2에서는 RDS 엔드포인트를 쓴다. 

연결 오류와 실제 DB 이름을 먼저 확인해야 한다는 걸 배웠다.

Docker 이미지는 배포할 코드 버전을 담고, EC2의 `.env`는 RDS 접속 정보처럼 앱이 실행될 때 필요한 설정을 전달한다. 이 둘을 분리해 둔 덕분에 `.env`를 고친 뒤 새 커밋을 만들 필요 없이 같은 버전을 다시 배포할 수 있었다.

```text
EC2에서 Docker Hub 이미지 내려받기
  → .env를 전달해 새 앱 컨테이너 시작
  → Nginx 설정 검사 후 다시 읽기
  → Nginx를 거쳐 GET /api/movies가 HTTP 200을 반환하는지 확인
```

영화 목록 API는 RDS를 조회하므로, 이 요청 한 번으로 Nginx가 앱에 요청을 전달하는지와 앱이 DB에 연결되는지를 함께 확인할 수 있었다.

</details>

---

<details> 
<summary>6주차 미션</summary>

## 팀 단위과제
팀 - Nailroad
- 아키텍처 구조도

    ![Nailroad AWS 인프라 및 Grafana Cloud 모니터링 아키텍처](docs/6주차/nailroad-infrastructure.png)

- SLI/SLO 설정

    | 대상 | SLI | SLO |
    | --- | --- | --- |
    | **디자인 이미지 로딩 성공률** | 화면에 표시할 이미지 중 정상 로딩을 완료한 건수 ÷ 전체 로딩 시도 건수 | 최근 4주간 **99% 이상** |
    | **디자인 이미지 로딩 속도** | 화면에서 로딩을 시작해 **1.5초 이내**에 완료한 건수 ÷ 전체 로딩 시도 건수 | 최근 4주간 **95% 이상** |
    | **견적 사진 업로드 성공률** | 저장소에 업로드가 완료된 건수 ÷ 유효한 업로드 시도 건수 | 최근 4주간 **99% 이상** |
    | **견적 사진 업로드 속도** | **5초 이내**에 업로드를 완료한 건수 ÷ 유효한 업로드 시도 건수 | 최근 4주간 **95% 이상** |
    
    두 SLI의 분모는 **운영 환경에서 Nginx가 받은 견적 제출 요청**

- Alert 기준 설정

    | 알림 | 초기 발동 기준 | 담당자의 첫 확인 |
    | --- | --- | --- |
    | **긴급 · API 접속 불가** | 외부에서 `/actuator/health`를 **1분마다** 호출. 비정상 응답 또는 **3초 타임아웃**이 **3회 연속** 발생 | Nginx와 앱 컨테이너 상태, 최근 배포 확인 |
    | **경고 · 견적 제출 실패 증가** | 최근 **10분간** 견적 제출 실패 **3건 이상** | HTTP 상태와 `error_code`로 실패 유형 확인 |
    | **경고 · 견적 제출 지연** | 최근 **15분간** 대상 요청 **20건 이상**이고, **500ms 이내 성공률이 90% 미만** | Nginx 요청시간과 DB 커넥션 대기 상태 확인 |
    | **경고 · 계측 중단** | Actuator 수집 상태가 **5분 연속** 비정상이거나 수집 데이터가 없음 | Alloy 상태와 수집 엔드포인트 확인 |
    
    수신 채널 예시 : Discord → **`#nailroad-alerts`**
    
    스터디 자료 활용…?! https://dldusgh318.github.io/posts/Grafana-Cloud-%EB%8C%80%EC%8B%9C%EB%B3%B4%EB%93%9C%EC%99%80-Discord-%EC%95%8C%EB%A6%BC/
    
    **요청이 0건인 구간은 SLI를 미산출로 표시**하고, 수집이 끊긴 경우에는 계측 중단 알림

- 수집할 Telemetry

    | 신호 | 수집할 값 | 용도 |
    | --- | --- | --- |
    | **Metrics/요청 품질** | Nginx 접근 로그에서 `전체 대상 요청 수`, `성공·실패 건수`, `500ms 이내 성공 건수` 집계 | SLO 계산과 실패·지연 알림 |
    | **Metrics /원인 조사** | Actuator에서 **30초마다** `JVM 힙 사용량`, `DB 커넥션 풀 사용·대기 수` 수집 | 메모리나 DB 커넥션 병목 확인 |
    | **Events** | 운영 배포 결과마다 `시각`, `환경`, `커밋 SHA`, `성공 여부` 기록 | 장애가 배포 직후 시작됐는지 확인 |
    | **Logs** | Nginx의 요청 결과와 Spring Boot의 예외 로그를 `request_id`로 연결 | 실패 요청 한 건의 원인 조회 |
    | **Traces** | API와 PostgreSQL 중 지연 구간을 구분하기 어려워지면 `HTTP 요청 → JDBC 호출`부터 계측 | 느린 요청이 시간을 쓴 구간 확인 |
    
    **Alloy → Grafana Cloud Prometheus/Loki**
    
    메트릭 라벨에는 `environment`, `route`, `status`처럼 값의 종류가 제한된 항목을 쓰고, `request_id`는 개별 로그에서 검색

- 로깅 컨벤션 
    - **형식**: JSON. `timestamp` UTC, `duration_ms`와 `status`는 숫자로 기록합니다.
    - **이벤트와 결과**: `event: "estimate.submit"`,`outcome: "success"/"rejected"/"failure"`로 기록합니다. <br>정상 완료는 `INFO`, 재시도 후 복구는 `WARN`, 견적 저장을 완료하지 못한 서버 오류는 `ERROR`입니다.
    - **이벤트 원인을 파악하는 데 필요한 추가 정보**: `context`를 사용한다. 추가 정보가 없으면 `context`를 생략하고, 파일 크기는 바이트 단위의 숫자로 기록한다. 실제 파일명, 사진 URL, 요청 본문은 기록에서 제외한다.
    - **요청 연결**: Nginx에서 생성한 `request_id`를 Spring Boot에 전달하고, 앱 로그에는 MDC로 같은 값을 넣는 방식으로 맞춥니다. 예외 원인과 스택은 기존 전역 예외 처리 지점에서 한 번 기록합니다.
    - **수집 제외**:  인증 토큰, 쿠키, 요청 본문, 견적 사진 URL, 상세 위치, 고객 자유 입력 내용입니다. Nailroad의 견적 엔티티에 사진 URL과 위치, 고객 요청사항이 있으므로 로그를 만들 때 필요한 필드만 골라 기록합니다.

    ```json
  // 예시
    {
      "timestamp": "2026-11-17T06:00:00Z",
      "level": "ERROR",
      "service": "nailroad-api",
      "environment": "prod",
      "event": "estimate.image.upload",
      "outcome": "failure",
      "request_id": "req-8f39",
      "status": 504,
      "duration_ms": 5002,
      "error_code": "IMAGE_UPLOAD_TIMEOUT",
      "context": {
        "image_role": "estimate_reference",
        "file_size_bytes": 1048576,
        "mime_type": "image/jpeg",
        "failure_stage": "storage_upload"
      }
    }
    ```

## 모니터링 시스템 구축

모니터링 스택으로 Spring Boot Actuator, Micrometer, Prometheus, Grafana를 사용했다.

Spring Boot 4.1.1의 Actuator와 Micrometer로 HTTP 요청 수, 응답 시간, JVM 상태, HikariCP 커넥션 풀 상태를 계측했다. 

Micrometer의 Prometheus 레지스트리는 이 메트릭을 내부 관리 포트의 `app:8081/actuator/prometheus`에서 제공한다.

Prometheus 3.16.0은 해당 엔드포인트를 15초마다 읽어 시계열로 저장한다. 

Grafana 13.3.1은 Prometheus를 데이터 소스로 연결해, 예매와 매점 주문의 요청량·지연·오류율을 DB 커넥션 대기와 같은 시간대에 비교할 수 있게 구성했다.

처음에는 Docker Compose로 앱, MySQL, Prometheus, Grafana를 함께 실행했다.
기존 로컬 데이터를 활용한 테스트에서는 Compose의 `-f -` 옵션으로 DB 접속 주소를 덮어써 앱 컨테이너를 맥의 MySQL(`host.docker.internal:3306`)에 연결했다.

## 예매 매점 주문 모니터링 대시보드 구축 

처음에는 로컬 Grafana 화면에서 상영 회차 조회 API(`GET /api/screenings`)의 RPS와 p95 패널을 직접 만들었다. 이 과정에서 Prometheus 데이터 소스를 연결하고 각 지표를 조회하는 방법을 확인했다.

![Grafana 화면에서 직접 만든 상영 회차 조회 대시보드](docs/6주차/grafana-screenings-dashboard.png)

로컬 Grafana 화면에서 저장한 대시보드는 해당 Grafana의 데이터베이스에만 보관된다.

하지만 대시보드 JSON과 자동 등록 설정, Prometheus 데이터 소스 설정을 저장소에 넣으면 예매,매점 주문 대시보드를 팀원도 같은 구성으로 실행할 수 있어
<br>추후에 프로젝트를 진행할 때 팀원이 Docker Compose로 Grafana를 실행하면 같은 쿼리, 단위, 패널 배치가 자동으로 적용되어 협업에 용이하다는 걸 알게되었다. 

추가적으로 쿼리나 패널의 변경 이력은 Git에서 검토할 수 있고, Grafana 데이터 볼륨을 새로 만들어도 저장소의 설정으로 대시보드를 복원할 수 있다는 점을 알게 되어 코드 작성으로 변경하였다.

![파일에서 자동 등록한 CGV 예매·매점 주문 생성 대시보드](docs/6주차/grafana-creation-dashboard.png)

응답 코드별 RPS 패널에서 예매·매점 주문 생성의 `201` 성공 응답과 예매 요청의 `409` 충돌 응답이 구분되어 기록되는 것을 확인했다.

| 패널 | 구성 이유 |
| --- | --- |
| 생성 요청량(RPS)과 p95 응답 시간 | `POST /api/reservations`와 `POST /api/theaters/{theaterId}/store/orders`의 부하와 지연을 같은 시간대에 비교한다. 매점 주문의 영화관 ID는 경로 템플릿으로 집계한다. |
| 생성 5xx 오류율 | 각 API에서 서버 오류가 난 요청의 비율을 확인한다. 정상 요청만 들어온 구간은 0%, 요청이 없던 구간은 빈 값으로 표시한다. |
| DB 커넥션 대기 수 | p95가 상승한 구간에 CGV 앱의 HikariCP 커넥션 대기도 증가했는지 확인한다. |
| API별 응답 코드 RPS | `201` 생성 성공과 `409` 충돌의 초당 건수를 비교한다. 예매 좌석 경합이나 매점 재고 부족이 발생한 구간을 찾을 수 있다. |

로컬 Swagger에서 테스트 계정으로 로그인해 상영 시작 전 회차의 빈 좌석으로 예매하고, 재고가 있는 상품으로 매점 주문을 생성한다. Prometheus 수집 간격을 두고 요청을 반복한 뒤 응답 코드 패널에서 `201`을 확인한다. 

좌석 중복 요청의 `SEAT409`와 재고 초과 주문의 `STORE_STOCK409`는 각 패널의 `409` 시계열에서 확인할 수 있다. 두 API에서 `201`은 결제 대기 상태의 생성 성공을 뜻한다.

## 매점 주문 생성 부하 테스트

`POST /api/theaters/{theaterId}/store/orders`를 k6로 테스트했다. 사전 요청 1건으로 주문 생성을 확인한 뒤, 가상 사용자(VU)를 1명, 3명, 5명으로 늘렸다. 각 VU는 같은 상품을 한 개씩 주문하고 응답을 받은 뒤 1초를 쉬었다.

| VU | `201 Created` 성공 | 평균 성공 처리량 | k6 p95 |
| --- | ---: | ---: | ---: |
| 1 | 30/30 | 0.98 req/s | 20.88 ms |
| 3 | 90/90 | 2.95 req/s | 19.58 ms |
| 5 | 150/150 | 4.92 req/s | 21.23 ms |

본 테스트의 270건이 모두 성공했다. Prometheus에서도 사전 요청을 포함해 `201`이 271건 증가했다. `404`와 `409`는 증가하지 않았고, `5xx` 응답과 DB 커넥션 대기는 관측되지 않았다.

![매점 주문 생성 부하 테스트의 Grafana 결과](docs/6주차/grafana-store-order-load-test.png)

Grafana의 요청량 최고점은 4.00 req/s였다. Grafana는 1분 이동 구간의 요청량을 표시해 부하가 바뀌는 지점에 앞 단계가 함께 반영된다. k6의 4.92 req/s는 5 VU 단계 약 30.5초의 평균이다.

가상 사용자가 1명에서 5명으로 늘면서 성공 처리량도 약 5배 증가했고, p95는 약 20~21 ms로 유지됐다. 요청 사이에 1초 대기하는 이 시나리오에서 5 VU, 약 4.92 req/s까지 성공적으로 처리하는 것을 확인했다.

</details>

---

<details>
<summary>7주차 미션</summary>

## 1. Spring 트랜잭션 전파 속성

전파 속성은 Spring 빈의 트랜잭션 메서드에 진입할 때 기존 트랜잭션에 참여할지, 새로 열지, 트랜잭션 없이 실행할지를 정한다. 논리 트랜잭션은 메서드별 경계이고, 물리 트랜잭션은 DB가 실제로 커밋하거나 롤백하는 단위다.

| 전파 속성 | 기존 트랜잭션이 있을 때 | 기존 트랜잭션이 없을 때 | 사용 상황 |
| --- | --- | --- | --- |
| `REQUIRED` | 기존 트랜잭션에 참여 | 새 트랜잭션 시작 | Spring 기본값. 예매 생성과 좌석 점유를 같은 단위로 처리한다. |
| `REQUIRES_NEW` | 기존 트랜잭션을 일시 중지하고 새 트랜잭션 시작 | 새 트랜잭션 시작 | 부모 작업과 독립적인 커밋이 필요한 감사 기록 등에 사용한다. |
| `SUPPORTS` | 기존 트랜잭션에 참여 | 트랜잭션 없이 실행 | 트랜잭션 참여가 선택적인 조회에 사용한다. |
| `MANDATORY` | 기존 트랜잭션에 참여 | 예외 발생 | 호출자가 트랜잭션을 열었어야 하는 보조 작업의 진입 조건을 강제한다. |
| `NOT_SUPPORTED` | 기존 트랜잭션을 일시 중지하고 실행 | 트랜잭션 없이 실행 | 외부 API 호출처럼 DB 트랜잭션 바깥에서 수행할 작업에 사용한다. |
| `NEVER` | 예외 발생 | 트랜잭션 없이 실행 | 트랜잭션 안에서 호출하면 안 되는 작업의 진입 조건을 강제한다. |
| `NESTED` | 지원하는 매니저에서 기존 물리 트랜잭션 내 세이브포인트로 중첩 실행 | 새 트랜잭션 시작 | JDBC 작업 일부를 되돌린 뒤 바깥 트랜잭션을 이어갈 때 사용한다. |


- **`REQUIRED`의 롤백 범위**는 내부 메서드와 외부 메서드가 공유하는 물리 트랜잭션이다.
- **`REQUIRES_NEW`와 `NESTED`의 커밋 범위**를 구분해야 한다.
  - `REQUIRES_NEW`는 독립적으로 커밋하고, 바깥 트랜잭션이 커넥션을 점유한 상태에서 안쪽 커넥션을 추가로 요청할 수 있다.
  - `NESTED`는 세이브포인트까지 부분 롤백하며 최종 커밋은 바깥 트랜잭션이 결정한다.
- **호출 경로와 격리 수준**도 같이 확인해야 한다. 기본 프록시 방식에서는 같은 객체 내부에서 메서드를 직접 호출하면 그 메서드의 전파 설정이 적용되지 않는다. 기존 트랜잭션에 참여하면 기본적으로 바깥쪽 격리 수준과 타임아웃을 따른다.

## 2. CGV 트랜잭션 분석

> 트랜잭션 경계: DB 작업을 어디까지 묶어서 반영하거나 되돌릴지 정하는 범위

| 기능           | 한 트랜잭션 | Why                                                                      |
|--------------| --- |--------------------------------------------------------------------------|
| 영화 예매/취소     | 예매할 때 좌석을 ID 순으로 잠근 뒤, 예매 정보와 좌석 점유, 변경 이력을 함께 저장한다. 취소할 때도 예매 상태 변경과 좌석 해제를 함께 처리한다. | 같은 좌석을 고른 요청은 앞선 요청이 끝난 뒤 점유 여부를 확인한다. 저장에 실패하면 예매와 좌석 변경을 함께 되돌린다.      |
| 매점 주문 생성     | 상품 ID 순으로 재고 행을 잠근 뒤 주문 저장과 재고 차감을 함께 처리한다. | 주문이 실패했을 때 차감된 재고도 되돌릴 수 있다. 여러 상품을 주문할 때 잠금 순서를 맞춰 교착 상태가 생길 가능성을 줄인다.  |
| 매점 재고 등록/보충  | 같은 트랜잭션에서 영화관 행을 먼저 잠근 뒤 상품의 재고를 새로 등록하거나 수량을 늘린다. | 재고 행이 아직 없을 때도 영화관 행을 기준으로 요청을 순서대로 처리해 중복 등록을 막는다.                      |
| 토스 결제 승인/취소  | 결제 준비 상태 저장과 결과 반영에 각각 트랜잭션을 사용한다. 그 사이에 토스 API를 호출한다. | 토스 응답을 기다리기 전에 DB 잠금을 풀 수 있다. 결과가 불확실하면 복구 배치가 저장된 결제 상태를 바탕으로 다시 확인한다.  |
| 미결제 좌석/재고 정리 | 만료 후보 ID를 먼저 조회한다. 각 건은 별도 트랜잭션에서 잠근 뒤 상태를 다시 확인하고 좌석이나 재고를 돌려준다. | 후보를 읽은 뒤 결제가 완료될 수 있어서 해제 직전의 상태로 판단한다. 한 건이 실패해도 해당 건만 되돌리고 다음 건을 처리한다. |
| 영화/회차 조회와 캐시 | DB 조회에는 읽기 전용 트랜잭션을 사용한다. 영화 목록이 캐시에 있으면 바로 반환하고, 영화 등록이 커밋되면 목록 캐시를 비운다. | 반복 조회에서 DB 접근을 줄인다. 등록을 확정한 뒤 캐시를 비워 이후 조회에 새 영화가 반영되게 한다.               |

결제와 미결제 정리에는 `NOT_SUPPORTED`를 적용하고, DB 작업이 필요한 구간만 `TransactionTemplate`로 묶는다.

### 트랜잭션 분석 중 상영 회차 동시 등록 문제 발견

기존 `createScreening()`은 겹치는 회차가 있는지 확인하고 회차와 좌석을 한 트랜잭션에서 저장했다. 동시 요청이 서로의 커밋 전에 중복 검사를 끝내면 두 요청 모두 검사를 통과했다. DB의 유니크 제약은 상영관과 시작 시각의 조합에 적용돼, 시작 시각이 다른 두 회차는 시간이 겹쳐도 둘 다 등록될 수 있었다.

별도 DB 세션에서 상영관 행을 잠가 두 요청이 중복 검사를 마친 뒤 외래 키 확인 단계에서 기다리게 했다. 잠금을 풀자 두 요청 모두 등록에 성공했다...!!

#### 개선

등록 트랜잭션을 시작하면 일반 조회보다 먼저 상영관 행을 `PESSIMISTIC_WRITE`로 잠그도록 바꿨다. 겹치는 회차를 검사하고 회차와 좌석을 저장할 때까지 같은 트랜잭션에서 잠금을 유지한다. 같은 상영관의 다음 요청은 앞선 요청이 커밋한 뒤 중복을 검사한다.

- **상영관 잠금 먼저** → 앞선 요청이 커밋한 뒤 첫 일반 조회가 실행돼 겹치는 회차를 **1건** 찾았다.
- **영화 정보 조회 먼저** → 앞선 요청이 커밋하기 전의 데이터를 기준으로 중복을 검사해 **0건**을 반환했다.

수정한 앱을 로컬 MySQL에서 다시 검증했다. 한 건은 **HTTP 201**, 다른 한 건은 **HTTP 409 (`SCREENING409`)**를 반환했고, 해당 상영관에는 회차 한 건과 좌석 64석만 저장됐다.

## 3. 인덱스 종류와 사용 기준

| 종류             | 무엇을 저장하고 어떻게 찾나 | 장점과 적합한 상황 | 비용과 제약 |
|----------------| --- | --- | --- |
| B-Tree         | 키를 정렬해 트리의 각 노드에 저장한다. 현재 노드의 키와 비교해 다음 가지를 고른다. 전통적인 B-Tree는 중간 노드에도 레코드나 레코드 참조를 둘 수 있다. | 찾는 키가 내부 노드에 있으면 단건 조회를 그곳에서 끝낼 수 있다. 키 순으로 범위 탐색도 가능하다. | 삽입·삭제 시 균형을 유지하기 위해 노드를 분할하거나 병합할 수 있다. |
| B+Tree         | 중간 노드의 키를 보고 맨 아래 노드(리프)까지 내려간다. 리프에 인덱스 레코드를 모아두고, 리프끼리는 키 순서대로 연결한다. | 범위의 시작점을 찾은 뒤 리프를 이어서 읽을 수 있다. 기간 범위 조회나 인덱스 순서와 맞는 정렬에 유리하다. | 단건 조회도 리프까지 내려간다. 쓰기 시 인덱스를 갱신하며 페이지 분할이 생길 수 있다. |
| Hash           | 키를 해시 함수에 넣어 저장할 칸(버킷)을 정한다. 조회할 때도 같은 함수로 칸을 찾고 그 안에서 원래 키를 비교한다. | 전체 키의 동등 비교를 빠르게 처리한다. MySQL `MEMORY` 엔진의 용도처럼 정확한 키 조회가 반복되는 경우에 적합하다. | 키 순서가 없어 범위와 정렬에 쓰기 어렵다. 충돌이나 같은 키가 많은 경우 버킷 탐색 비용이 커진다. |
| 비트맵            | 값마다 어떤 행이 해당하는지 0과 1로 표시해 저장한다. 첫째·셋째 행이 예매 완료면 `예매 완료 → [1, 0, 1]`로 저장한다. 여러 조건은 같은 행의 표시를 AND·OR로 합쳐 처리한다. | 상태·분류 등 값의 종류가 적고 읽기가 많은 분석 쿼리에 유리하다. Oracle 데이터 웨어하우스에서 활용된다. | 데이터 변경 시 비트맵도 갱신해야 하므로 동시 쓰기가 잦은 OLTP에서는 갱신 비용을 고려한다. |
| R-Tree         | 도형마다 전체를 감싸는 가장 작은 직사각형을 저장한다. 검색 범위와 겹치는 사각형을 따라 내려가 후보를 찾는다. | 지도에서 특정 영역에 있는 위치나 겹치는 도형을 찾을 때 유용하다. MySQL `SPATIAL` 인덱스가 이 구조를 사용한다. | 사각형들이 많이 겹치면 후보가 늘어난다. 정확한 공간 관계를 판단할 때는 실제 도형을 다시 비교할 수 있다. |
| Inverted Index (역색인) | 단어를 키로 삼아 그 단어가 들어 있는 문서 목록을 저장한다. 예를 들어 `우주 → [영화 1, 영화 3]`처럼 저장한다. MySQL InnoDB의 `FULLTEXT`가 이 구조를 사용한다. | 영화 제목이나 줄거리에 특정 검색어가 들어 있는 영화를 찾을 때 유용하다. | 검색 결과는 텍스트를 나누는 방식에 영향을 받는다. 문서가 바뀌면 관련 단어의 인덱스도 갱신해야 한다. |
| GIN            | 배열이나 문서에서 원소를 꺼내고, 원소마다 그 원소가 들어 있는 행 목록을 저장한다. PostgreSQL의 범용 역색인이다. | 배열이 특정 원소를 포함하는지, 문서에 특정 검색어가 있는지 확인할 때 유용하다. | 한 행이 여러 인덱스 항목을 만들 수 있어 삽입·수정 비용이 커질 수 있다. |
| GiST           | PostgreSQL에서 데이터 타입에 맞게 트리의 탐색 규칙을 정한다. 예약 구간을 찾을 때는 검색 시간대와 겹칠 수 있는 가지를 따라 내려간다. | 예약 기간의 겹침이나 공간 객체의 포함 관계처럼 데이터 타입에 맞는 검색에 유용하다. | 지원하는 검색 연산이 타입별로 다르다. 인덱스가 요약값으로 후보를 찾는 경우 실제 값을 다시 확인한다. |
| BRIN           | 연속된 데이터 블록을 묶어 최솟값과 최댓값 같은 요약을 저장한다. 조회 조건에 맞는 값이 들어 있을 수 있는 묶음을 읽는다. | 삽입 순서와 시각 순서가 비슷한 대용량 로그 테이블에서 적은 저장 공간으로 읽을 블록을 줄일 수 있다. | 요약 범위가 넓게 겹치면 많은 블록을 다시 읽어 조건을 검사해야 한다. |


### 도입 전에 확인할 비용과 조건

- **조회 패턴**에서 `WHERE`, `JOIN`, `ORDER BY`, 반환 건수를 확인한다.
  - 복합 인덱스는 왼쪽 선두 컬럼부터 탐색 조건을 만들 수 있으므로, 동등 조건으로 찾을 범위를 좁힌 다음 범위 조건과 정렬을 검토한다.
- **데이터 분포**를 함께 본다.
  - 대부분의 행이 조건에 맞을 때는 인덱스에서 원본 행을 여러 번 찾아가는 비용이 커진다. 반면 값의 종류가 적은 `payment.status`라도 복구 대상 상태가 드문 데이터에서는 실제로 스캔을 줄였다.
- **쓰기와 저장 비용**도 비교한다.
  - 삽입·삭제와 인덱스 컬럼 변경 시 인덱스를 갱신해야 한다.
- **실행 계획으로 확인**한다.
  - 같은 데이터와 조건에서 `EXPLAIN ANALYZE`의 실제 스캔 행 수, 정렬, 실행 시간과 반환 결과를 비교한다. 조회 빈도와 쓰기 비용을 함께 보고 중복 인덱스를 피한다.

## 적용한 성능 최적화

| 최적화 대상 | 사용한 기술 | 변경 내용과 효과 |
| --- | --- | --- |
| 영화 목록 조회 `GET /api/movies` | Spring Cache + Caffeine | 영화 목록을 앱 메모리에 5분간 저장하고, 영화 등록이 커밋되면 캐시를 비운다. 캐시 적중 구간에서 300건을 요청했을 때 영화 목록 SELECT가 300회에서 0회로 줄었다. |
| 상영 회차 시간 중복 검사 `POST /api/screenings` | MySQL 복합 인덱스 + JPA `@Index` | `(auditorium_id, ends_at, starts_at)` 인덱스로 해당 상영관의 회차를 찾고 이미 끝난 회차를 걸러낸다. 실험에서 인덱스 스캔 후보가 10,040건에서 1건으로 줄었다. |
| 상영 회차 목록 조회 `GET /api/screenings` | JPQL DTO 프로젝션 | 응답에 필요한 값만 `ScreeningResDTO`로 직접 조회한다. 요청당 SELECT는 1회이며, 조회 컬럼이 26개에서 11개로 줄었다. |
| 미확정 결제 복구 배치 | MySQL 보조 인덱스 + JPA `@Index` | `payment(status)` 인덱스로 복구 대상 상태의 결제를 먼저 찾는다. 미확정 상태가 드문 실험에서 결제 인덱스 스캔이 반환한 후보가 9,000건에서 100건으로 줄었다. |

## 로컬 실험 결과

| 실험 | 비교 지표 |      적용 전 |       적용 후 |
| --- | --- |----------:|-----------:|
| 영화 목록 캐시 | HTTP p95 |  8.248 ms |   2.137 ms |
| 상영 회차 중복 검사 인덱스 | MySQL 실행 시간 중앙값 |  3.810 ms | 0.00171 ms |
| 상영 회차 목록 DTO 조회 | HTTP p95 | 35.443 ms |  11.626 ms |
| 예매 좌석 조회 실험 (순차 요청) | 클라이언트 응답 시간 p95 |  5.878 ms |   4.679 ms |
| 미확정 결제 복구 배치 인덱스 | MySQL 실행 시간 중앙값 |   2.19 ms |   0.166 ms |

앱별로 50건씩 6회 측정하며 먼저 실행할 앱을 번갈아 바꿨다.

동시 요청은 1건이고, 응답 본문 전체를 읽을 때까지의 시간을 기록했다.

### 1. 영화 목록에 캐시 적용

`GET /api/movies`는 모든 사용자에게 동일한 영화 목록을 반환한다. 이 데이터는 조회가 반복되고 영화 정보가 바뀌는 빈도가 낮아서, 단일 로컬 앱의 Caffeine 캐시에 저장했다.

- **읽기**는 Look-Aside로 동작한다. `movieList` 캐시의 `all` 키에 불변 DTO 목록을 저장한다. 같은 키의 동시 미스는 조회 결과를 공유한다.
- **만료**는 저장 후 5분으로 설정했다. 영화 목록은 잠시 이전 정보가 표시되어도 예매 가능 여부나 결제 판단에 영향을 주지 않는다. DB에 직접 반영한 변경은 캐시가 만료되거나 무효화된 후 조회에 반영된다.
- **무효화**는 영화 등록을 커밋한 뒤 수행한다. 롤백하면 기존 캐시가 유지되고, 트랜잭션 안에서 목록을 읽으면 그 트랜잭션의 데이터를 조회한다.


### 2. 상영 회차 중복 검사에 인덱스 적용

`POST /api/screenings`는 등록할 상영관에서 기존 시작 시각이 신규 종료 시각보다 이르고, 기존 종료 시각이 신규 시작 시각보다 늦은 회차를 찾는다. 집계로 중복 여부를 판단하므로 정렬 단계는 없다.

복합 인덱스는 동등 조건인 `auditorium_id`, 이미 종료된 회차를 걸러내는 범위 조건인 `ends_at`, 남은 시간 조건을 인덱스에서 평가할 수 있게 하는 `starts_at` 순서로 구성했다. 최근 회차를 등록하는 실험에서 과거 회차가 많아 종료 시각 조건이 후보를 크게 줄였다.

과거 회차를 추가해 총 102,000건을 만들었다. 상영관 ID 1과 구간을 고정하고 `EXPLAIN ANALYZE`의 결과를 비교했다.


| 비교 항목 | 적용 전 | 적용 후 |
| --- | --- | --- |
| 사용한 인덱스 | 기존 유니크 인덱스 `(auditorium_id, starts_at)` | `idx_screening_auditorium_ends_starts` |
| 실행 계획 | 시작 시각으로 범위 스캔 후 테이블 행에서 종료 시각 검사 | 종료 시각으로 커버링 범위 스캔 후 인덱스에서 시작 시각 검사 |
| 인덱스 스캔이 반환한 후보 | 10,040건 | 1건 |
| DB 실행 시간 | 3.86 ms | 0.00179 ms |
| 중복 등록 API 응답 | `409 SCREENING409` | `409 SCREENING409` |

**인덱스 적용 전**

![상영 회차 중복 검사 인덱스 적용 전 터미널 출력](docs/7주차/screening-index-before.png)

**인덱스 적용 후**

![상영 회차 중복 검사 인덱스 적용 후 터미널 출력](docs/7주차/screening-index-after.png)


### 3. 상영 회차 목록을 DTO로 직접 조회

`GET /api/screenings`는 기존에도 `EntityGraph`로 회차와 연관 엔티티를 SQL 한 번에 읽었다. 응답에는 영화 설명, 영화관 주소, 상영관 기본 가격 같은 필드가 필요하지 않아 JPQL 생성자 표현식으로 `ScreeningResDTO`를 직접 조회하도록 변경했다.

- 요청당 SELECT는 1회이며, SQL 결과 컬럼은 26개에서 11개로 줄었다.
- 총 좌석 수는 SQL에서 행 수와 열 수를 곱해 구한다. 시작 시각과 회차 ID 순 정렬을 유지했다.

### 4. 예매 화면에서 좌석을 먼저 조회

`GET /api/screenings/{screeningId}/seats`에 좌석을 먼저 읽는 방식을 적용했다. 좌석이 있으면 `screening_seat.screening_id` 외래 키가 회차의 존재를 보장하므로 좌석을 바로 반환한다. 좌석이 비어 있을 때만 회차를 확인한다. 기존 회차에는 빈 배열을, 없는 회차에는 `SCREENING404`를 반환한다.

좌석 64개인 회차에 전후 각각 300건을 차례로 요청했다. SELECT는 요청당 **2회 → 1회**로 줄었고, 클라이언트 응답 시간 p95는 **5.878 → 4.679 ms**였다.

서버 응답 시간 p95를 재측정했을 때는 좌석만 요청한 경우 **2.19 → 1.34 ms**, 영화·회차 목록도 함께 요청한 경우 **9.13 → 8.45 ms**였다. 목록 조회를 함께 요청한 실험에서 좌석 요청을 보내고 응답 본문을 다 읽을 때까지의 클라이언트 p95는 **13.67 → 14.14 ms**였다.

서버 응답 시간 자체는 줄었는데 클라이언트 시간이 늘어난 이유는 잘 모르겠다... 추후에 계속 확인해볼 예정이다.

#### 예매 생성/취소에서 실행되는 SQL

| 선택한 좌석 | 예매 생성 SELECT | 예매 생성 INSERT / UPDATE | 결제 대기 예매 취소 SELECT / UPDATE |
| ---: | ---: | ---: | ---: |
| 1석 | 3회 | 2 / 1회 | 3 / 2회 |
| 4석 | 6회 | 5 / 4회 | 3 / 5회 |
| 8석 | 10회 | 9 / 8회 | 3 / 9회 |

### 5. 미확정 결제 복구 배치에 상태 인덱스 적용

결제 복구 배치는 지정된 결제 ID 범위에서 복구 가능한 상태를 찾는다. 승인 결과를 확인하는 건은 예매 또는 매점 주문의 만료 시각도 검사한다. 조건에 맞는 결제를 ID 오름차순으로 기본 5건 가져온다.

`Payment`에 `@Index(name = "idx_payment_status", columnList = "status")`를 추가했다. 

예매 결제 100,000건 중 복구 대상 상태가 100건인 데이터로 비교했다.

적용 후에는 새 인덱스로 상태 조건에 맞는 100건을 읽고 만료 조건을 검사한 뒤 결제 ID로 정렬했다. **반환된 결제 5건과 순서는 전후 동일했다.**

DB 실행 시간은 **2.19 ms → 0.166 ms**로 줄었다.

**인덱스 적용 전**

![미확정 결제 복구 배치 인덱스 적용 전 터미널 출력](docs/7주차/payment-index-before.png)

**인덱스 적용 후**

![미확정 결제 복구 배치 인덱스 적용 후 터미널 출력](docs/7주차/payment-index-after.png)

복구 대상 5건이 ID 범위 앞쪽에 모여 있으면 기존 PK 스캔이 일찍 끝날 수 있을거 같다.

### Grafana에서 조회 API 비교

같은 로컬 MySQL 데이터로 코드 수정 전 앱을 실행하고 Grafana 화면을 캡처해보았다.

#### 코드 수정 전

![코드 수정 전 영화 목록·상영 회차 목록 Grafana p95](docs/7주차/grafana-code-original.png)

#### 코드 변경 후

![실험 버전의 영화 목록·상영 회차 목록 Grafana p95](docs/7주차/grafana-code-optimized.png)

| 조회 API | 코드 수정 전 | 실험 버전 |
| --- | ---: | ---: |
| 영화 목록 | 13.87 ms | 9.13 ms |
| 상영 회차 목록 | 50.05 ms | 33.42 ms |

### 새롭게 알게 된 점

조회와 저장을 한 트랜잭션으로 묶어도 동시 요청이 어떤 순서로 실행되는지 확인해야 한다는 걸 배웠다. 같은 상영관에 회차를 등록할 때는 아래 순서로 처리해야 앞선 요청이 저장한 회차를 중복 검사에서 볼 수 있었다.

```text
상영관 행 잠금 → 겹치는 회차 검사 → 회차와 좌석 저장 → 커밋
```

복합 인덱스를 만들 때는 실제 데이터에서 어떤 조건이 후보를 많이 줄이는지 보는 게 중요했다. 과거 회차가 많은 데이터에서는 신규 회차가 시작하기 전에 끝나는 회차를 먼저 걸러내는 게 효과적이었다. `EXPLAIN ANALYZE`에서 인덱스가 실제로 반환한 행 수를 비교해 그 이유를 확인할 수 있었다.

영화 목록에 캐시를 붙이면서 데이터를 얼마나 오래 저장할지와 언제 비울지를 함께 정해야 한다는 걸 배웠다. 영화 등록이 커밋된 뒤 캐시를 비우면 다음 조회부터 등록된 영화를 목록에 담을 수 있다.

좌석 조회 실험에서는 SELECT 횟수와 서버 응답 시간이 줄었어도, 부하가 섞인 상황에서 클라이언트가 응답을 다 받는 시간은 늘 수 있다는 걸 확인했다. 성능 수치를 비교할 때는 어떤 요청을 보냈고 어디서 시간을 쟀는지도 함께 적어야 한다는 걸 배웠다.

</details>

---

<details>
<summary>8주차 미션</summary>

## 1. 비동기 처리 정리

### 동기/비동기와 블로킹/논블로킹의 차이

**동기/비동기**는 호출한 작업의 결과를 어떻게 다루는지로 구분한다. 동기는 결과를 받은 다음 이어서 진행하고, 비동기는 작업을 맡긴 뒤 다음 단계로 넘어가고 결과는 `Future`, 콜백, 이벤트 등으로 전달받는다.

**블로킹/논블로킹**은 호출한 스레드가 기다리는 방식으로 구분한다. 블로킹은 호출이 끝날 때까지 스레드가 멈춰 있고, 논블로킹은 호출이 바로 반환되어 스레드가 다른 일을 할 수 있다.

| 조합 | 예시 | 호출한 스레드의 상태 |
| --- | --- | --- |
| 동기 + 블로킹 | `RestClient`로 토스 승인 API를 호출하고 응답을 기다린다. | 응답이 올 때까지 멈춰 있다. |
| 동기 + 논블로킹 | 논블로킹 소켓을 반복해서 확인하며 직접 결과를 얻는다. | 멈추지는 않지만 완료 여부를 계속 확인한다. |
| 비동기 + 블로킹 | 별도 스레드에 작업을 맡기고 바로 `Future.get()`을 호출한다. | 작업은 다른 스레드가 하지만 결과가 나올 때까지 멈춰 있다. |
| 비동기 + 논블로킹 | 작업을 맡기고 `CompletableFuture.thenAccept()`로 완료 후 동작을 등록한다. | 바로 다음 일을 진행한다. |

구분할 때는 어떤 스레드를 기준으로 보는지 정해야 한다. `@Async` 메서드를 호출한 요청 스레드는 바로 다음 일을 하지만, 그 메서드 안에서 블로킹 API를 호출하면 작업 스레드는 멈춰 있다.

### `@Async`는 어떻게 동작할까?

`@EnableAsync`를 설정하면 Spring이 `@Async`가 붙은 빈을 프록시로 감싼다. 외부에서 메서드를 호출하면 프록시가 호출을 가로채 지정한 Executor에 작업을 제출하고, 호출자에게는 바로 반환한다.

```text
호출자 → 프록시 → Executor에 작업 제출 → 호출자에게 바로 반환
                        ↓
                 작업 스레드가 실제 메서드 실행
```

#### Self-Invocation 문제는 왜 발생하고, 어떻게 해결할까?

같은 객체 안에서 `this.method()`로 호출하면 프록시를 거치지 않는다. 그래서 `@Async`가 무시되고 **호출한 스레드에서 그대로 실행된다.** 예외도 발생하지 않아 알아차리기 어렵다.

| 해결 방법 | 설명 |
| --- | --- |
| 별도 빈으로 분리 | 비동기 메서드를 다른 빈에 두고 주입받아 호출한다. 호출이 프록시를 거치고 책임도 나뉜다. |
| 자기 자신 주입 | `@Lazy`로 자신의 프록시를 주입받아 호출한다. 동작하지만 순환 참조 형태가 된다. |
| AspectJ 위빙 | 프록시 대신 바이트코드에 비동기 처리를 넣는다. 내부 호출에도 적용되지만 위빙 설정이 필요하다. |

현재 프로젝트는 **별도 빈으로 분리하는 방식**을 사용했다. 커밋 이벤트를 받는 `NotificationEventListener`와 `@Async` 메서드가 있는 `NotificationService`를 나눠서 호출이 프록시를 거치도록 했다.

### 스레드 풀 설정과 스레드 수를 늘릴 때 고려할 점

| 설정 | 의미 |
| --- | --- |
| `CorePoolSize` | 기본으로 유지하는 스레드 수 |
| `QueueCapacity` | Core 스레드가 모두 일하고 있을 때 대기시킬 수 있는 작업 수 |
| `MaxPoolSize` | 큐까지 가득 찼을 때 늘릴 수 있는 최대 스레드 수 |

```text
작업 제출 → Core 스레드 사용 → 큐에 대기 → Max까지 스레드 추가 → 거부 정책 실행
```

Core가 다 찼다고 바로 Max까지 늘어나는 것이 아니라 **큐가 먼저 채워진다.** 큐를 무제한으로 두면 Max까지 늘어날 일이 없고, 작업이 메모리에 계속 쌓일 수 있다.

스레드를 늘릴 때는 아래 내용을 같이 확인해야 한다.

- **작업의 성격**: CPU를 많이 쓰는 작업은 코어 수보다 스레드가 훨씬 많아지면 컨텍스트 스위칭 비용이 커진다. 외부 응답을 기다리는 I/O 작업은 스레드를 더 두는 것이 도움이 될 수 있다.
- **DB 커넥션**: 작업 스레드도 커넥션을 사용한다. 스레드만 늘리면 커넥션을 기다리게 되고, 사용자 요청이 쓸 커넥션까지 부족해질 수 있다.
- **메모리와 외부 시스템**: 스레드마다 스택 메모리를 사용하고, 동시에 나가는 요청이 늘어 외부 API의 호출 한도를 넘을 수 있다.

## 2. CGV 서비스에 비동기 처리 적용

### 어떤 기능에 적용했고, 왜 선택했을까?

**매점 결제 완료 알림**에 적용했다. 현재는 외부 발송 API가 없어서 `notification` 테이블에 알림을 저장하고, `Thread.sleep()`으로 1초의 지연을 재현했다.

알림은 결제가 확정된 뒤의 후속 작업이다. 알림이 1초 걸린다고 해서 이미 끝난 결제의 응답까지 1초 늦어질 필요는 없고, 알림이 실패했다고 결제를 실패로 바꿔서도 안 된다고 생각했다.

### 응답 전에 끝나야 하는 작업과 이후에 해도 되는 작업

> 구분 기준: 이 작업이 실패하면 사용자에게 "성공"이라고 응답해도 되는가?

| 작업 | 처리 시점 | 이유 |
| --- | --- | --- |
| 좌석 점유, 재고 차감 | 응답 전 | 늦게 처리하면 같은 좌석이나 재고를 여러 명에게 판매할 수 있다. |
| 토스 승인 결과 검증과 결제 상태 저장 | 응답 전 | 사용자에게 결제 성공이라고 알리려면 결과가 DB에 확정되어 있어야 한다. |
| 매점 결제 완료 알림 | 응답 후 | 조금 늦어도 결제 결과에는 영향이 없다. |
| 미결제 예매 만료 | 10분 뒤 | 정해진 시각에 처리하는 작업이라 요청 스레드가 기다릴 이유가 없다. |

### 커밋된 뒤에 비동기 작업 시작하기

`@Async`는 다른 스레드에서 실행되어 결제 트랜잭션과 묶이지 않는다. 결제 트랜잭션 안에서 바로 호출하면 커밋 전에 알림이 실행되거나, 롤백된 결제의 알림이 저장될 수 있다.

그래서 결제 완료 시 이벤트를 발행하고, `@TransactionalEventListener(AFTER_COMMIT)`에서 커밋을 확인한 뒤 작업을 제출했다.

```text
요청 스레드: 결제 상태 저장 → 이벤트 발행 → 커밋 → 작업 제출 → 응답
작업 스레드:                                      └→ 알림 저장 (별도 트랜잭션)
```

### 스레드 풀 설정

기능마다 풀을 나눠서 알림 작업이 밀려도 예매 만료 메시지 발행에 영향을 주지 않게 했다.

| 풀 | Core | Queue | Max | 거부 정책 |
| --- | ---: | ---: | ---: | --- |
| `notificationExecutor` | 2 | 20 | 4 | `AbortPolicy` |
| `reservationExpirationExecutor` | 1 | 100 | 2 | `AbortPolicy` |

알림 작업은 저장할 때 DB 커넥션을 하나씩 사용한다. HikariCP 기본 커넥션이 10개라서 알림이 몰려도 사용자 요청이 쓸 커넥션이 남도록 Max를 4로 제한했다. 예매 만료 발행은 메시지만 보내고 끝나는 짧은 작업이라 스레드를 적게 두고 큐를 크게 잡았다.

`CallerRunsPolicy`는 큐가 가득 차면 요청 스레드가 알림을 직접 처리해 결제 응답이 다시 느려진다. 응답 시간을 지키기 위해 거부하고 로그를 남기는 `AbortPolicy`를 선택했다.

### 비동기 작업에서 예외가 발생하면?

작업 스레드의 예외는 호출한 스레드로 전파되지 않는다. `processAsync()` 안에서 예외를 잡아 `eventId`와 원인을 로그로 남기고, 작업 제출이 거부된 예외는 리스너에서 기록한다.

| 상황 | 결제 응답 | 알림 |
| --- | --- | --- |
| 알림 처리 중 예외 | `200`, 결제 `COMPLETED` | 0건, 실패 로그 1건 |
| 1초 걸리는 작업 40건을 한 번에 제출 | 해당 없음 (리스너 직접 호출) | 24건 저장, 16건 거부 |

40건 중 24건은 Max 4개와 큐 20개를 더한 수와 같았다. **로그는 남지만 실패하거나 거부된 작업을 다시 실행할 방법이 없다**는 점이 `@Async`의 한계였다.

### 적용 전후 비교

실제 HTTP로 결제 승인 API를 호출했고 토스 응답은 모의 처리했다. 첫 요청은 워밍업으로 제외하고 5건씩 측정했다. 동기는 테스트에서 `notificationExecutor`를 `SyncTaskExecutor`로 바꿔 요청 스레드에서 실행한 결과다.

| 지표 (중앙값) | 동기 | `@Async` |
| --- | ---: | ---: |
| 사용자 응답 시간 | 1,034 ms | 23 ms |
| 요청부터 알림 저장 완료까지 | 1,032 ms | 1,033 ms |

사용자 응답 시간은 1,034 ms에서 23 ms로 줄었다. 알림이 완료되기까지는 두 방식 모두 약 1초가 걸렸다. 비동기 처리로 사용자가 알림 저장 완료를 기다리는 시간을 줄일 수 있음을 확인했다.

![터미널에서 확인한 매점 결제 API 동기·비동기 응답 시간 측정 로그](docs/8주차/notification-timing.png)

## 3. 메시징 시스템 적용

### RabbitMQ를 선택한 이유

| 기술 | 장점 | 현재 프로젝트에서 판단한 점 |
| --- | --- | --- |
| Redis Stream | 이미 Redis를 쓰고 있다면 추가 인프라 없이 사용할 수 있다. | 현재 Redis를 사용하지 않는다. 멈춘 Consumer의 메시지 회수와 DLQ 이동도 직접 구현해야 한다. |
| **RabbitMQ** | ack, 재전달, DLX, TTL을 브로커 설정으로 사용할 수 있다. | 작업을 한 번 처리하고 끝내는 알림과 만료에 맞고, 실패 처리와 지연 메시지를 설정으로 구성할 수 있다. |
| Kafka | 메시지를 보관해 다시 읽을 수 있고 대용량 처리에 유리하다. | 지난 메시지를 다시 읽을 일이 없고 메시지 양도 적어서 파티션과 오프셋을 운영하는 부담이 더 크다. |

현재 서비스 규모와 요구사항에서는 매점 결제 완료 알림은 `@Async`로, 미결제 예매 만료는 기존 스케줄러로도 충분히 처리할 수 있다. 앞으로 후속 작업을 별도 서비스에서 처리하는 상황을 대비해 RabbitMQ를 도입해봤다. 이번 미션에서는 Consumer가 멈춘 동안 메시지가 어떻게 대기하는지, 재시도와 DLQ는 어떻게 동작하는지, 같은 메시지가 여러 번 왔을 때 중복 처리를 어떻게 막는지 직접 확인했다.

### 적용한 기능과 Producer, Consumer

| 기능 | Producer | Consumer | 클래스 |
| --- | --- | --- | --- |
| 매점 결제 완료 알림 | `publishAsync()` | `consume()` | `RabbitNotifications` |
| 미결제 예매 만료 | `publish()` | `consume()` | `ReservationExpirationMessaging` |

Producer와 Consumer가 각각 메서드 하나로 끝나서 기능별로 한 클래스에 두었다. 메시지 본문은 JSON으로 변환하고 큐 설정은 `RabbitMqConfig`에 모았다.

### 매점 결제 완료 알림의 흐름

2번에서 구현한 알림에 RabbitMQ를 연결했다. `cgv.notification.mode=rabbitmq`이면 메시지를 발행하고, 설정하지 않으면 `@Async`로 처리한다.

```text
결제 커밋 → @Async로 메시지 발행 → cgv.notifications.exchange → cgv.notifications 큐
  → Consumer가 알림 저장 → 정상 종료 시 ack → 큐에서 삭제
  → 실패하면 재시도 2번 → 계속 실패하면 cgv.notifications.dead(DLQ)
```

- **발행**할 때는 publisher confirm으로 브로커가 받았는지 확인하고, 실패하면 로그를 남긴다. 맞는 큐가 없는 메시지도 confirm은 ack로 오기 때문에 `mandatory`를 켜서 돌려받는다.
- **저장**할 때는 큐를 durable, 메시지를 persistent로 설정해 브로커가 재시작되어도 남게 했다.
- **소비**할 때는 메서드가 정상 종료된 뒤 ack를 보낸다. 처리 중 앱이 종료되면 메시지가 다시 전달된다.

Consumer 처리에 1초가 걸리는 조건에서 결제 응답 시간의 중앙값은 **22 ms**였다. 이 값은 RabbitMQ를 사용한 별도 실험에서 측정했다.

### 미결제 예매 만료에 지연 메시지 적용

기존에는 스케줄러가 30초마다 DB에서 만료된 예매를 찾아 좌석을 해제했다. 결제 기한인 10분이 지나도 다음 실행까지 좌석이 묶여 있을 수 있어서 지연 메시지를 적용했다.

```text
예매 커밋 → 대기 큐 (TTL 10분, Consumer 없음)
  → TTL 만료 → 기본 Exchange → 만료 큐 → Consumer
  → 예매 행 잠금 → 상태와 만료 시각 재확인
      ├ 결제 대기 또는 결제 실패: 좌석 해제
      └ 결제 중, 결제 완료, 취소됨: 그대로 종료
```

처음에는 상영 시작 알림을 만들었는데, 상영마다 남은 시간이 달라 지연 메시지로 바꾸기 어려웠다. 메시지별 TTL은 큐의 맨 앞에 온 메시지부터 만료되어, 5시간짜리 메시지가 앞에 있으면 뒤의 10분짜리 메시지도 기다린다. 예매 만료는 **모두 10분으로 같아서** 큐 단위 TTL로 처리할 수 있었다.

스케줄러는 없애지 않고 안전망으로 남겼다. 메시지를 발행하지 못하거나 유실되어도 다음 스케줄러 실행에서 좌석을 해제한다.

### Consumer를 중지했다가 다시 실행하면?

| 기능 | Consumer 중지 | Consumer 재시작 |
| --- | --- | --- |
| 매점 결제 완료 알림 | 큐에 1건 대기, 알림 0건 | 큐 0건, 알림 1건 |
| 미결제 예매 만료 | 큐에 1건 대기, `PENDING_PAYMENT` | 큐 0건, `EXPIRED`, 좌석 해제 |

실행용 JAR로 앱과 브로커가 중단되는 상황도 확인했다. TTL은 5초로 줄이고 스케줄러를 꺼서 메시지만으로 처리되는지 보았다.

| 상황 | 결과 |
| --- | --- |
| 예매 1초 뒤 앱을 `kill -9`로 종료하고 RabbitMQ를 `stop_app` → `start_app`으로 재시작 | 앱이 꺼진 동안 만료 큐에 1건이 남아 있었고, 앱을 다시 켜자 예매가 만료되고 좌석이 해제됐다. |
| RabbitMQ를 중단한 상태에서 예매 | 예매는 `201`로 성공하고 발행 실패 로그가 남았다. 스케줄러를 켜자 예매가 만료되고 좌석이 해제됐다. |

## 4. 안정적인 비동기 처리 고민

### 같은 메시지가 두 번 전달된다면?

Consumer가 작업을 끝내고 ack를 보내기 전에 종료되면 같은 메시지가 다시 전달된다. RabbitMQ는 **최소 한 번(at-least-once)** 전달하므로 Consumer가 중복을 처리해야 한다.

| 기능 | 중복되면 생기는 문제 | 막는 방법 | 확인 결과 |
| --- | --- | --- | --- |
| 매점 결제 완료 알림 | 같은 알림이 여러 건 저장된다. | `알림 종류:회원 ID:주문 ID`를 PK로 두고 `ON DUPLICATE KEY UPDATE`로 저장한다. | 10번 전달, 동시 호출 40번 모두 최종 1건 |
| 미결제 예매 만료 | 만료된 좌석을 다른 회원이 예매했는데 좌석이 다시 해제된다. | 예매 행을 잠그고 상태를 다시 확인한다. 좌석도 해당 예매가 점유한 것만 해제한다. | 다른 회원이 다시 예매한 뒤 10번 전달해도 새 예매와 좌석 유지 |

조회해서 없으면 저장하는 방식은 두 Consumer가 동시에 조회하면 둘 다 없다고 판단할 수 있다. 그래서 중복 여부를 DB 제약이나 행 잠금으로 확정하게 했다.

현재 중복 방지는 **DB에 저장되는 결과**에 적용된다. `Thread.sleep()`은 저장보다 먼저 실행되어 메시지가 10번 오면 10번 모두 실행된다. 실제 문자 발송을 붙인다면 발송 전에 처리 여부를 확인하고, 발송 API의 멱등 키도 사용해야 한다.

### Consumer에서 예외가 발생한다면?

재시도를 켜지 않은 채 예외를 던지면 메시지가 큐로 돌아가 바로 다시 전달되는 것을 반복한다. 그래서 재시도 횟수를 정하고, 다 쓴 메시지는 큐에 다시 넣지 않도록 `default-requeue-rejected: false`를 설정했다.

| 상황 | 매점 결제 완료 알림의 결과 |
| --- | --- |
| 2번 실패한 뒤 성공 | 3번째 시도에서 알림 1건 저장, DLQ 0건 |
| 계속 실패 | 총 3번 시도(간격 258 ms, 511 ms)한 뒤 DLQ 1건 |

예매 만료 큐에는 DLQ를 두지 않았다. 재시도까지 실패한 예매는 DB에 `PENDING_PAYMENT`로 남아 있어 스케줄러가 다시 처리한다. 반면 매점 알림은 처리할 알림이 있었다는 기록이 DB에 없어서 DLQ에 메시지를 보관했다.

### DB가 롤백되거나, 커밋 직후 메시지 발행에 실패한다면?

DB 커밋과 메시지 발행은 하나의 트랜잭션으로 묶을 수 없다.

| 상황 | 생길 수 있는 문제 | 현재 동작 |
| --- | --- | --- |
| DB 롤백 | 존재하지 않는 결제나 예매의 메시지가 나간다. | `AFTER_COMMIT`에서 발행하므로 두 기능 모두 메시지 0건을 확인했다. |
| 커밋 후 발행 실패 (예매 만료) | 만료 메시지가 사라진다. | 예매의 만료 시각이 DB에 있어 **스케줄러가 복구한다.** |
| 커밋 후 발행 실패 (매점 알림) | 결제는 완료됐는데 알림이 없다. | 결제는 `COMPLETED`, 알림은 0건이었다. **로그만 남고 유실된다.** |

같은 발행 실패인데도 결과가 달랐다. 예매 만료는 **다시 찾을 수 있는 기준이 DB에 남아 있고**, 매점 알림은 발행할 작업의 기록이 메모리에만 있었기 때문이다.

### 적용한 개선과 남은 과제

- **중복 처리 방지**: 알림은 PK, 예매 만료는 행 잠금과 상태 재확인으로 같은 메시지가 여러 번 와도 결과가 한 번만 반영되게 했다.
- **실패 처리**: 매점 알림에 재시도와 DLQ를 적용했다.
- **발행 실패 복구**: 예매 만료는 스케줄러를 안전망으로 함께 사용했다.

**Transactional Outbox 패턴은 아직 적용하지 않았다.** 매점 알림의 유실을 막으려면 결제와 같은 트랜잭션에서 발행할 알림을 `PENDING`으로 저장하고, 별도 작업이 이를 읽어 발행해야 한다. 발행한 뒤 상태를 바꾸기 전에 종료되면 같은 메시지가 다시 나갈 수 있지만, 현재 Consumer는 같은 알림을 한 건만 저장하므로 이어서 적용할 수 있다고 생각했다.

### 실행과 검증

Docker Compose에 RabbitMQ를 추가했다. 관리 화면은 `http://localhost:15672`에서 확인할 수 있다.

```bash
bash ./gradlew bootJar
docker compose up -d --build
```

전체 테스트 249건이 통과했고, 현재 CI에는 RabbitMQ가 없어 그중 7건을 건너뛴다.

![터미널에서 확인한 RabbitMQ Consumer 중단·재개, 예매 만료와 전체 테스트 249건 실행 결과](docs/8주차/notification-test-results.png)

매점 알림의 RabbitMQ 응답 시간과 예외, 풀 포화, 중복, 재시도와 DLQ, 롤백, 발행 실패 결과는 로컬에서 임시 테스트로 측정한 값이다. 이 시나리오는 아직 프로젝트 테스트에 포함하지 않았다.

### 새롭게 알게 된 점

비동기를 적용하면 작업이 빨라진다고 생각하기 쉬운데, 실제로 재보니 응답 시간만 줄고 알림이 완료되는 시간은 그대로였다. 앞으로 성능을 비교할 때는 **접수 응답 시간과 실제 작업 완료 시간을 나눠서** 봐야겠다고 생각했다.

메시징 시스템을 도입한다고 유실과 중복이 저절로 해결되지는 않는다는 걸 배웠다. RabbitMQ는 받은 메시지를 지켜주지만, 발행하기 전에 실패한 메시지는 지켜줄 수 없었다.

```text
다시 실행할 수 있는가? → 작업의 기록이 DB나 브로커에 남아 있는가
다시 실행해도 되는가? → 같은 작업이 반복되어도 결과가 같은가
```

예매 만료와 매점 알림을 비교하면서 안정적인 비동기 처리는 이 두 질문에 답할 수 있어야 한다는 걸 알게 되었다.

지연 메시지를 적용하면서는 기술의 제약에 맞는 기능을 고르는 것도 중요하다고 느꼈다. 남은 시간이 제각각인 상영 알림보다 모두 10분으로 같은 예매 만료가 RabbitMQ의 TTL에 더 잘 맞았다.

</details>
