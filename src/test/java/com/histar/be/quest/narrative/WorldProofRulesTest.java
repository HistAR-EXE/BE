package com.histar.be.quest.narrative;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WorldProofRulesTest {
 @Test void internalDraftDefinitionsRemainValidExistingNarrativeGraphs() throws Exception {
  for(var q:List.of("q1","q2","q3"))try(var input=getClass().getResourceAsStream("/living-world/"+q+".json")){
   var graph=new com.fasterxml.jackson.databind.ObjectMapper().readValue(input,com.histar.be.quest.narrative.model.NarrativeQuestGraph.class);
   assertEquals(List.of(),new NarrativeQuestGraphValidator().validate(graph));
  }
 }
 @Test void oldViewCannotBecomeFoundationAndStructuredAnswersNeedPrerequisites() {
  var rules=new WorldProofRules();
  assertThrows(RuntimeException.class,()->rules.confirm("Q2",Set.of(),"INSPECT_TARGET","hotspot:vent",Map.of()));
  assertThrows(RuntimeException.class,()->rules.confirm("Q2",Set.of(),"CONFIRM_AIR_MEANING","",Map.of("relation","AIR_SUPPORTS_LIVING_CONDITIONS")));
  var facts=new LinkedHashSet<String>();
  for(var id:List.of("AIR_SURFACE_OPENING","AIR_PASSAGE","AIR_INTERIOR"))facts.add(rules.confirm("Q2",facts,"INSPECT_TARGET",id,Map.of()));
  assertThrows(RuntimeException.class,()->rules.confirm("Q2",facts,"SELECT_AIR_PATH","",Map.of("path","OTHER")));
  facts.add(rules.confirm("Q2",facts,"SELECT_AIR_PATH","",Map.of("path","AIR_PATH_OPENING_PASSAGE_INTERIOR")));
  facts.add(rules.confirm("Q2",facts,"CONFIRM_AIR_MEANING","",Map.of("relation","AIR_SUPPORTS_LIVING_CONDITIONS")));
  assertEquals(Set.of("MS_FOUNDATION_AIR"),rules.foundations(facts));
 }
 @Test void structureMustConnectBothPairsAndAllowsReverseQuestOrder() {
  var rules=new WorldProofRules();var facts=new LinkedHashSet<>(List.of("STRUCT_LAYER_1","STRUCT_LAYER_2","STRUCT_LAYER_3","STRUCT_LINK_12","STRUCT_LINK_23"));
  assertThrows(RuntimeException.class,()->rules.confirm("Q3",facts,"CONFIRM_STRUCTURE_MEANING","",Map.of("relation","LAYER_SYSTEM_CONNECTED","pairs",List.of(List.of("STRUCT_LAYER_1","STRUCT_LAYER_3")))));
  facts.add(rules.confirm("Q3",facts,"CONFIRM_STRUCTURE_MEANING","",Map.of("relation","LAYER_SYSTEM_CONNECTED","pairs",List.of(List.of("STRUCT_LAYER_1","STRUCT_LAYER_2"),List.of("STRUCT_LAYER_2","STRUCT_LAYER_3")))));
  assertEquals(Set.of("MS_FOUNDATION_STRUCTURE"),rules.foundations(facts));
  assertFalse(rules.callbackAvailable(facts));facts.add("AIR_MEANING_CONFIRMED");assertTrue(rules.callbackAvailable(facts));
 }
 @Test void entranceNeedsHatchPlusClueAndNeverGrantsAirOrStructure() {
  var rules=new WorldProofRules();var facts=new LinkedHashSet<String>();
  // proximity / scene entry is not an action: only structured inspections count
  assertThrows(RuntimeException.class,()->rules.confirm("Q1",Set.of(),"ENTER_ZONE","L1-A",Map.of()));
  assertThrows(RuntimeException.class,()->rules.confirm("Q1",Set.of(),"CONFIRM_ENTRANCE","Q1_HATCH",Map.of("relation","CONCEALED_ENTRANCE")));
  facts.add(rules.confirm("Q1",facts,"INSPECT_TARGET","Q1_HATCH",Map.of()));
  assertThrows(RuntimeException.class,()->rules.confirm("Q1",facts,"CONFIRM_ENTRANCE","Q1_HATCH",Map.of("relation","CONCEALED_ENTRANCE")));
  facts.add(rules.confirm("Q1",facts,"INSPECT_TARGET","Q1_LEAVES",Map.of()));
  assertThrows(RuntimeException.class,()->rules.confirm("Q1",facts,"CONFIRM_ENTRANCE","Q1_HATCH",Map.of("relation","OTHER")));
  facts.add(rules.confirm("Q1",facts,"CONFIRM_ENTRANCE","Q1_HATCH",Map.of("relation","CONCEALED_ENTRANCE")));
  assertEquals(Set.of("MS_FOUNDATION_ENTRANCE"),rules.foundations(facts));
  assertFalse(rules.callbackAvailable(facts));
  facts.addAll(List.of("AIR_MEANING_CONFIRMED","STRUCT_MEANING_CONFIRMED"));assertTrue(rules.callbackAvailable(facts));
  assertEquals(WorldProofRules.ENTRANCE_QUEST,WorldProofRules.questId("Q1"));assertEquals("MS_INTERNAL_Q1",WorldProofRules.startNode(WorldProofRules.ENTRANCE_QUEST));
 }
}
