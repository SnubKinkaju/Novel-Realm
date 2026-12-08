package com.novelrealm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@SpringBootTest
@Import(PostgresContainerConfiguration.class)
class ApiApplicationTest {

	@Autowired
	private ThreadPoolTaskScheduler scheduler;

	@Test
	void contextLoads() {
	}

	@Test
	void aLongScheduledJobLeavesAThreadToTheOthers() {
		assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(2);
	}

}
