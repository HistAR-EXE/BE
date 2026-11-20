package com.histar.be.quest.narrative;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import com.histar.be.profile.repository.ProfileRepository;
import com.histar.be.profile.entity.Profile;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="spring.datasource.name=world-core-contract") @ActiveProfiles("test")
class WorldCoreServiceTest {
 @Autowired WorldService world;
 @Autowired ProfileRepository profiles;
 @Autowired JdbcTemplate jdbc;
 @Autowired NarrativeInvestigationService legacy;
 UUID user;
 @BeforeEach void setup() throws Exception {
  for(var q:List.of("Q1","Q2","Q3","Q4","Q5","Q6")){
   UUID quest=WorldProofRules.questId(q),id=UUID.nameUUIDFromBytes(q.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   if(jdbc.queryForObject("select count(*) from quests where id=?",Integer.class,quest)>0)continue;
   String graph=new String(Objects.requireNonNull(getClass().getResourceAsStream("/living-world/"+q.toLowerCase()+".json")).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
   jdbc.update("insert into quests(id,title,points_reward,required_order,track,sort_order,require_onsite_checkin,row_version) values (?,?,0,0,'ONLINE',999,false,0)",quest,q);
   jdbc.update("insert into narrative_investigations(id,quest_id,version,enabled,graph_json,created_at,updated_at,review_status,approved_locales_json,rollout_state,row_version) values (?,?,1,false,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'DRAFT','[]','NOT_RELEASED',0)",id,quest,graph);
   jdbc.update("insert into narrative_investigation_versions(id,investigation_id,version,graph_json,review_status,approved_locales_json,open_draft,created_at,updated_at,revision) values (?,?,1,?,'DRAFT','[]',false,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)",UUID.randomUUID(),id,graph);
  }
  user=profiles.save(Profile.builder().email(UUID.randomUUID()+"@core.test.invalid").displayName("Core QA").role("USER").tier("FREE").provider("local").totalPoints(17).level(1).emailVerified(true).createdAt(Instant.now()).build()).getId();
  send("START_EXPERIENCE","",Map.of());
 }
 @Test void interpretiveRoomsCheckpointWithoutChangingEvidenceOrPoints(){
  for(var zone:List.of("L2-D","L3-D","S5")){
   send("SAVE_CHECKPOINT",zone,Map.of());
   assertEquals(zone,((Map<?,?>)world.state(user).get("checkpoint")).get("zone"));
   assertTrue(((Collection<?>)world.state(user).get("facts")).isEmpty());
  }
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
 }
 @Test void sixGraphsAreValidAndInstalledCoreIsDiscoverable() throws Exception {
  assertEquals(List.of("Q1","Q2","Q3","Q4","Q5","Q6"),world.quests(user));
  assertEquals(world.quests(user),world.state(user).get("quests"));
  assertEquals(true,world.state(user).get("activityPersistence"));
  for(var q:world.quests(user))try(var input=getClass().getResourceAsStream("/living-world/"+q.toLowerCase()+".json")){
   var graph=new com.fasterxml.jackson.databind.ObjectMapper().readValue(input,com.histar.be.quest.narrative.model.NarrativeQuestGraph.class);
   assertTrue(new NarrativeQuestGraphValidator().validate(graph).isEmpty());
  }
 }
 @Test void activityIsDurableReplaySafeAndCannotBecomeCanonicalEvidence(){
  var req=new WorldActionRequest(UUID.randomUUID(),1,revision(),"COMPLETE_ACTIVITY","A02_PREPARE",Map.of());
  var first=world.act(user,req);assertEquals(true,world.act(user,req).get("replayed"));
  assertEquals(List.of("A02_PREPARE"),new ArrayList<>((Collection<?>)first.get("activities")));
  send("SAVE_CHECKPOINT","L2-C",Map.of());assertEquals(first.get("activities"),world.state(user).get("activities"));
  assertTrue(((Collection<?>)world.state(user).get("facts")).isEmpty());
  assertThrows(RuntimeException.class,()->send("COMPLETE_ACTIVITY","A15_CARE",Map.of()));
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
 }
 @Test void legacyDiscoveryRoutesCannotForgeNewCoreProofs(){
  for(var q:List.of("Q4","Q5","Q6")){
   var id=WorldProofRules.questId(q);
   assertThrows(RuntimeException.class,()->legacy.forQuest(id));
   assertThrows(RuntimeException.class,()->legacy.recordChatInteraction(user,id,"MS_SYNTHESIS_COMPLETE",1));
   for(var type:NarrativeActionType.values())assertThrows(RuntimeException.class,()->legacy.act(user,id,new NarrativeActionRequest(type,"MS_SYNTHESIS_COMPLETE",null,1)));
  }
  assertTrue(((Collection<?>)world.state(user).get("facts")).isEmpty());
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
 }
 @Test void replayCheckpointClearsLastStrokeButKeepsRoomActivities(){
  send("COMPLETE_ACTIVITY","A02_PREPARE",Map.of());send("SAVE_CHECKPOINT","S2",Map.of("rice",1,"last","LEFT"));
  var reset=new LinkedHashMap<String,Object>();reset.put("rice",0);reset.put("last",null);send("SAVE_CHECKPOINT","S2",reset);
  var cp=(Map<?,?>)world.state(user).get("checkpoint");assertEquals(0,((Number)cp.get("rice")).intValue());assertFalse(cp.containsKey("last"));assertEquals(List.of("A02_PREPARE"),new ArrayList<>((Collection<?>)world.state(user).get("activities")));
 }
 @Test void synthesisUsesTrustedCrossQuestEvidenceNotPayloadAndCallbacksNeedBothFoundations(){
  assertThrows(RuntimeException.class,()->interact("Q6","CONFIRM_SYNTHESIS","",Map.of("facts",List.of("ENTRANCE_CONFIRMED","AIR_MEANING_CONFIRMED","STRUCT_MEANING_CONFIRMED","KITCHEN_MEANING_CONFIRMED","CARE_MEANING_CONFIRMED"),"relations",WorldProofRules.SYNTHESIS_RELATIONS)));
  // CARE first, without KITCHEN: branches are independent.
  for(var t:List.of("A15_CLOTH","A15_CARE","A14_WATER","A14_SHARE"))interact("Q5","INSPECT_TARGET",t,Map.of());
  interact("Q5","CONFIRM_CARE_MEANING","",Map.of("relation","WATER_AND_MEDICAL_SUPPORT_COMMUNITY"));
  assertEquals("LOCKED",world.state(user).get("kitchenCareCallback"));
  for(var t:List.of("A02_PREPARE","A02_SMOKE"))interact("Q4","INSPECT_TARGET",t,Map.of());
  interact("Q4","SELECT_SMOKE_PATH","",Map.of("path","SMOKE_HEARTH_CHANNEL_DIFFUSION"));
  interact("Q4","CONFIRM_KITCHEN_MEANING","",Map.of("relation","KITCHEN_SUPPORTS_COMMUNITY"));
  assertEquals("AVAILABLE",world.state(user).get("kitchenCareCallback"));
  interact("Q4","REFLECT_KITCHEN_CARE","",Map.of());assertEquals("VIEWED",world.state(user).get("kitchenCareCallback"));
  for(var t:List.of("STRUCT_LAYER_1","STRUCT_LAYER_2","STRUCT_LAYER_3","STRUCT_LINK_12","STRUCT_LINK_23"))interact("Q3","INSPECT_TARGET",t,Map.of());
  interact("Q3","CONFIRM_STRUCTURE_MEANING","",Map.of("relation","LAYER_SYSTEM_CONNECTED","pairs",List.of(List.of("STRUCT_LAYER_1","STRUCT_LAYER_2"),List.of("STRUCT_LAYER_2","STRUCT_LAYER_3"))));
  for(var t:List.of("AIR_SURFACE_OPENING","AIR_PASSAGE","AIR_INTERIOR"))interact("Q2","INSPECT_TARGET",t,Map.of());
  interact("Q2","SELECT_AIR_PATH","",Map.of("path","AIR_PATH_OPENING_PASSAGE_INTERIOR"));interact("Q2","CONFIRM_AIR_MEANING","",Map.of("relation","AIR_SUPPORTS_LIVING_CONDITIONS"));
  assertThrows(RuntimeException.class,()->interact("Q6","CONFIRM_SYNTHESIS","",Map.of("relations",WorldProofRules.SYNTHESIS_RELATIONS)));
  for(var t:List.of("Q1_HATCH","Q1_TRAIL"))interact("Q1","INSPECT_TARGET",t,Map.of());interact("Q1","CONFIRM_ENTRANCE","Q1_HATCH",Map.of("relation","CONCEALED_ENTRANCE"));
  var payload=Map.<String,Object>of("quest","Q6","action","CONFIRM_SYNTHESIS","relations",WorldProofRules.SYNTHESIS_RELATIONS);
  var req=new WorldActionRequest(UUID.randomUUID(),1,revision(),"STRUCTURED_INTERACTION","",payload);
  assertEquals(false,world.act(user,req).get("replayed"));assertEquals(true,world.act(user,req).get("replayed"));
  assertEquals(true,world.state(user).get("synthesisComplete"));assertEquals(5,((Collection<?>)world.state(user).get("foundations")).size());
  var epilogue=new WorldActionRequest(UUID.randomUUID(),1,revision(),"SAVE_CHECKPOINT","S5",Map.of("epilogue","RETURNED"));
  assertEquals(false,world.act(user,epilogue).get("replayed"));
  assertEquals(true,world.act(user,epilogue).get("replayed"));
  send("SAVE_CHECKPOINT","S0",Map.of()); // Returning again or skipping presentation preserves the confirmed ending.
  assertEquals("RETURNED",((Map<?,?>)world.state(user).get("checkpoint")).get("epilogue"));
  assertEquals(5,((Collection<?>)world.state(user).get("foundations")).size());
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
  var other=UUID.randomUUID();assertTrue(((Collection<?>)world.state(other).get("facts")).isEmpty());
 }
 @Test void memorialRemainsOptionalReplaySafeAndSeparateFromEpilogue(){
  assertThrows(RuntimeException.class,()->send("SAVE_CHECKPOINT","S5",Map.of("epilogue","RETURNED")));
  assertThrows(RuntimeException.class,()->send("SAVE_CHECKPOINT","S5",Map.of("memorial",Map.of("choice","SKIP","phase","OFFERED"))));
  var request=new WorldActionRequest(UUID.randomUUID(),1,revision(),"SAVE_CHECKPOINT","S5",Map.of("memorial",Map.of("choice","FLOWERS","phase","OFFERED")));
  assertEquals(false,world.act(user,request).get("replayed"));
  assertEquals(true,world.act(user,request).get("replayed"));
  send("SAVE_CHECKPOINT","S0",Map.of());
  var checkpoint=(Map<?,?>)world.state(user).get("checkpoint");
  assertEquals(Map.of("choice","FLOWERS","phase","OFFERED"),checkpoint.get("memorial"));
  assertFalse(checkpoint.containsKey("epilogue"));
  assertTrue(((Collection<?>)world.state(user).get("facts")).isEmpty());
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
  assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
 }
 @Test void kitchenEchoIsPresentationOnlyAndSurvivesReplayAndLeaving(){
  assertThrows(RuntimeException.class,()->send("SAVE_CHECKPOINT","S5",Map.of("kitchenEcho",true)));
  assertThrows(RuntimeException.class,()->send("SAVE_CHECKPOINT","L1-C",Map.of("kitchenEcho","true")));
  var request=new WorldActionRequest(UUID.randomUUID(),1,revision(),"SAVE_CHECKPOINT","L1-C",Map.of("kitchenEcho",true));
  assertEquals(false,world.act(user,request).get("replayed"));
  assertEquals(true,world.act(user,request).get("replayed"));
  send("SAVE_CHECKPOINT","S0",Map.of());
  assertEquals(true,((Map<?,?>)world.state(user).get("checkpoint")).get("kitchenEcho"));
  assertTrue(((Collection<?>)world.state(user).get("facts")).isEmpty());
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
  assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
 }
 long revision(){return ((Number)world.state(user).get("revision")).longValue();}
 Map<String,Object> send(String type,String target,Map<String,Object> p){return world.act(user,new WorldActionRequest(UUID.randomUUID(),1,revision(),type,target,p));}
 void interact(String quest,String action,String target,Map<String,Object> values){var p=new LinkedHashMap<String,Object>(values);p.put("quest",quest);p.put("action",action);send("STRUCTURED_INTERACTION",target,p);}
}
