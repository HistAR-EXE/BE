package com.histar.be.quest.narrative;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.histar.be.profile.repository.ProfileRepository;
import com.histar.be.profile.entity.Profile;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test")
class WorldServiceTest {
 @Autowired WorldService world;
 @Autowired ProfileRepository profiles;
 @Autowired ObjectMapper mapper;
 @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
 @Autowired NarrativeInvestigationService legacy;
 UUID user;
 @BeforeEach void setup() throws Exception {
  for(var q:List.of("Q1","Q2","Q3")){
   var quest=WorldProofRules.questId(q);
   var id=UUID.nameUUIDFromBytes(q.getBytes());
   if(jdbc.queryForObject("select count(*) from quests where id=?",Integer.class,quest)==0){
    String graph=new String(getClass().getResourceAsStream("/living-world/"+q.toLowerCase()+".json").readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
    jdbc.update("insert into quests(id,title,points_reward,required_order,track,sort_order,require_onsite_checkin,row_version) values (?, ?,0,0,'ONLINE',999,false,0)",quest,q);
    jdbc.update("insert into narrative_investigations(id,quest_id,version,enabled,graph_json,created_at,updated_at,review_status,approved_locales_json,rollout_state,row_version) values (?,?,1,false,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'DRAFT','[]','NOT_RELEASED',0)",id,quest,graph);
    jdbc.update("insert into narrative_investigation_versions(id,investigation_id,version,graph_json,review_status,approved_locales_json,open_draft,created_at,updated_at,revision) values (?,?,1,?,'DRAFT','[]',false,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)",UUID.randomUUID(),id,graph);
   }
  }
  user=profiles.save(Profile.builder().email(UUID.randomUUID()+"@world.test.invalid").displayName("World test").role("USER").tier("FREE").provider("local").totalPoints(17).level(1).emailVerified(true).createdAt(Instant.now()).build()).getId();
 }
 @Test void startReplayPayloadCollisionAndStaleRevisionDoNotAwardXp(){
  var request=new WorldActionRequest(UUID.randomUUID(),1,0,"START_EXPERIENCE","",Map.of());
  var first=world.act(user,request);assertEquals(1L,((Number)first.get("revision")).longValue());
  assertEquals(true,world.act(user,request).get("replayed"));
  assertThrows(RuntimeException.class,()->world.act(user,new WorldActionRequest(request.actionId(),1,0,"SELECT_MODE","FREE",Map.of())));
  assertThrows(RuntimeException.class,()->world.act(user,new WorldActionRequest(UUID.randomUUID(),1,0,"SELECT_MODE","FREE",Map.of())));
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
 }
 @Test void lockedMomentCannotBeAcknowledgedAndGetDoesNotStartExperience(){
  assertEquals(0L,((Number)world.state(user).get("revision")).longValue());
  assertThrows(RuntimeException.class,()->world.act(user,new WorldActionRequest(UUID.randomUUID(),1,0,"MOMENT_RESOLVED","AIR_STRUCTURE",Map.of("resolution","SKIPPED"))));
  assertEquals(0L,((Number)world.state(user).get("revision")).longValue());
 }
 @Test void structuredJourneyCallbackAndSkippingRemainDurableWithoutXp(){
  send("START_EXPERIENCE","",Map.of());
  // Reverse order: structure first must work without Q1 or AIR.
  for(var t:List.of("STRUCT_LAYER_1","STRUCT_LAYER_2","STRUCT_LAYER_3","STRUCT_LINK_12","STRUCT_LINK_23"))interact("Q3","INSPECT_TARGET",t,Map.of());
  interact("Q3","CONFIRM_STRUCTURE_MEANING","",Map.of("relation","LAYER_SYSTEM_CONNECTED","pairs",List.of(List.of("STRUCT_LAYER_1","STRUCT_LAYER_2"),List.of("STRUCT_LAYER_2","STRUCT_LAYER_3"))));
  assertEquals("LOCKED",world.state(user).get("moment"));
  for(var t:List.of("AIR_SURFACE_OPENING","AIR_PASSAGE","AIR_INTERIOR"))interact("Q2","INSPECT_TARGET",t,Map.of());
  interact("Q2","SELECT_AIR_PATH","",Map.of("path","AIR_PATH_OPENING_PASSAGE_INTERIOR"));
  interact("Q2","CONFIRM_AIR_MEANING","",Map.of("relation","AIR_SUPPORTS_LIVING_CONDITIONS"));
  assertEquals("AVAILABLE",world.state(user).get("moment"));
  send("MOMENT_PRESENTED","AIR_STRUCTURE",Map.of());assertEquals("PRESENTED",world.state(user).get("moment"));
  send("MOMENT_RESOLVED","AIR_STRUCTURE",Map.of("resolution","SKIPPED"));
  send("MOMENT_PRESENTED","AIR_STRUCTURE",Map.of());assertEquals("VIEWED",world.state(user).get("moment"));
  assertEquals(true,world.state(user).get("callbackAvailable"));assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
  assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
 }
 @Test void legacyRoutesCannotForgeProtectedEvidenceOrOutcome(){
  for(var type:NarrativeActionType.values())assertThrows(RuntimeException.class,()->legacy.act(user,WorldProofRules.AIR_QUEST,new NarrativeActionRequest(type,"AIR_MEANING_CONFIRMED","AIR_PATH_CORRECT",1)));
  assertThrows(RuntimeException.class,()->legacy.recordChatInteraction(user,WorldProofRules.AIR_QUEST,"AIR_MEANING_CONFIRMED",1));
  assertThrows(RuntimeException.class,()->legacy.forQuest(WorldProofRules.AIR_QUEST));
  assertEquals(0L,((Number)world.state(user).get("revision")).longValue());
 }
 @Test void failedActionRollsBackReceiptAndRevision(){
  send("START_EXPERIENCE","",Map.of());long revision=((Number)world.state(user).get("revision")).longValue();
  assertThrows(RuntimeException.class,()->interact("Q2","INSPECT_TARGET","hotspot:vent",Map.of()));
  assertEquals(revision,((Number)world.state(user).get("revision")).longValue());assertEquals(List.of(),new ArrayList<>((Collection<?>)world.state(user).get("facts")));
 }
 @Test void entranceCheckpointDoesNotGrantQ1FoundationOrRewards(){
  send("START_EXPERIENCE","",Map.of());
  send("SAVE_CHECKPOINT","L1-A",Map.of("rice",0));
  assertEquals("L1-A",((Map<?,?>)world.state(user).get("checkpoint")).get("zone"));
  assertTrue(((Collection<?>)world.state(user).get("facts")).isEmpty());
  assertTrue(((Collection<?>)world.state(user).get("foundations")).isEmpty());
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
 }
 @Test void definitionListsQ1OnlyWhereItsContentIsInstalled(){
  assertEquals(List.of("Q1","Q2","Q3"),world.quests(user));
 }
 @Test void missingEntranceContentDoesNotPoisonDefinitionStartOrOtherQuests(){
  // Remove only the test fixture binding. Restore it even if the old rollback-only bug fails the test.
  UUID quest=WorldProofRules.ENTRANCE_QUEST;
  UUID placeholder=UUID.randomUUID();
  jdbc.update("insert into quests(id,title,points_reward,required_order,track,sort_order,require_onsite_checkin,row_version) values (?, 'Temporary missing-content test binding',0,0,'ONLINE',999,false,0)",placeholder);
  jdbc.update("update narrative_investigations set quest_id=? where quest_id=?",placeholder,quest);
  try {
   assertEquals(List.of("Q2","Q3"),world.quests(user));
   var started=send("START_EXPERIENCE","",Map.of());
   assertEquals(1L,((Number)started.get("revision")).longValue());
   assertTrue(((Collection<?>)started.get("foundations")).isEmpty());
   for(var target:List.of("AIR_SURFACE_OPENING","AIR_PASSAGE","AIR_INTERIOR"))interact("Q2","INSPECT_TARGET",target,Map.of());
   interact("Q2","SELECT_AIR_PATH","",Map.of("path","AIR_PATH_OPENING_PASSAGE_INTERIOR"));
   interact("Q2","CONFIRM_AIR_MEANING","",Map.of("relation","AIR_SUPPORTS_LIVING_CONDITIONS"));
   for(var target:List.of("STRUCT_LAYER_1","STRUCT_LAYER_2","STRUCT_LAYER_3","STRUCT_LINK_12","STRUCT_LINK_23"))interact("Q3","INSPECT_TARGET",target,Map.of());
   interact("Q3","CONFIRM_STRUCTURE_MEANING","",Map.of("relation","LAYER_SYSTEM_CONNECTED","pairs",List.of(List.of("STRUCT_LAYER_1","STRUCT_LAYER_2"),List.of("STRUCT_LAYER_2","STRUCT_LAYER_3"))));
   assertEquals(Set.of("MS_FOUNDATION_AIR","MS_FOUNDATION_STRUCTURE"),new HashSet<>((Collection<?>)world.state(user).get("foundations")));
   assertEquals("AVAILABLE",world.state(user).get("moment"));
   assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
   assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
  } finally {
   jdbc.update("update narrative_investigations set quest_id=? where quest_id=?",quest,placeholder);
   jdbc.update("delete from quests where id=?",placeholder);
  }
 }
 @Test void entranceIsCanonicalOnlyFromStructuredEvidenceAndReplaysOnce(){
  send("START_EXPERIENCE","",Map.of());
  send("SAVE_CHECKPOINT","L1-A",Map.of());
  assertFalse(((Collection<?>)world.state(user).get("foundations")).contains("MS_FOUNDATION_ENTRANCE"));
  assertThrows(RuntimeException.class,()->interact("Q1","CONFIRM_ENTRANCE","Q1_HATCH",Map.of("relation","CONCEALED_ENTRANCE")));
  interact("Q1","INSPECT_TARGET","Q1_TRAIL",Map.of());interact("Q1","INSPECT_TARGET","Q1_HATCH",Map.of());
  // offline-queued confirmation delivered twice (reconnect): same actionId replays, no second fact or reward
  var payload=new LinkedHashMap<String,Object>(Map.of("quest","Q1","action","CONFIRM_ENTRANCE","relation","CONCEALED_ENTRANCE"));
  var request=new WorldActionRequest(UUID.randomUUID(),1,((Number)world.state(user).get("revision")).longValue(),"STRUCTURED_INTERACTION","Q1_HATCH",payload);
  assertEquals(false,world.act(user,request).get("replayed"));assertEquals(true,world.act(user,request).get("replayed"));
  var state=world.state(user);
  assertTrue(((Collection<?>)state.get("facts")).contains("ENTRANCE_CONFIRMED"));
  assertEquals(List.of("MS_FOUNDATION_ENTRANCE"),new ArrayList<>((Collection<?>)state.get("foundations")));
  assertEquals("LOCKED",state.get("moment"));assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
  assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
 }
 @Test void representativeRoomCheckpointsNeverGrantFactsFoundationsOrRewards(){
  send("START_EXPERIENCE","",Map.of());
  for(var zone:List.of("L1-C","L2-C","L3-B","L3-C")){
   send("SAVE_CHECKPOINT",zone,Map.of("rice",0));
   var state=world.state(user);
   assertTrue(((Map<?,?>)state.get("checkpoint")).get("zone").equals(zone));
   assertTrue(((Collection<?>)state.get("facts")).isEmpty());
   assertTrue(((Collection<?>)state.get("foundations")).isEmpty());
  }
  assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
  assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));
 }
 private Map<String,Object> send(String type,String target,Map<String,Object> payload){return world.act(user,new WorldActionRequest(UUID.randomUUID(),1,((Number)world.state(user).get("revision")).longValue(),type,target,payload));}
 private void interact(String quest,String action,String target,Map<String,Object> values){var payload=new LinkedHashMap<String,Object>(values);payload.put("quest",quest);payload.put("action",action);send("STRUCTURED_INTERACTION",target,payload);}
}
