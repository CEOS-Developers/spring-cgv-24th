package com.cgvclone.cgv.domain.cinema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cinema-goods-api;MODE=MySQL",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS, statements = {
        "insert into regions(region_id, name) values (1, '서울')",
        "insert into cinemas(cinema_id, region_id, name, address) values "
                + "(1, 1, '강남', '서울'), (2, 1, '홍대', '서울'), (3, 1, '용산', '서울')",
        "insert into goods(goods_id, name, price, description, goods_image_url) values "
                + "(1, '팝콘', 3000, '고소한 팝콘', '/popcorn.png'), (2, '콜라', 1000, '탄산', null), "
                + "(3, '물', 500, '생수', null)",
        "insert into stocks(cinema_id, goods_id, quantity) values (2, 1, 8), (2, 3, 4), (1, 2, 0), (1, 1, 3)"
})
class CinemaGoodsApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    @BeforeEach
    void resetSqlCount() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
    }

    @Test
    void listsOnlyRequestedCinemaGoodsWithLocalQuantities() throws Exception {
        mockMvc.perform(get("/cinemas/1/goods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goods.length()").value(2))
                .andExpect(jsonPath("$.goods[0].goodsId").value(1))
                .andExpect(jsonPath("$.goods[0].name").value("팝콘"))
                .andExpect(jsonPath("$.goods[0].price").value(3000))
                .andExpect(jsonPath("$.goods[0].description").value("고소한 팝콘"))
                .andExpect(jsonPath("$.goods[0].goodsImageUrl").value("/popcorn.png"))
                .andExpect(jsonPath("$.goods[0].quantity").value(3))
                .andExpect(jsonPath("$.goods[1].goodsId").value(2))
                .andExpect(jsonPath("$.goods[1].quantity").value(0));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void returnsEmptyListForCinemaWithoutGoods() throws Exception {
        mockMvc.perform(get("/cinemas/3/goods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goods").isArray())
                .andExpect(jsonPath("$.goods").isEmpty());
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void returnsNotFoundForUnknownCinema() throws Exception {
        mockMvc.perform(get("/cinemas/99/goods"))
                .andExpect(status().isNotFound());
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }
}
