package com.histar.be.quest.narrative;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.histar.be.common.exception.*;
import com.histar.be.profile.repository.ProfileRepository;
import java.time.Instant;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Experience state and idempotent delivery only. Evidence remains in the existing narrative progress store. */
@Service @RequiredArgsConstructor
public class WorldService {
 public static final String WORLD="cuchi-mach-song";
 private final ProfileRepository profiles;
 private final WorldExperienceRepository experiences;
 private final WorldActionReceiptRepository receipts;
 private final NarrativeInvestigationService narrative;
 private final ObjectMapper mapper;
 private final WorldProofRules rules=new WorldProofRules();
 @Transactional(readOnly=true) public Map<String,Object> state(UUID user){
  var row=experiences.findByUserIdAndWorldId(user,WORLD).orElse(null);
  return projection(user,row);
 }
 @Transactional public Map<String,Object> act(UUID user,WorldActionRequest request){
  profiles.findByIdForUpdate(user).orElseThrow(()->new ResourceNotFoundException("Profile not found"));
  if(request.releaseVersion()!=1)throw conflict("WORLD_RELEASE_CANNOT_BIND");
  if(request.payload()==null||request.actionId()==null||request.targetId()==null||request.actionType()==null)throw new BusinessRuleException("INVALID_ACTION");
  String hash=hash(request);
  var receipt=receipts.findByUserIdAndActionId(user,request.actionId());
  if(receipt.isPresent()){
   if(!hash.equals(receipt.get().getPayloadHash()))throw conflict("ACTION_ID_CONFLICT");
   var prior=readMap(receipt.get().getResultJson());prior.put("replayed",true);return prior;
  }
  var row=experiences.findByUserIdAndWorldId(user,WORLD).orElse(null);
  if((row==null?0:row.getRevision())!=request.expectedRevision())throw conflict("STATE_REVISION_CONFLICT");
  if(row==null){
   if(!"START_EXPERIENCE".equals(request.actionType()))throw new BusinessRuleException("EXPERIENCE_NOT_STARTED");
   row=new WorldExperience();row.setUserId(user);row.setWorldId(WORLD);row.setReleaseVersion(1);row.setMode("STORY");row.setCheckpointJson("{}");
  }
  if(row.getReleaseVersion()!=request.releaseVersion())throw conflict("WORLD_RELEASE_CANNOT_BIND");
  switch(request.actionType()){
   case "START_EXPERIENCE" -> { }
   case "SELECT_MODE" -> {require(Set.of("FREE","STORY","MEMORY").contains(request.targetId()),"INVALID_MODE");row.setMode(request.targetId());}
   case "SAVE_CHECKPOINT" -> {
    // G3/G5 immersive: 18 checkpoint zones across surface (S0..S5) and underground layers (L1..L3).
    require(Set.of("S0","S1","S2","S3","S4","S5","L1-A","L1-B","L1-C","L1-D","L2-A","L2-B","L2-C","L3-A","L3-B","L3-C","L2-D","L3-D").contains(request.targetId()),"INVALID_TARGET");
    var checkpoint=new LinkedHashMap<String,Object>(readMap(row.getCheckpointJson()));checkpoint.put("zone",request.targetId());
    if(request.payload().containsKey("kitchenEcho")){
     require("L1-C".equals(request.targetId())&&Boolean.TRUE.equals(request.payload().get("kitchenEcho")),"INVALID_ECHO");
     checkpoint.put("kitchenEcho",true);
    }
    if(request.payload().containsKey("epilogue")){
     require("S5".equals(request.targetId())&&"RETURNED".equals(request.payload().get("epilogue")),"INVALID_EPILOGUE");
     require(facts(user).contains("MS_SYNTHESIS_COMPLETE"),"EPILOGUE_LOCKED");
     checkpoint.put("epilogue","RETURNED");
    }
    if(request.payload().containsKey("memorial")){
     require("S5".equals(request.targetId()),"INVALID_TARGET");
     require(request.payload().get("memorial") instanceof Map<?,?>,"INVALID_MEMORIAL");
     var memorial=(Map<?,?>)request.payload().get("memorial");
     String choice=String.valueOf(memorial.get("choice")),phase=String.valueOf(memorial.get("phase"));
     require(Set.of("FLOWERS","FRUIT","INCENSE","QUIET","SKIP").contains(choice),"INVALID_MEMORIAL");
     require(Set.of("SELECTED","OFFERED","REFLECTING","LEFT").contains(phase),"INVALID_MEMORIAL");
     require(!"OFFERED".equals(phase)||Set.of("FLOWERS","FRUIT","INCENSE").contains(choice),"INVALID_MEMORIAL");
     require(!"SKIP".equals(choice)||"LEFT".equals(phase),"INVALID_MEMORIAL");
     checkpoint.put("memorial",MemorialOfferings.checkpoint(checkpoint.get("memorial"),choice,phase,memorial.get("offerings")));
    }
    Object rice=request.payload().get("rice");if(rice instanceof Number n&&n.intValue()>=0&&n.intValue()<=6)checkpoint.put("rice",n.intValue());
    if(Set.of("LEFT","RIGHT").contains(String.valueOf(request.payload().get("last"))))checkpoint.put("last",request.payload().get("last"));
    else if(request.payload().containsKey("last")&&request.payload().get("last")==null)checkpoint.remove("last");
    row.setCheckpointJson(json(checkpoint));
   }
   case "STRUCTURED_INTERACTION" -> {
    String quest=String.valueOf(request.payload().get("quest"));require(WorldProofRules.QUESTS.contains(quest),"INVALID_QUEST");
    narrative.applyWorldInteraction(user,WorldProofRules.questId(quest),1,String.valueOf(request.payload().get("action")),request.targetId(),request.payload());
   }
   case "COMPLETE_ACTIVITY" -> {
    var allowed=Set.of(
     "A02_PREPARE","A02_SMOKE",
     "A03_BATTER","A03_SPREAD",
     "A05_STRIPS","A05_WEAVE",
     "A06_DIG","A06_BASKET",
     "A07_WATCH","A07_CHORUS",
     "A09_LISTEN","A09_FAREWELL",
     "A10_LISTEN","A10_CHANT",
     "A11_BROWSE","A11_CONNECT",
     "A12_SOLE","A12_STRAP",
     "A13_BELONGINGS","A13_REST",
     "A14_WATER","A14_SHARE",
     "A15_CLOTH","A15_CARE",
     "L2B_RECORDS","L2B_LETTER",
     "A23_CAMPAIGN"
    );
    require(allowed.contains(request.targetId()),"INVALID_TARGET");
    var checkpoint=new LinkedHashMap<String,Object>(readMap(row.getCheckpointJson()));
    var done=new LinkedHashSet<String>();Object raw=checkpoint.get("activities");if(raw instanceof Collection<?> c)for(Object item:c)if(item instanceof String s&&allowed.contains(s))done.add(s);
    var prerequisites=Map.ofEntries(
     Map.entry("A02_SMOKE","A02_PREPARE"),
     Map.entry("A03_SPREAD","A03_BATTER"),
     Map.entry("A05_WEAVE","A05_STRIPS"),
     Map.entry("A06_BASKET","A06_DIG"),
     Map.entry("A07_CHORUS","A07_WATCH"),
     Map.entry("A09_FAREWELL","A09_LISTEN"),
     Map.entry("A10_CHANT","A10_LISTEN"),
     Map.entry("A11_CONNECT","A11_BROWSE"),
     Map.entry("A12_STRAP","A12_SOLE"),
     Map.entry("A13_REST","A13_BELONGINGS"),
     Map.entry("A14_SHARE","A14_WATER"),
     Map.entry("A15_CARE","A15_CLOTH"),
     Map.entry("L2B_LETTER","L2B_RECORDS")
    );
    String prerequisite=prerequisites.get(request.targetId());require(prerequisite==null||done.contains(prerequisite),"DEPENDENCY_MISSING");
    done.add(request.targetId());checkpoint.put("activities",done);row.setCheckpointJson(json(checkpoint));
   }
   case "MOMENT_PRESENTED", "MOMENT_RESOLVED" -> {
    require("AIR_STRUCTURE".equals(request.targetId())&&rules.callbackAvailable(facts(user)),"MOMENT_LOCKED");
    if(row.getPresentedAt()==null)row.setPresentedAt(Instant.now());
    if("MOMENT_RESOLVED".equals(request.actionType())){
     String resolution=String.valueOf(request.payload().get("resolution"));require(Set.of("WATCHED","SKIPPED").contains(resolution),"INVALID_RESOLUTION");
     if(row.getResolvedAt()==null){row.setResolvedAt(Instant.now());row.setResolution(resolution);}
    }
   }
   default -> throw new BusinessRuleException("INVALID_ACTION");
  }
  row.setRevision(row.getRevision()+1);experiences.saveAndFlush(row);
  var result=projection(user,row);result.put("actionId",request.actionId().toString());result.put("replayed",false);result.put("rewardDelta",0);
  var stored=new WorldActionReceipt();stored.setUserId(user);stored.setActionId(request.actionId());stored.setPayloadHash(hash);stored.setResultJson(json(result));receipts.saveAndFlush(stored);return result;
 }
 private Set<String> facts(UUID user){var facts=new LinkedHashSet<>(entranceFacts(user));facts.addAll(narrative.worldFacts(user,WorldProofRules.AIR_QUEST,1));facts.addAll(narrative.worldFacts(user,WorldProofRules.STRUCTURE_QUEST,1));for(var q:List.of("Q4","Q5","Q6")){var id=WorldProofRules.questId(q);if(narrative.worldContentInstalled(id))facts.addAll(narrative.worldFacts(user,id,1));}return facts;}
 /** Quests this deployment can actually serve (R2 WORLD-DEFINITION-Q1): Q1 only where its QA-only content is installed. */
 @Transactional(readOnly=true) public List<String> quests(UUID user){var q=new ArrayList<String>();if(narrative.worldContentInstalled(WorldProofRules.ENTRANCE_QUEST)){narrative.worldFacts(user,WorldProofRules.ENTRANCE_QUEST,1);q.add("Q1");}q.add("Q2");q.add("Q3");for(var code:List.of("Q4","Q5","Q6"))if(narrative.worldContentInstalled(WorldProofRules.questId(code))){narrative.worldFacts(user,WorldProofRules.questId(code),1);q.add(code);}return q;}
 /** Q1 content (V111) may not be installed on an older QA DB yet: then there is simply no ENTRANCE evidence. Q2/Q3 stay strict. */
 private Set<String> entranceFacts(UUID user){return narrative.worldContentInstalled(WorldProofRules.ENTRANCE_QUEST)?narrative.worldFacts(user,WorldProofRules.ENTRANCE_QUEST,1):Set.of();}
 private Map<String,Object> projection(UUID user,WorldExperience row){
  var facts=row==null?Set.<String>of():facts(user);var result=new LinkedHashMap<String,Object>();
  result.put("worldId",WORLD);result.put("releaseVersion",row==null?1:row.getReleaseVersion());result.put("revision",row==null?0L:row.getRevision());result.put("mode",row==null?"STORY":row.getMode());
  result.put("facts",facts);result.put("foundations",rules.foundations(facts));result.put("checkpoint",row==null?Map.of():readMap(row.getCheckpointJson()));
  var checkpoint=row==null?Map.<String,Object>of():readMap(row.getCheckpointJson());result.put("activities",checkpoint.getOrDefault("activities",List.of()));
  result.put("activityPersistence",true);
  result.put("memorialPersistence",true);
  result.put("echoPersistence",true);
  result.put("synthesisComplete",facts.contains("MS_SYNTHESIS_COMPLETE"));
  result.put("quests",quests(user));
  result.put("kitchenCareCallback",facts.contains("KITCHEN_CARE_REFLECTED")?"VIEWED":rules.foundations(facts).containsAll(Set.of("MS_FOUNDATION_KITCHEN","MS_FOUNDATION_CARE"))?"AVAILABLE":"LOCKED");
  result.put("moment",!rules.callbackAvailable(facts)?"LOCKED":row!=null&&row.getResolvedAt()!=null?"VIEWED":row!=null&&row.getPresentedAt()!=null?"PRESENTED":"AVAILABLE");
  result.put("callbackAvailable",rules.callbackAvailable(facts));result.put("resolution",row==null||row.getResolution()==null?"":row.getResolution());return result;
 }
 private static void require(boolean valid,String code){if(!valid)throw new BusinessRuleException(code);}
 private static NarrativeConflictException conflict(String code){return new NarrativeConflictException(ErrorCode.CONFLICT,code);}
 private String json(Object value){try{return mapper.writeValueAsString(value);}catch(Exception e){throw new BusinessRuleException("WORLD_STATE_ENCODING_FAILED");}}
 private Map<String,Object> readMap(String value){try{return mapper.readValue(value,new TypeReference<LinkedHashMap<String,Object>>(){});}catch(Exception e){throw new BusinessRuleException("WORLD_STATE_UNREADABLE");}}
 private Object canonical(Object value){if(value instanceof Map<?,?> map){var sorted=new TreeMap<String,Object>();map.forEach((k,v)->sorted.put(String.valueOf(k),canonical(v)));return sorted;}if(value instanceof List<?> list)return list.stream().map(this::canonical).toList();return value;}
 private String hash(WorldActionRequest r){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json(canonical(Map.of("release",r.releaseVersion(),"revision",r.expectedRevision(),"type",r.actionType(),"target",r.targetId(),"payload",r.payload()))).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new BusinessRuleException("INVALID_ACTION_PAYLOAD");}}
}
