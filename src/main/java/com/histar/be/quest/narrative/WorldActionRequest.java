package com.histar.be.quest.narrative;
import jakarta.validation.constraints.*;
import java.util.*;
public record WorldActionRequest(@NotNull UUID actionId, @Min(1) int releaseVersion,
 @Min(0) long expectedRevision, @NotBlank @Size(max=48) String actionType,
 @NotNull @Size(max=96) String targetId, @NotNull Map<String,Object> payload) { }
