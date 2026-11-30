package com.histar.be.feedback;

import com.histar.be.billing.service.BillingService;
import com.histar.be.common.exception.AuthException;
import com.histar.be.common.exception.BusinessRuleException;
import com.histar.be.common.exception.ResourceNotFoundException;
import com.histar.be.common.response.ApiResponse;
import com.histar.be.common.security.CurrentUserAccessor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FeedbackController {
    private static final ZoneId REPORT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> TOPICS = Set.of(
            "explore", "tour", "history", "ai", "ar", "quests", "performance",
            "navigation", "content", "technical", "registration", "payment", "pricing", "access", "other");
    private static final Set<UUID> DEMO_USERS = Set.of(
            UUID.fromString("5ba45043-aade-49ee-8183-090000000001"),
            UUID.fromString("5ba45043-aade-49ee-8183-090000000002"));
    private static final String MATCHING = """
            FROM experience_feedback
            WHERE (:tier = '' OR tier = :tier)
              AND (:rating = 0 OR rating = :rating)
              AND (:status = '' OR (:status = 'published' AND published)
                   OR (:status = 'pending' AND public_consent AND NOT published)
                   OR (:status = 'private' AND NOT public_consent))
              AND (:topic = '' OR (',' || topics || ',') LIKE ('%,' || :topic || ',%'))
              AND created_at >= :start AND created_at < :end
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentUserAccessor currentUser;
    private final BillingService billing;

    @org.springframework.beans.factory.annotation.Value("${histar.feedback.include-demo:false}")
    private boolean includeDemo;

    public record Submission(@NotNull UUID submissionId, @Min(1) @Max(5) int rating,
                             @NotNull @Size(max = 5) Set<@NotNull String> topics,
                             @NotNull @Size(max = 300) String comment, boolean publicConsent, boolean showName, boolean showAvatar, boolean invited, @Size(max = 5) List<@NotNull @Size(max = 180000) String> photos) {}

    public record Entry(UUID userId, UUID submissionId, String tier, int rating, List<String> topics,
                        String comment, boolean publicConsent, boolean published, OffsetDateTime createdAt, String source, String authorName, String avatarUrl, List<String> photos) {}

    public record AdminPage(List<Entry> items, long total) {}

    public record PublishedReview(String tier, int rating, String comment, String authorName, String avatarUrl, List<String> photos,
                                  List<String> topics) {}

    public record Moderation(boolean published) {}

    @PostMapping("/me/feedback/invitation")
    public ApiResponse<Boolean> claimInvitation(@RequestParam("tier") String expectedTier) {
        var user = currentUser.getUserId().orElseThrow(() -> new AuthException("Unauthorized"));
        var tier = billing.getStatus(user).tier();
        if (!expectedTier.equals(String.valueOf(tier))) return ApiResponse.ok(false);
        int inserted = jdbc.update("""
                INSERT INTO feedback_invitations (user_id, tier)
                SELECT :user, :tier WHERE NOT EXISTS
                  (SELECT 1 FROM experience_feedback WHERE user_id=:user AND tier=:tier)
                ON CONFLICT DO NOTHING
                """, new MapSqlParameterSource("user", user).addValue("tier", tier));
        return ApiResponse.ok(inserted == 1);
    }

    @PostMapping("/me/feedback")
    public ApiResponse<Void> submit(@RequestBody @Valid Submission request) {
        var user = currentUser.getUserId()
                .orElseThrow(() -> new AuthException("Unauthorized"));
        validateSubmission(request);
        jdbc.update("""
                INSERT INTO experience_feedback (user_id, submission_id, tier, rating, topics, comment, public_consent, source, public_author_name, public_avatar, photos)
                VALUES (:user, :id, :tier, :rating, :topics, :comment, :consent, :source, :author, :avatar, :photos)
                ON CONFLICT DO NOTHING
                """, new MapSqlParameterSource("user", user).addValue("id", request.submissionId())
                .addValue("tier", billing.getStatus(user).tier())
                .addValue("rating", request.rating()).addValue("topics", String.join(",", request.topics()))
                .addValue("comment", request.comment().strip()).addValue("consent", request.publicConsent()).addValue("author", publicAuthor(user, request))
                .addValue("avatar", request.publicConsent() && request.showName() && request.showAvatar() ?
                        jdbc.queryForObject("SELECT avatar_url FROM profiles WHERE id=:user", new MapSqlParameterSource("user", user), String.class) : null)
                .addValue("photos", request.photos() == null ? "" : String.join("\n", request.photos())).addValue("source", request.invited() ? "WEB_INVITED" : DEMO_USERS.contains(user) ? "LOCAL_DEMO" : "WEB"));
        return ApiResponse.ok(null);
    }

    private String publicAuthor(UUID user, Submission request) {
        if (!request.publicConsent() || !request.showName()) return null;
        return jdbc.queryForObject("SELECT NULLIF(TRIM(display_name), '') FROM profiles WHERE id=:user",
                new MapSqlParameterSource("user", user), String.class);
    }

    private static List<String> photoList(String photos) {
        return photos.isEmpty() ? List.of() : List.of(photos.split("\n"));
    }

    /** Only known topic codes leave the API, so the public card can map each one to a label. */
    static List<String> topicList(String topics) {
        if (topics == null || topics.isBlank()) return List.of();
        return java.util.Arrays.stream(topics.split(",")).map(String::trim).filter(TOPICS::contains).distinct().toList();
    }

    private static void validatePhoto(String photo) {
        final String prefix = "data:image/jpeg;base64,";
        if (!photo.startsWith(prefix)) throw new BusinessRuleException("Invalid feedback photo");
        try {
            byte[] bytes = java.util.Base64.getDecoder().decode(photo.substring(prefix.length()));
            try (var input = javax.imageio.ImageIO.createImageInputStream(new java.io.ByteArrayInputStream(bytes))) {
                var readers = javax.imageio.ImageIO.getImageReaders(input);
                if (!readers.hasNext()) throw new IllegalArgumentException();
                var reader = readers.next();
                try {
                    reader.setInput(input);
                    if (!reader.getFormatName().equalsIgnoreCase("JPEG") || reader.getWidth(0) > 1024 || reader.getHeight(0) > 1024)
                        throw new IllegalArgumentException();
                    reader.read(0);
                } finally { reader.dispose(); }
            }
        } catch (java.io.IOException | IllegalArgumentException ex) {
            throw new BusinessRuleException("Invalid feedback photo");
        }
    }

    private static void validateSubmission(Submission request) {
        if (request.photos() != null) request.photos().forEach(FeedbackController::validatePhoto);
        if (!TOPICS.containsAll(request.topics()) || (request.publicConsent() && request.comment().isBlank())) {
            throw new BusinessRuleException("Invalid feedback");
        }
    }

    @PutMapping("/me/feedback")
    public ApiResponse<Void> update(@RequestBody @Valid Submission request) {
        validateSubmission(request);
        var user = currentUser.getUserId().orElseThrow(() -> new AuthException("Unauthorized"));
        int changed = jdbc.update("""
                UPDATE experience_feedback SET rating=:rating, topics=:topics, comment=:comment,
                public_consent=:consent, public_author_name=:author, public_avatar=:avatar, photos=:photos, published=false WHERE user_id=:user AND submission_id=:id
                """, new MapSqlParameterSource("user", user).addValue("id", request.submissionId())
                .addValue("rating", request.rating()).addValue("topics", String.join(",", request.topics()))
                .addValue("comment", request.comment().strip()).addValue("consent", request.publicConsent()).addValue("author", publicAuthor(user, request))
                .addValue("avatar", request.publicConsent() && request.showName() && request.showAvatar() ?
                        jdbc.queryForObject("SELECT avatar_url FROM profiles WHERE id=:user", new MapSqlParameterSource("user", user), String.class) : null)
                .addValue("photos", request.photos() == null ? "" : String.join("\n", request.photos())));
        if (changed == 0) throw new ResourceNotFoundException("Feedback not found");
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/me/feedback/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") UUID id) {
        var user = currentUser.getUserId().orElseThrow(() -> new AuthException("Unauthorized"));
        int changed = jdbc.update("DELETE FROM experience_feedback WHERE user_id=:user AND submission_id=:id",
                new MapSqlParameterSource("user", user).addValue("id", id));
        if (changed == 0) throw new ResourceNotFoundException("Feedback not found");
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/feedback")
    public ApiResponse<AdminPage> history(@RequestParam(name = "page", defaultValue = "0") int page) {
        var user = currentUser.getUserId().orElseThrow(() -> new AuthException("Unauthorized"));
        if (page < 0) throw new BusinessRuleException("Invalid page");
        var filter = new MapSqlParameterSource("user", user).addValue("offset", (long) page * 10);
        String matching = " FROM experience_feedback WHERE user_id = :user";
        var items = entries(filter, matching, "LIMIT 10 OFFSET :offset");
        long total = jdbc.queryForObject("SELECT count(*)" + matching, filter, Long.class);
        return ApiResponse.ok(new AdminPage(items, total));
    }

    @GetMapping("/feedback/featured")
    public ApiResponse<List<PublishedReview>> featured() {
        return ApiResponse.ok(jdbc.query("""
                SELECT tier, rating, comment, public_author_name, public_avatar, photos, topics FROM experience_feedback
                WHERE published AND public_consent AND (:includeDemo OR (source <> 'LOCAL_DEMO' AND user_id NOT IN (:demoUsers)))
                ORDER BY created_at DESC, submission_id DESC LIMIT :limit
                """, new MapSqlParameterSource("demoUsers", DEMO_USERS).addValue("includeDemo", includeDemo).addValue("limit", 100), (rs, row) ->
                new PublishedReview(rs.getString("tier"), rs.getInt("rating"), rs.getString("comment"), rs.getString("public_author_name"), rs.getString("public_avatar"), photoList(rs.getString("photos")),
                        topicList(rs.getString("topics")))));
    }

    @GetMapping("/admin/feedback")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AdminPage> list(@RequestParam(name = "tier", defaultValue = "") String tier,
                                      @RequestParam(name = "topic", defaultValue = "") String topic,
                                      @RequestParam(name = "rating", defaultValue = "0") int rating,
                                      @RequestParam(name = "status", defaultValue = "") String status,
                                      @RequestParam(name = "from", required = false) LocalDate from,
                                      @RequestParam(name = "to", required = false) LocalDate to,
                                      @RequestParam(name = "page", defaultValue = "0") int page, @RequestParam(name = "size", defaultValue = "25") int size) {
        if (page < 0 || size < 1 || size > 25) throw new BusinessRuleException("Invalid page");
        var filters = filters(tier, topic, from, to, rating, status).addValue("offset", (long) page * size).addValue("size", size);
        var items = entries(filters, MATCHING, "LIMIT :size OFFSET :offset");
        long total = jdbc.queryForObject("SELECT count(*) " + MATCHING, filters, Long.class);
        return ApiResponse.ok(new AdminPage(items, total));
    }

    @GetMapping("/admin/feedback/export")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> export(@RequestParam(name = "tier", defaultValue = "") String tier,
                                         @RequestParam(name = "topic", defaultValue = "") String topic,
                                         @RequestParam(name = "rating", defaultValue = "0") int rating,
                                      @RequestParam(name = "status", defaultValue = "") String status,
                                      @RequestParam(name = "from", required = false) LocalDate from,
                                         @RequestParam(name = "to", required = false) LocalDate to) {
        var rows = entries(filters(tier, topic, from, to, rating, status), MATCHING, "LIMIT 10001");
        if (rows.size() > 10000) throw new BusinessRuleException("Narrow the date range");
        var csv = new StringBuilder("\uFEFFcreated_at,tier,rating,topics,source\r\n");
        for (var row : rows) {
            csv.append(row.createdAt()).append(',').append(csvCell(row.tier())).append(',')
                    .append(row.rating()).append(',').append(csvCell(String.join("|", row.topics())))
                    .append(',').append(csvCell(row.source())).append("\r\n");
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=timelens-feedback.csv")
                .body(csv.toString());
    }

    @PatchMapping("/admin/feedback/{user}/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> moderate(@PathVariable("user") UUID user, @PathVariable("id") UUID id,
                                      @RequestBody Moderation request) {
        int changed = jdbc.update("""
                UPDATE experience_feedback SET published = :published
                WHERE user_id = :user AND submission_id = :id
                  AND (NOT :published OR (public_consent AND length(trim(comment)) > 0))
                """, new MapSqlParameterSource("user", user).addValue("id", id)
                .addValue("published", request.published()));
        if (changed == 0) throw new ResourceNotFoundException("Review cannot be published");
        return ApiResponse.ok(null);
    }

    private List<Entry> entries(MapSqlParameterSource filters, String matching, String pagination) {
        return jdbc.query("""
                SELECT user_id, submission_id, tier, rating, topics, comment, public_consent, published, created_at, source, public_author_name, public_avatar, photos
                """ + matching + " ORDER BY created_at DESC, user_id DESC, submission_id DESC " + pagination,
                filters, (rs, row) -> new Entry(rs.getObject("user_id", UUID.class),
                        rs.getObject("submission_id", UUID.class), rs.getString("tier"), rs.getInt("rating"),
                        rs.getString("topics").isEmpty() ? List.of() : List.of(rs.getString("topics").split(",")),
                        rs.getString("comment"), rs.getBoolean("public_consent"), rs.getBoolean("published"),
                        rs.getObject("created_at", OffsetDateTime.class), rs.getString("source"), rs.getString("public_author_name"), rs.getString("public_avatar"), photoList(rs.getString("photos"))));
    }

    private static MapSqlParameterSource filters(String tier, String topic, LocalDate from, LocalDate to, int rating, String status) {
        if (rating < 0 || rating > 5 || !Set.of("", "published", "pending", "private").contains(status) || (!topic.isEmpty() && !TOPICS.contains(topic)) || (from != null && to != null && from.isAfter(to))) {
            throw new BusinessRuleException("Invalid filters");
        }
        var start = from == null ? LocalDate.of(1900, 1, 1) : from;
        var end = to == null ? LocalDate.of(9999, 1, 1) : to.plusDays(1);
        return new MapSqlParameterSource("tier", tier).addValue("rating", rating).addValue("status", status).addValue("topic", topic)
                .addValue("start", start.atStartOfDay(REPORT_ZONE).toOffsetDateTime())
                .addValue("end", end.atStartOfDay(REPORT_ZONE).toOffsetDateTime());
    }

    private static String csvCell(String value) {
        String trimmed = value.stripLeading();
        if ((!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                || value.startsWith("\t") || value.startsWith("\r") || value.startsWith("\n")) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}

