package com.histar.be.quest.narrative;
import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;
import java.time.Instant;
@Entity @Table(name="world_action_receipts", uniqueConstraints=@UniqueConstraint(columnNames={"user_id","action_id"}))
@Getter @Setter @NoArgsConstructor
public class WorldActionReceipt {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="user_id") private UUID userId;
 @Column(name="action_id") private UUID actionId;
 @Column(name="payload_hash") private String payloadHash;
 @Column(name="result_json", columnDefinition = "text") private String resultJson;
}
