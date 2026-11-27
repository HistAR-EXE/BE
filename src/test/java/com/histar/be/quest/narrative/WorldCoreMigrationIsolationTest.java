package com.histar.be.quest.narrative;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class WorldCoreMigrationIsolationTest {
 @Test void q4ToQ6StayQaOnlyAndPinnedGraphsCarryNoRewards() throws Exception {
  assertNull(getClass().getClassLoader().getResource("db/migration/V112__internal_living_world_core_proofs.sql"));
  assertTrue(Files.exists(Path.of("src/qa/db/migration/V112__internal_living_world_core_proofs.sql")));
  try(var files=Files.list(Path.of("src/main/resources/db/migration"))){for(var file:files.toList()){
   String text=Files.readString(file);for(int i=4;i<=6;i++)assertFalse(text.contains("7f4c0000-0000-4000-8000-00000000000"+i),file.toString());
  }}
 }
}
