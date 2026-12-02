package com.cgvclone.cgv.domain.cinema;

import static org.assertj.core.api.Assertions.assertThat;

import com.cgvclone.cgv.domain.cinema.dto.CinemaSimpleResponse;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cinema-cache;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@ActiveProfiles("test")
class CinemaListCacheTests {

    @Autowired
    private CinemaService cinemas;
    @Autowired
    private CinemaRepository repository;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private TransactionTemplate transactions;

    @Test
    @Sql(statements = {
            "insert into regions(region_id, name) values (1, '서울'), (2, '부산')",
            "insert into cinemas(cinema_id, region_id, name, address) values (1, 1, '서울점', '서울'), (2, 2, '부산점', '부산')"
    })
    void cachesEachListUntilAChangeCommits() {
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        for (int i = 0; i < 100; i++) {
            assertThat(cinemas.getCinemas(1L).cinemas()).extracting(CinemaSimpleResponse::cinemaId)
                    .containsExactly(1L);
        }
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        assertThat(cinemas.getCinemas(2L).cinemas()).extracting(CinemaSimpleResponse::cinemaId)
                .containsExactly(2L);
        assertThat(cinemas.getCinemas(null).cinemas()).hasSize(2);
        assertThat(cinemas.getCinemas(null).cinemas()).hasSize(2);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);

        transactions.executeWithoutResult(tx -> {
            repository.deleteById(1L);
            repository.flush();
            tx.setRollbackOnly();
        });
        long afterRollback = statistics.getPrepareStatementCount();
        assertThat(cinemas.getCinemas(1L).cinemas()).hasSize(1);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(afterRollback);

        repository.deleteById(1L);
        assertThat(cinemas.getCinemas(1L).cinemas()).isEmpty();
        assertThat(cinemas.getCinemas(null).cinemas()).extracting(CinemaSimpleResponse::cinemaId)
                .containsExactly(2L);
    }
}
