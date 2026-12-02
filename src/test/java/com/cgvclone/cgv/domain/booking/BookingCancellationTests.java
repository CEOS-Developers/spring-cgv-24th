package com.cgvclone.cgv.domain.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.cgvclone.cgv.common.exception.ErrorCode;
import com.cgvclone.cgv.common.exception.GlobalException;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:booking-cancel;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
class BookingCancellationTests {

    @Autowired
    private BookingService bookings;

    @Autowired
    private JdbcTemplate db;

    @Test
    @Sql(statements = {
            "insert into users(user_id, email, name, password, role, created_at) values (1, 'user@test', 'user', 'test', 'USER', now())",
            "insert into regions(region_id, name) values (1, '서울')",
            "insert into cinemas(cinema_id, region_id, name, address) values (1, 1, '극장', '주소')",
            "insert into screen_types(screen_type_id, name, row_count, column_count) values (1, '일반', 8, 8)",
            "insert into screens(screen_id, cinema_id, screen_type_id, name) values (1, 1, 1, '1관')",
            "insert into movies(movie_id, title, running_time, content_rating_code) values (1, '영화', 90, 'RATE_12')",
            "insert into showtimes(showtime_id, movie_id, screen_id, start_time) values (1, 1, 1, dateadd('DAY', 1, now()))",
            "insert into bookings(booking_id, user_id, showtime_id, status, created_at) values (1, 1, 1, 'BOOKED', now())",
            "insert into booking_seats(booking_id, showtime_id, row_no, column_no, status, created_at) values (1, 1, 1, 1, 'BOOKED', now())"
    })
    void concurrentCancellationsSucceedOnlyOnce() throws Exception {
        var start = new CyclicBarrier(2);
        Callable<Boolean> cancel = () -> {
            start.await(5, TimeUnit.SECONDS);
            try {
                bookings.cancelBooking(1L, 1L);
                return true;
            } catch (GlobalException ex) {
                assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.BOOKING_ALREADY_CANCELLED);
                return false;
            }
        };
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(cancel);
            var second = workers.submit(cancel);
            assertThat(first.get(10, TimeUnit.SECONDS)).isNotEqualTo(second.get(10, TimeUnit.SECONDS));
        }
        assertThat(db.queryForObject("select status from bookings where booking_id = 1", String.class))
                .isEqualTo("CANCELLED");
        assertThat(db.queryForObject("select status from booking_seats where booking_id = 1", String.class))
                .isEqualTo("CANCELLED");
    }
}
