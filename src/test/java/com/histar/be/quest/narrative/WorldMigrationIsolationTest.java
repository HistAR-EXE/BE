package com.histar.be.quest.narrative;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/**
 * G3 QA R2 · V111-DEPLOYMENT: the internal Q1 ENTRANCE content must never reach a production Flyway run.
 * V111 lives in src/qa/db/migration (outside src/main/resources, so it is not packaged into the jar) and is applied to the
 * QA database only by the QA verification script, which mounts that folder explicitly. The file is byte-identical to the
 * version already applied on QA, so the Flyway checksum recorded there stays valid.
 */
class WorldMigrationIsolationTest {
 private static final String Q1_ID = "7f4c0000-0000-4000-8000-000000000001";
 /** sha256 of the V111 file as applied to the QA DB on 03/11/2026 (moved, not edited). */
 private static final String V111_SHA256 = "5b239dea840b3f67ce10d51a495772aafd0b9f26ffbc07f301caefa9eecd5cd8";

 @Test void productionMigrationLocationHasNoQaOnlyContent() throws Exception {
  try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
   for (Path f : files.toList()) {
    String name = f.getFileName().toString();
    assertFalse(name.startsWith("V111__"), "version 111 is reserved for the QA-only Q1 content: " + name);
    assertFalse(Files.readString(f).contains(Q1_ID), "QA-only Q1 content found in production migrations: " + name);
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
