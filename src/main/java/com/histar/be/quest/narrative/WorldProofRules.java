package com.histar.be.quest.narrative;

import com.histar.be.common.exception.BusinessRuleException;
import java.util.*;

/** Structured predicates for the authored internal slice. Not archaeological proof or a second quest engine. */
public final class WorldProofRules {
 /** G3 Q1 "Dấu cửa giữa rừng": canonical ENTRANCE from structured evidence (LOCK §4). Proximity or scene entry never confirms it. */
 public static final UUID ENTRANCE_QUEST=UUID.fromString("7f4c0000-0000-4000-8000-000000000001");
 public static final UUID AIR_QUEST=UUID.fromString("7f4c0000-0000-4000-8000-000000000002");
 public static final UUID STRUCTURE_QUEST=UUID.fromString("7f4c0000-0000-4000-8000-000000000003");
 public static final UUID KITCHEN_QUEST=UUID.fromString("7f4c0000-0000-4000-8000-000000000004");
 public static final UUID CARE_QUEST=UUID.fromString("7f4c0000-0000-4000-8000-000000000005");
 public static final UUID SYNTHESIS_QUEST=UUID.fromString("7f4c0000-0000-4000-8000-000000000006");
 public static final List<String> QUESTS=List.of("Q1","Q2","Q3","Q4","Q5","Q6");
 private static final Map<String,String> KITCHEN_TARGETS=Map.of("A02_PREPARE","KITCHEN_HEARTH_INSPECTED","A02_SMOKE","KITCHEN_SMOKE_INSPECTED");
 private static final Map<String,String> CARE_TARGETS=Map.of("A14_WATER","WATER_STORAGE_INSPECTED","A14_SHARE","WATER_USES_CONNECTED","A15_CLOTH","MEDICAL_PREPARATION_INSPECTED","A15_CARE","MEDICAL_SUPPORT_CONNECTED");
 public static final List<String> SYNTHESIS_RELATIONS=List.of("ENTRANCE_STRUCTURE_ORGANIZES_SPACE","AIR_SUPPORTS_LIVING_CONDITIONS","KITCHEN_WATER_MEDICAL_SUPPORT_COMMUNITY");
 private static final Map<String,String> AIR_TARGETS=Map.of("AIR_SURFACE_OPENING","AIR_OPENING_INSPECTED","AIR_PASSAGE","AIR_PASSAGE_INSPECTED","AIR_INTERIOR","AIR_INTERIOR_INSPECTED");
 private static final Map<String,String> ENTRANCE_TARGETS=Map.of("Q1_TRAIL","Q1_TRAIL_OBSERVED","Q1_LEAVES","Q1_LEAVES_OBSERVED","Q1_HATCH","Q1_HATCH_OBSERVED");
 private static final Set<String> STRUCT_TARGETS=Set.of("STRUCT_LAYER_1","STRUCT_LAYER_2","STRUCT_LAYER_3","STRUCT_LINK_12","STRUCT_LINK_23");
 public static boolean internalQuest(UUID id){return List.of(ENTRANCE_QUEST,AIR_QUEST,STRUCTURE_QUEST,KITCHEN_QUEST,CARE_QUEST,SYNTHESIS_QUEST).contains(id);}
 /** Quest code used by the structured predicates and the pinned graph resource (/living-world/q1|q2|q3.json). */
 public static String questCode(UUID id){for(var q:QUESTS)if(questId(q).equals(id))return q;throw new BusinessRuleException("INVALID_QUEST");}
 public static UUID questId(String code){return switch(code){case "Q1"->ENTRANCE_QUEST;case "Q2"->AIR_QUEST;case "Q3"->STRUCTURE_QUEST;case "Q4"->KITCHEN_QUEST;case "Q5"->CARE_QUEST;case "Q6"->SYNTHESIS_QUEST;default->throw new BusinessRuleException("INVALID_QUEST");};}
 public static String startNode(UUID id){return "MS_INTERNAL_"+questCode(id);}
 public String confirm(String quest,Set<String> facts,String action,String target,Map<String,Object> payload){
  if("Q1".equals(quest)){
   if("INSPECT_TARGET".equals(action)&&ENTRANCE_TARGETS.containsKey(target))return ENTRANCE_TARGETS.get(target);
   if("CONFIRM_ENTRANCE".equals(action)&&"Q1_HATCH".equals(target)){
    // The hatch must have been observed, plus at least one surrounding clue (trail or replaced leaves).
    require(facts.contains("Q1_HATCH_OBSERVED")&&(facts.contains("Q1_TRAIL_OBSERVED")||facts.contains("Q1_LEAVES_OBSERVED")),"DEPENDENCY_MISSING");
    require("CONCEALED_ENTRANCE".equals(payload.get("relation")),"INVALID_ANSWER");return "ENTRANCE_CONFIRMED";
   }
  }
  if("Q2".equals(quest)){
   if("INSPECT_TARGET".equals(action)&&AIR_TARGETS.containsKey(target))return AIR_TARGETS.get(target);
   if("SELECT_AIR_PATH".equals(action)){
    require(facts.containsAll(AIR_TARGETS.values()),"DEPENDENCY_MISSING");
    require("AIR_PATH_OPENING_PASSAGE_INTERIOR".equals(payload.get("path")),"INVALID_ANSWER");return "AIR_PATH_CORRECT";
   }
   if("CONFIRM_AIR_MEANING".equals(action)){
    require(facts.containsAll(AIR_TARGETS.values())&&facts.contains("AIR_PATH_CORRECT"),"DEPENDENCY_MISSING");
    require("AIR_SUPPORTS_LIVING_CONDITIONS".equals(payload.get("relation")),"INVALID_ANSWER");return "AIR_MEANING_CONFIRMED";
   }
  }
  if("Q3".equals(quest)){
   if("INSPECT_TARGET".equals(action)&&STRUCT_TARGETS.contains(target))return target;
   if("CONFIRM_STRUCTURE_MEANING".equals(action)){
    require(facts.containsAll(STRUCT_TARGETS),"DEPENDENCY_MISSING");
    require("LAYER_SYSTEM_CONNECTED".equals(payload.get("relation")),"INVALID_ANSWER");
    require(List.of(List.of("STRUCT_LAYER_1","STRUCT_LAYER_2"),List.of("STRUCT_LAYER_2","STRUCT_LAYER_3")).equals(payload.get("pairs")),"INVALID_ANSWER");return "STRUCT_MEANING_CONFIRMED";
   }
  }
  if("Q4".equals(quest)){
   if("INSPECT_TARGET".equals(action)&&KITCHEN_TARGETS.containsKey(target))return KITCHEN_TARGETS.get(target);
   if("SELECT_SMOKE_PATH".equals(action)){
    require(facts.containsAll(KITCHEN_TARGETS.values()),"DEPENDENCY_MISSING");
    require("SMOKE_HEARTH_CHANNEL_DIFFUSION".equals(payload.get("path")),"INVALID_ANSWER");return "KITCHEN_SMOKE_PATH_CORRECT";
   }
   if("CONFIRM_KITCHEN_MEANING".equals(action)){
    require(facts.containsAll(KITCHEN_TARGETS.values())&&facts.contains("KITCHEN_SMOKE_PATH_CORRECT"),"DEPENDENCY_MISSING");
    require("KITCHEN_SUPPORTS_COMMUNITY".equals(payload.get("relation")),"INVALID_ANSWER");return "KITCHEN_MEANING_CONFIRMED";
   }
   if("REFLECT_KITCHEN_CARE".equals(action)){
    require(foundations(facts).containsAll(Set.of("MS_FOUNDATION_KITCHEN","MS_FOUNDATION_CARE")),"DEPENDENCY_MISSING");
    return "KITCHEN_CARE_REFLECTED";
   }
  }
  if("Q5".equals(quest)){
   if("INSPECT_TARGET".equals(action)&&CARE_TARGETS.containsKey(target)){
    if("A14_SHARE".equals(target))require(facts.contains("WATER_STORAGE_INSPECTED"),"DEPENDENCY_MISSING");
    if("A15_CARE".equals(target))require(facts.contains("MEDICAL_PREPARATION_INSPECTED"),"DEPENDENCY_MISSING");
    return CARE_TARGETS.get(target);
   }
   if("CONFIRM_CARE_MEANING".equals(action)){
    require(facts.containsAll(CARE_TARGETS.values()),"DEPENDENCY_MISSING");
    require("WATER_AND_MEDICAL_SUPPORT_COMMUNITY".equals(payload.get("relation")),"INVALID_ANSWER");return "CARE_MEANING_CONFIRMED";
   }
  }
  if("Q6".equals(quest)&&"CONFIRM_SYNTHESIS".equals(action)){
   require(foundations(facts).size()==5,"DEPENDENCY_MISSING");
   Object raw=payload.get("relations");require(raw instanceof List<?> r&&r.size()==3&&new HashSet<>(r).equals(new HashSet<>(SYNTHESIS_RELATIONS)),"INVALID_ANSWER");
   return "MS_SYNTHESIS_COMPLETE";
  }
  throw new BusinessRuleException("INVALID_TARGET_OR_ACTION");
 }
 public Set<String> foundations(Set<String> facts){var result=new LinkedHashSet<String>();if(facts.contains("ENTRANCE_CONFIRMED"))result.add("MS_FOUNDATION_ENTRANCE");if(facts.contains("AIR_MEANING_CONFIRMED"))result.add("MS_FOUNDATION_AIR");if(facts.contains("STRUCT_MEANING_CONFIRMED"))result.add("MS_FOUNDATION_STRUCTURE");if(facts.contains("KITCHEN_MEANING_CONFIRMED"))result.add("MS_FOUNDATION_KITCHEN");if(facts.contains("CARE_MEANING_CONFIRMED"))result.add("MS_FOUNDATION_CARE");return result;}
 /** AIR ↔ STRUCTURE callback; ENTRANCE is independent of it (LOCK §3: Q1 never grants AIR or STRUCTURE). */
 public boolean callbackAvailable(Set<String> facts){var f=foundations(facts);return f.contains("MS_FOUNDATION_AIR")&&f.contains("MS_FOUNDATION_STRUCTURE");}
 private static void require(boolean valid,String code){if(!valid)throw new BusinessRuleException(code);}
}
