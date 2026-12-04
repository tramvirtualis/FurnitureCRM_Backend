package com.mocan.crm;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CrmApplicationTests {

	@Autowired
	private Flyway flyway;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void shouldApplyMigrationV1_whenContextStarts() {
		MigrationInfo[] applied = flyway.info().applied();

		assertThat(applied).anySatisfy(m -> {
			assertThat(m.getVersion().getVersion()).isEqualTo("1");
			assertThat(m.getState()).isEqualTo(MigrationState.SUCCESS);
		});
	}

	@Test
	void shouldCreateTeamsAndUsersTables_whenV1Applied() {
		Integer tables = jdbcTemplate.queryForObject("""
				SELECT count(*) FROM information_schema.tables
				WHERE table_schema = 'public' AND table_name IN ('teams', 'users')
				""", Integer.class);

		assertThat(tables).isEqualTo(2);
	}

}
