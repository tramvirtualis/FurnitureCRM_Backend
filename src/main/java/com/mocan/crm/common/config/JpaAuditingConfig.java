package com.mocan.crm.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Bật auditing để {@code BaseEntity} tự điền createdAt / updatedAt.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
