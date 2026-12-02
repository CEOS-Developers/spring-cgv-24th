package com.cgvclone.cgv.domain.cinema;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cinema-list-api;MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS, statements = {
        "insert into regions(region_id, name) values (1, '서울'), (2, '부산')",
        "insert into cinemas(cinema_id, region_id, name, address) values "
                + "(10, 1, '강남점', '서울 강남구'), (20, 2, '서면점', '부산 부산진구')"
})
class CinemaListApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listsCinemasAcrossRegions() throws Exception {
        mockMvc.perform(get("/cinemas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cinemas[*].cinemaId", containsInAnyOrder(10, 20)));
    }

    @Test
    void listsOnlyCinemasInRequestedRegion() throws Exception {
        mockMvc.perform(get("/cinemas").param("regionId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cinemas.length()").value(1))
                .andExpect(jsonPath("$.cinemas[0].cinemaId").value(10))
                .andExpect(jsonPath("$.cinemas[0].name").value("강남점"))
                .andExpect(jsonPath("$.cinemas[0].address").value("서울 강남구"));
    }

    @Test
    void returnsEmptyListWhenNoCinemaMatches() throws Exception {
        mockMvc.perform(get("/cinemas").param("regionId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cinemas").isArray())
                .andExpect(jsonPath("$.cinemas").isEmpty());
    }
}
