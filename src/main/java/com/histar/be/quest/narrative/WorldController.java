package com.histar.be.quest.narrative;
import com.histar.be.common.response.ApiResponse;
import com.histar.be.common.security.CurrentUserAccessor;
import com.histar.be.common.exception.AuthException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequiredArgsConstructor
@ConditionalOnProperty(name="timelens.living-world.internal-enabled",havingValue="true")
@RequestMapping("/api/v2/worlds/cuchi-mach-song")
public class WorldController {
 private final WorldService service;private final CurrentUserAccessor users;
 private UUID user(){return users.getUserId().orElseThrow(()->new AuthException("Unauthorized"));}
 @GetMapping public ApiResponse<Map<String,Object>> definition(){UUID u=user();return ApiResponse.ok(Map.of("worldId",WorldService.WORLD,"releaseVersion",1,"internalOnly",true,"truthClass","RECONSTRUCTED","quests",service.quests(u),"activity","A04"));}
 @GetMapping("/state") public ApiResponse<Map<String,Object>> state(){return ApiResponse.ok(service.state(user()));}
 @PostMapping("/actions") public ApiResponse<Map<String,Object>> action(@RequestBody @Valid WorldActionRequest request){return ApiResponse.ok(service.act(user(),request));}
}
