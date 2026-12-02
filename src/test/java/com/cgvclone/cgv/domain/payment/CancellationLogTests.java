package com.cgvclone.cgv.domain.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import com.cgvclone.cgv.domain.auth.CustomUserDetails;
import com.cgvclone.cgv.domain.auth.JwtTokenProvider;
import com.cgvclone.cgv.domain.auth.VerifiedAccessToken;
import com.cgvclone.cgv.domain.purchase.PurchaseService;
import com.cgvclone.cgv.domain.purchase.dto.PurchaseCreateRequest;
import com.cgvclone.cgv.domain.purchase.dto.PurchaseItemRequest;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cancel-log;MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(statements = {
        "insert into users(user_id, email, name, password, role, created_at) values (1, 'buyer@test', 'buyer', 'test', 'USER', now())",
        "insert into regions(region_id, name) values (1, '서울')",
        "insert into cinemas(cinema_id, region_id, name, address) values (1, 1, '극장', '서울')",
        "insert into goods(goods_id, name, price, description) values (1, '팝콘', 3000, '')",
        "insert into stocks(cinema_id, goods_id, quantity) values (1, 1, 5)"
})
class CancellationLogTests {

    @Autowired MockMvc mvc;
    @Autowired PurchaseService purchases;
    @Autowired JwtTokenProvider tokens;
    @Autowired JdbcTemplate db;

    record Completion(long at, String thread) {}

    @Test
    void measuresResponseAndLogCompletionFromRequestStart() throws Exception {
        var completions = new ArrayBlockingQueue<Completion>(1);
        var sink = new AppenderBase<ILoggingEvent>() {
            @Override
            protected void append(ILoggingEvent event) {
                try {
                    Thread.sleep(300);
                    completions.add(new Completion(System.nanoTime(), Thread.currentThread().getName()));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        Logger logger = (Logger) LoggerFactory.getLogger(CancellationLog.class);
        sink.start();
        logger.addAppender(sink);
        try {
            String token = tokens.createAccessToken(new CustomUserDetails(new VerifiedAccessToken(1L, List.of("ROLE_USER"))));
            // 첫 요청으로 MVC, JPA 및 작업 스레드를 예열한다.
            for (int run = 0; run <= 3; run++) {
                var order = purchases.createPurchase(1L, new PurchaseCreateRequest(1L, List.of(new PurchaseItemRequest(1L, 1))));
                long start = System.nanoTime();
                var result = mvc.perform(post("/payments/{orderId}/cancel", order.orderId())
                        .header("Authorization", "Bearer " + token));
                long responded = System.nanoTime();
                result.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELED"));
                assertThat(db.queryForObject("select quantity from stocks where cinema_id=1 and goods_id=1", Integer.class))
                        .isEqualTo(5);
                Completion completed = completions.poll(5, TimeUnit.SECONDS);
                assertThat(completed).isNotNull();
                assertThat(completed.thread()).startsWith("cancel-log-");
                if (run > 0) {
                    System.out.printf("cancel-log run=%d responseMs=%d completionMs=%d thread=%s%n", run,
                            TimeUnit.NANOSECONDS.toMillis(responded - start),
                            TimeUnit.NANOSECONDS.toMillis(completed.at() - start), completed.thread());
                }
            }
        } finally {
            logger.detachAppender(sink);
            sink.stop();
        }
    }
}
