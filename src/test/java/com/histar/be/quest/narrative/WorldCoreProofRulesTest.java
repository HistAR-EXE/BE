package com.histar.be.quest.narrative;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WorldCoreProofRulesTest {
 final WorldProofRules rules=new WorldProofRules();
 @Test void kitchenNeedsObservationPathAndMeaningNotRoomEntryOrActivity(){
  var f=new LinkedHashSet<String>();
  assertThrows(RuntimeException.class,()->rules.confirm("Q4",f,"ENTER_ZONE","L1-C",Map.of()));
  assertThrows(RuntimeException.class,()->rules.confirm("Q4",f,"CONFIRM_KITCHEN_MEANING","",Map.of("relation","KITCHEN_SUPPORTS_COMMUNITY")));
  for(var t:List.of("A02_PREPARE","A02_SMOKE"))f.add(rules.confirm("Q4",f,"INSPECT_TARGET",t,Map.of()));
  assertFalse(rules.foundations(f).contains("MS_FOUNDATION_KITCHEN"));
  assertThrows(RuntimeException.class,()->rules.confirm("Q4",f,"SELECT_SMOKE_PATH","",Map.of("path","DIRECT_CHIMNEY")));
  f.add(rules.confirm("Q4",f,"SELECT_SMOKE_PATH","",Map.of("path","SMOKE_HEARTH_CHANNEL_DIFFUSION")));
  f.add(rules.confirm("Q4",f,"CONFIRM_KITCHEN_MEANING","",Map.of("relation","KITCHEN_SUPPORTS_COMMUNITY")));
  assertEquals(Set.of("MS_FOUNDATION_KITCHEN"),rules.foundations(f));
 }
 @Test void careRequiresBothIndependentBranchesInEitherOrderAndMeaning(){
  for(var order:List.of(List.of("A14_WATER","A14_SHARE","A15_CLOTH","A15_CARE"),List.of("A15_CLOTH","A15_CARE","A14_WATER","A14_SHARE"))){
   var f=new LinkedHashSet<String>();
   for(int i=0;i<order.size();i++){
    if(i<4)assertThrows(RuntimeException.class,()->rules.confirm("Q5",f,"CONFIRM_CARE_MEANING","",Map.of("relation","WATER_AND_MEDICAL_SUPPORT_COMMUNITY")));
    f.add(rules.confirm("Q5",f,"INSPECT_TARGET",order.get(i),Map.of()));
   }
   assertTrue(rules.foundations(f).isEmpty());
   f.add(rules.confirm("Q5",f,"CONFIRM_CARE_MEANING","",Map.of("relation","WATER_AND_MEDICAL_SUPPORT_COMMUNITY")));
   assertEquals(Set.of("MS_FOUNDATION_CARE"),rules.foundations(f));
  }
 }
 @Test void synthesisRequiresAllFiveFoundationsAndThreeRelations(){
  var full=Set.of("ENTRANCE_CONFIRMED","AIR_MEANING_CONFIRMED","STRUCT_MEANING_CONFIRMED","KITCHEN_MEANING_CONFIRMED","CARE_MEANING_CONFIRMED");
  var relations=List.of("ENTRANCE_STRUCTURE_ORGANIZES_SPACE","AIR_SUPPORTS_LIVING_CONDITIONS","KITCHEN_WATER_MEDICAL_SUPPORT_COMMUNITY");
  for(var missing:full){var partial=new HashSet<>(full);partial.remove(missing);assertThrows(RuntimeException.class,()->rules.confirm("Q6",partial,"CONFIRM_SYNTHESIS","",Map.of("relations",relations)));}
  assertThrows(RuntimeException.class,()->rules.confirm("Q6",full,"CONFIRM_SYNTHESIS","",Map.of("relations",relations.subList(0,2))));
  assertEquals("MS_SYNTHESIS_COMPLETE",rules.confirm("Q6",full,"CONFIRM_SYNTHESIS","",Map.of("relations",relations)));
  var f=new HashSet<>(full);f.add("MS_SYNTHESIS_COMPLETE");assertEquals(5,rules.foundations(f).size());
 }
 @Test void coreQuestIdsStayDistinctAndUnknownIdsNeverBecomeStructure(){
  var ids=new HashSet<UUID>();for(var q:List.of("Q1","Q2","Q3","Q4","Q5","Q6")){var id=WorldProofRules.questId(q);assertTrue(ids.add(id));assertTrue(WorldProofRules.internalQuest(id));assertEquals(q,WorldProofRules.questCode(id));}
  assertThrows(RuntimeException.class,()->WorldProofRules.questCode(UUID.randomUUID()));
 }
}
