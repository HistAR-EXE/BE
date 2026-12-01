package com.histar.be.quest.narrative;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MemorialOfferingsTest {
 @Test void completedGiftsAccumulateAndSurviveSelectingLeavingAndLegacyClients(){
  Object previous=Map.of("choice","FLOWERS","phase","OFFERED");
  var next=MemorialOfferings.checkpoint(previous,"INCENSE","SELECTED",List.of());
  assertEquals(List.of("FLOWERS"),next.get("offerings"));
  next=MemorialOfferings.checkpoint(next,"INCENSE","OFFERED",List.of());
  assertEquals(List.of("FLOWERS","INCENSE"),next.get("offerings"));
  next=MemorialOfferings.checkpoint(next,"SKIP","LEFT",null);
  assertEquals(List.of("FLOWERS","INCENSE"),next.get("offerings"));
 }
 @Test void unknownGiftsCannotBecomeStoredObjects(){
  assertEquals(List.of(),MemorialOfferings.checkpoint(null,"FRUIT","SELECTED",List.of("FAKE")).get("offerings"));
  assertEquals(List.of("FRUIT"),MemorialOfferings.checkpoint(null,"FRUIT","OFFERED",null).get("offerings"));
 }
}
