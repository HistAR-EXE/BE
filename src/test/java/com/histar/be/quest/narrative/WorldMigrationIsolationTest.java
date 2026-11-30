package com.histar.be.quest.narrative;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/**
 * G3 QA R2 · V111-DEPLOYMENT: V111 itself stays in src/qa/db/migration (not packaged into the jar) and byte-identical to
 * the version applied on QA, so the Flyway checksum recorded there stays valid. Production receives the Q1 definition only
 * through V118, which installs all six internal quest definitions idempotently as inert DRAFT content.
 */
class WorldMigrationIsolationTest {
 private static final String Q1_ID = "7f4c0000-0000-4000-8000-000000000001";
 private static final String V118 = "V118__install_living_world_quest_definitions.sql";
 /** sha256 of the V111 file as applied to the QA DB on 03/11/2026 (moved, not edited). */
 private static final String V111_SHA256 = "5b239dea840b3f67ce10d51a495772aafd0b9f26ffbc07f301caefa9eecd5cd8";

 @Test void productionMigrationsCarryQ1OnlyThroughTheIdempotentV118() throws Exception {
  try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
   for (Path f : files.toList()) {
    String name = f.getFileName().toString();
    assertFalse(name.startsWith("V111__"), "version 111 is reserved for the QA-only Q1 content: " + name);
    if (!name.equals(V118)) assertFalse(Files.readString(f).contains(Q1_ID), "Q1 content outside V118: " + name);
   }
  }
  assertNull(getClass().getClassLoader().getResource("db/migration/V111__internal_living_world_q1_entrance.sql"), "V111 must not be on the runtime classpath");
 }

 @Test void productionProfilesOnlyScanTheMainMigrationLocation() throws Exception {
  for (String yml : new String[]{"src/main/resources/application.yml", "src/main/resources/application-prod.yml", "src/main/resources/application-vps.yml"}) {
   Path p = Path.of(yml);
   if (!Files.exists(p)) continue;
   String text = Files.readString(p);
   assertFalse(text.contains("qa/db") || text.contains("db/qa"), yml + " must not include the QA migration folder");
  }
 }

 @Test void qaMigrationIsByteIdenticalToTheVersionAppliedOnQa() throws Exception {
  byte[] bytes = Files.readAllBytes(Path.of("src/qa/db/migration/V111__internal_living_world_q1_entrance.sql"));
  assertEquals(V111_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
 }
}
