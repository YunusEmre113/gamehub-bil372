package edu.bil372.gamehub;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import edu.bil372.gamehub.identity.AuthRepository;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
class GameHubApplicationTest {
    @MockitoBean AuthRepository users;

    @Test
    void contextLoads() {
    }
}
