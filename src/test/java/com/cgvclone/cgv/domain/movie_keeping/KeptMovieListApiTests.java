package com.cgvclone.cgv.domain.movie_keeping;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cgvclone.cgv.domain.auth.CustomUserDetails;
import com.cgvclone.cgv.domain.auth.JwtTokenProvider;
import com.cgvclone.cgv.domain.auth.VerifiedAccessToken;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:kept-movie-list;MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS, statements = {
        """
        insert into users(user_id, email, password, name, role, created_at) values
        (1, 'a@example.com', 'unused', 'A', 'USER', current_timestamp),
        (2, 'b@example.com', 'unused', 'B', 'USER', current_timestamp),
        (3, 'c@example.com', 'unused', 'C', 'USER', current_timestamp);
        """,
        """
        insert into movies(movie_id, title, content_rating_code, running_time) values
        (10, 'A', 'ALL', 90), (20, 'B', 'ALL', 100), (30, 'C', 'ALL', 110);
        """,
        """
        insert into movie_keepings(user_id, movie_id, created_at) values
        (1, 10, '2026-01-02'), (1, 20, '2026-01-01'), (2, 30, '2026-01-03');
        """
})
class KeptMovieListApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Test
    void listsOnlyCurrentUsersMoviesNewestKeepFirst() throws Exception {
        mockMvc.perform(get("/movies/keep").header("Authorization", bearerToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movies[*].movieId", contains(10, 20)));
    }

    @Test
    void returnsEmptyArrayWhenUserHasNoKeeps() throws Exception {
        mockMvc.perform(get("/movies/keep").header("Authorization", bearerToken(3L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movies").isArray())
                .andExpect(jsonPath("$.movies").isEmpty());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/movies/keep")).andExpect(status().isUnauthorized());
    }

    private String bearerToken(long userId) {
        var principal = new CustomUserDetails(new VerifiedAccessToken(userId, List.of("ROLE_USER")));
        return "Bearer " + tokenProvider.createAccessToken(principal);
    }
}
