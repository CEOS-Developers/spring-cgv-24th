package com.cgvclone.cgv.domain.purchase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.cgvclone.cgv.common.exception.ErrorCode;
import com.cgvclone.cgv.common.exception.GlobalException;
import com.cgvclone.cgv.domain.purchase.dto.PurchaseCreateRequest;
import com.cgvclone.cgv.domain.purchase.dto.PurchaseItemRequest;
import com.cgvclone.cgv.domain.purchase.dto.PurchaseResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:purchase-batch;MODE=MySQL;QUERY_STATISTICS=TRUE;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS, statements = {
        "insert into users(user_id, email, name, password, role, created_at) values (1, 'buyer@test', 'buyer', 'test', 'USER', now())",
        "insert into regions(region_id, name) values (1, '서울')",
        "insert into cinemas(cinema_id, region_id, name, address) values (1, 1, 'A', '서울'), (2, 1, 'B', '서울')",
        "insert into goods(goods_id, name, price, description) values (1, '팝콘', 3000, ''), (2, '콜라', 1000, ''), (3, '물', 500, '')",
        "insert into stocks(cinema_id, goods_id, quantity) values (1, 1, 5), (1, 2, 5), (2, 3, 5)"
})
class PurchaseServiceTests {

    @Autowired
    private PurchaseService purchases;

    @Autowired
    private JdbcTemplate db;

    @Test
    @Transactional
    void loadsGoodsOnceAndMatchesQuantitiesById() {
        int before = goodsSelectCount();
        var order = purchases.createPurchase(1L, new PurchaseCreateRequest(1L, List.of(
                new PurchaseItemRequest(2L, 3), new PurchaseItemRequest(1L, 1))));

        assertThat(goodsSelectCount() - before).isEqualTo(1);
        assertThat(order.totalPrice()).isEqualTo(6000);
        assertThat(order.items()).containsExactlyInAnyOrder(
                new PurchaseResponse.Item(1L, "팝콘", 3000, 1, 3000),
                new PurchaseResponse.Item(2L, "콜라", 1000, 3, 3000));
        assertThat(remainingStock()).containsExactly(4, 2);
    }

    @Test
    void rejectsGoodsSoldOnlyAtAnotherCinema() {
        assertRejectedOrder(new PurchaseItemRequest(3L, 1), ErrorCode.STOCK_NOT_FOUND);
    }

    @Test
    void rollsBackEarlierStockDeductionWhenLaterItemIsShort() {
        assertRejectedOrder(new PurchaseItemRequest(2L, 6), ErrorCode.INSUFFICIENT_STOCK);
    }

    private void assertRejectedOrder(PurchaseItemRequest secondItem, ErrorCode expected) {
        var request = new PurchaseCreateRequest(1L, List.of(new PurchaseItemRequest(1L, 1), secondItem));
        assertThatExceptionOfType(GlobalException.class).isThrownBy(() -> purchases.createPurchase(1L, request))
                .satisfies(ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
        assertThat(remainingStock()).containsExactly(5, 5);
        assertThat(db.queryForObject("select count(*) from purchases", Integer.class)).isZero();
    }

    private List<Integer> remainingStock() {
        return db.queryForList("select quantity from stocks where cinema_id = 1 order by goods_id", Integer.class);
    }

    private int goodsSelectCount() {
        return db.queryForObject("""
                select coalesce(sum(execution_count), 0) from information_schema.query_statistics
                where lower(sql_statement) like 'select % from stocks % join goods %'
                  and lower(sql_statement) not like '%information_schema%'
                """, Integer.class);
    }
}
