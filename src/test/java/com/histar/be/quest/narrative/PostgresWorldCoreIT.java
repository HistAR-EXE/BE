package com.histar.be.quest.narrative;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles(value="postgres-it",inheritProfiles=false)
@EnabledIfEnvironmentVariable(named="RUN_POSTGRES_IT",matches="true")
class PostgresWorldCoreIT extends WorldCoreServiceTest {
 @Test @Timeout(60) void concurrentRoomCompletionReplaysOneReceiptWithoutRewards() throws Exception {
  var request=new WorldActionRequest(UUID.randomUUID(),1,revision(),"COMPLETE_ACTIVITY","A02_PREPARE",Map.of());
  var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var go=new CountDownLatch(1);
  Callable<Map<String,Object>> action=()->{ready.countDown();if(!go.await(10,TimeUnit.SECONDS))throw new TimeoutException();return world.act(user,request);};
  try{var a=pool.submit(action);var b=pool.submit(action);assertTrue(ready.await(10,TimeUnit.SECONDS));go.countDown();var one=a.get(30,TimeUnit.SECONDS);var two=b.get(30,TimeUnit.SECONDS);assertNotEquals(one.get("replayed"),two.get("replayed"));assertEquals(List.of("A02_PREPARE"),new ArrayList<>((Collection<?>)world.state(user).get("activities")));assertEquals(0,jdbc.queryForObject("select count(*) from quest_reward_ledger where user_id=?",Integer.class,user));}finally{pool.shutdownNow();}
 }
}
