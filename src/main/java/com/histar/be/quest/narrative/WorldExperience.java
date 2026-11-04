package com.histar.be.quest.narrative;
import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;
import java.time.Instant;
@Entity @Table(name="user_world_experience", uniqueConstraints=@UniqueConstraint(columnNames={"user_id","world_id"}))
@Getter @Setter @NoArgsConstructor
public class WorldExperience {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="user_id") private UUID userId;
 @Column(name="world_id") private String worldId;
 @Column(name="release_version") private int releaseVersion;
 @Column(name="revision") private long revision;
 @Column(name="mode") private String mode;
 @Column(name="checkpoint_json", columnDefinition = "text") private String checkpointJson;
 @Column(name="presented_at") private Instant presentedAt;
 @Column(name="resolved_at") private Instant resolvedAt;
 @Column(name="resolution") private String resolution;
}
