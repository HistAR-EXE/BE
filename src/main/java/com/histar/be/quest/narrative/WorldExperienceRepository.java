package com.histar.be.quest.narrative;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface WorldExperienceRepository extends JpaRepository<WorldExperience,UUID>{ Optional<WorldExperience> findByUserIdAndWorldId(UUID userId,String worldId); }
