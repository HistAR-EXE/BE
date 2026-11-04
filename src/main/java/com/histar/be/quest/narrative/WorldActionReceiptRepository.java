package com.histar.be.quest.narrative;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface WorldActionReceiptRepository extends JpaRepository<WorldActionReceipt,UUID>{ Optional<WorldActionReceipt> findByUserIdAndActionId(UUID userId,UUID actionId); }
