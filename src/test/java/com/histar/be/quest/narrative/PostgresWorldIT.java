package com.histar.be.quest.narrative;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
@ActiveProfiles(value="postgres-it",inheritProfiles=false)
@EnabledIfEnvironmentVariable(named="RUN_POSTGRES_IT",matches="true")
class PostgresWorldIT extends WorldServiceTest {
 @Test @Timeout(60) void simultaneousFirstActionReplaysOneReceipt() throws Exception {
  var request=new WorldActionRequest(UUID.randomUUID(),1,0,"START_EXPERIENCE","",Map.of());
  var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var go=new CountDownLatch(1);
  Callable<Map<String,Object>> action=()->{ready.countDown();if(!go.await(10,TimeUnit.SECONDS))throw new TimeoutException();return world.act(user,request);};
  try{var a=pool.submit(action);var b=pool.submit(action);assertTrue(ready.await(10,TimeUnit.SECONDS));go.countDown();var one=a.get(30,TimeUnit.SECONDS);var two=b.get(30,TimeUnit.SECONDS);
   assertNotEquals(one.get("replayed"),two.get("replayed"));assertEquals(1L,((Number)world.state(user).get("revision")).longValue());
   assertEquals(1,jdbc.queryForObject("select count(*) from world_action_receipts where user_id=?",Integer.class,user));assertEquals(17,profiles.findById(user).orElseThrow().getTotalPoints());
  }finally{pool.shutdownNow();}
 }
 @Test @Timeout(60) void twoDevicesAtSameRevisionAcceptOnlyOneFreshAction() throws Exception {
  var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var go=new CountDownLatch(1);
  Callable<Boolean> action=()->{ready.countDown();if(!go.await(10,TimeUnit.SECONDS))throw new TimeoutException();try{world.act(user,new WorldActionRequest(UUID.randomUUID(),1,0,"START_EXPERIENCE","",Map.of()));return true;}catch(com.histar.be.common.exception.NarrativeConflictException expected){return false;}};
  try{var a=pool.submit(action);var b=pool.submit(action);assertTrue(ready.await(10,TimeUnit.SECONDS));go.countDown();assertNotEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));assertEquals(1L,((Number)world.state(user).get("revision")).longValue());}finally{pool.shutdownNow();}
 }
}
