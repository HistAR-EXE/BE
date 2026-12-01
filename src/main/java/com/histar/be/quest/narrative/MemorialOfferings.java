package com.histar.be.quest.narrative;

import java.util.*;

/** Presentation-only gifts are cumulative, separate from the currently selected rite. */
final class MemorialOfferings {
 private static final List<String> CHOICES=List.of("FLOWERS","FRUIT","INCENSE");
 private MemorialOfferings() {}
 static Map<String,Object> checkpoint(Object previous,String choice,String phase,Object submitted){
  Set<String> offered=new HashSet<>();
  if(previous instanceof Map<?,?> old){
   if(old.get("offerings") instanceof Collection<?> gifts)gifts.forEach(gift->offered.add(String.valueOf(gift)));
   if(Set.of("OFFERED","REFLECTING").contains(String.valueOf(old.get("phase"))))offered.add(String.valueOf(old.get("choice")));
  }
  if(submitted instanceof Collection<?> gifts)gifts.forEach(gift->offered.add(String.valueOf(gift)));
  if("OFFERED".equals(phase))offered.add(choice);
  return Map.of("choice",choice,"phase",phase,"offerings",CHOICES.stream().filter(offered::contains).toList());
 }
}
