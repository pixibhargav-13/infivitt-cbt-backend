package com.infivitt.cbt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Infivitt CBT backend - one deployable built from the domain modules (modular monolith). Every
 * module lives under {@code com.infivitt.cbt}, so component scanning picks them all up from here.
 *
 * <p>All times are stored as UTC instants and exchanged as ISO-8601 with offset, so the JVM zone
 * doesn't affect behaviour; it is still pinned to IST so logs read in school time.
 */
@SpringBootApplication
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
@EnableScheduling
@EnableAsync
public class InfivittCbtApplication {

  static {
    java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Kolkata"));
  }

  public static void main(String[] args) {
    SpringApplication.run(InfivittCbtApplication.class, args);
  }
}
