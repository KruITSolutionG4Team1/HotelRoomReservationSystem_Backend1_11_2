package com.hotel.hotel_reservation_system;

import com.hotel.hotel_reservation_system.repository.TelegramNotificationRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.datasource.driver-class-name=org.postgresql.Driver"
})
class DatabaseMigrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_reservation_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TelegramNotificationRepository telegramNotificationRepository;

    @Test
    void v1MigrationAppliesAndRepositoriesLoad() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("10");

        Integer hotelCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM hotel_profile WHERE singleton_key = 1",
            Integer.class
        );
        assertThat(hotelCount).isEqualTo(1);

        Integer tableCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_type = 'BASE TABLE'",
            Integer.class
        );
        assertThat(tableCount).isEqualTo(33);

        assertThat(userRepository.count()).isZero();
        assertThat(telegramNotificationRepository.count()).isZero();
    }
}
