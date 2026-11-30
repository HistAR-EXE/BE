package com.histar.be.quest.narrative;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/**
 * V116 stays QA-only and unchanged; production gets Q1-Q6 only through V118, which must remain inert and idempotent:
 * every insert is ON CONFLICT DO NOTHING, nothing is enabled, released or rewarded, and the pinned graphs equal the
 * runtime definitions the world API verifies against.
 */
class WorldCoreMigrationIsolationTest {
 private static final Path V118 = Path.of("src/main/resources/db/migration/V118__install_living_world_quest_definitions.sql");

 @Test void q4ToQ6ReachProductionOnlyThroughV118() throws Exception {
  assertNull(getClass().getClassLoader().getResource("db/migration/V116__internal_living_world_core_proofs.sql"));
  assertTrue(Files.exists(Path.of("src/qa/db/migration/V116__internal_living_world_core_proofs.sql")));
  try(var files=Files.list(Path.of("src/main/resources/db/migration"))){for(var file:files.toList()){
   if(file.getFileName().equals(V118.getFileName()))continue;
   String text=Files.readString(file);for(int i=4;i<=6;i++)assertFalse(text.contains("7f4c0000-0000-4000-8000-00000000000"+i),file.toString());
  }}
 }

 @Test void v118InstallsAllSixQuestsAsInertIdempotentDrafts() throws Exception {
  List<String> inserts = Files.readAllLines(V118).stream().filter(l -> l.startsWith("INSERT")).toList();
  assertEquals(18, inserts.size(), "quest + investigation + version for Q1-Q6");
  for (String insert : inserts) {
   assertTrue(insert.endsWith(" ON CONFLICT DO NOTHING;"), insert.substring(0, 60));
   assertFalse(insert.matches(".*\"rewardXp\":[1-9].*"), "world graphs must not grant XP");
   assertFalse(insert.contains("'ACTIVE'") || insert.contains("'APPROVED'"), "world content must stay unreleased");
  }
  for (int i = 1; i <= 6; i++) {
   String questId = "7f4c0000-0000-4000-8000-00000000000" + i;
   String questTitle = "'" + questId + "','INTERNAL - Q" + i;
   assertTrue(inserts.stream().anyMatch(l -> l.startsWith("INSERT INTO quests(") && l.contains(questTitle)), "Q" + i);
   assertTrue(inserts.stream().filter(l -> l.startsWith("INSERT INTO narrative_investigations(") && l.contains(questId))
           .allMatch(l -> l.contains(",1,false,'{")), "Q" + i + " pilot must be version 1 and disabled");
  }
 }

 @Test void v118PinnedGraphsMatchTheRuntimeDefinitions() throws Exception {
  var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
  String text = Files.readString(V118);
  for (int i = 1; i <= 6; i++) {
   String versionId = "7f4c0000-0000-4000-8000-00000000020" + i;
   String line = text.lines().filter(l -> l.startsWith("INSERT INTO narrative_investigation_versions(") && l.contains("'" + versionId + "'")).findFirst().orElseThrow();
   int start = line.indexOf(",1,'{") + 4;
   int end = line.indexOf("}','", start) + 1;
   var pinned = mapper.readTree(line.substring(start, end).replace("''", "'"));
   var runtime = mapper.readTree(Files.readString(Path.of("src/main/resources/living-world/q" + i + ".json")));
   assertEquals(runtime, pinned, "Q" + i + " pinned graph must equal living-world/q" + i + ".json");
  }
 }
}
