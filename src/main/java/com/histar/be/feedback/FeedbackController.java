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
    private static final String MATCHING = """
            FROM experience_feedback
            WHERE (:tier = '' OR tier = :tier)
              AND (:topic = '' OR (',' || topics || ',') LIKE ('%,' || :topic || ',%'))
              AND created_at >= :start AND created_at < :end
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentUserAccessor currentUser;
    private final BillingService billing;

    public record Submission(@NotNull UUID submissionId, @Min(1) @Max(5) int rating,
                             @NotNull @Size(max = 5) Set<@NotNull String> topics,
                             @NotNull @Size(max = 300) String comment, boolean publicConsent) {}

    public record Entry(UUID userId, UUID submissionId, String tier, int rating, List<String> topics,
                        String comment, boolean publicConsent, boolean published, OffsetDateTime createdAt) {}

    public record AdminPage(List<Entry> items, long total) {}

    public record PublishedReview(String tier, int rating, String comment) {}

    public record Moderation(boolean published) {}

    @PostMapping("/me/feedback")
    public ApiResponse<Void> submit(@RequestBody @Valid Submission request) {
        var user = currentUser.getUserId()
                .orElseThrow(() -> new AuthException("Unauthorized"));
        if (!TOPICS.containsAll(request.topics()) || (request.publicConsent() && request.comment().isBlank())) {
            throw new BusinessRuleException("Invalid feedback");
        }
        jdbc.update("""
                INSERT INTO experience_feedback (user_id, submission_id, tier, rating, topics, comment, public_consent)
                VALUES (:user, :id, :tier, :rating, :topics, :comment, :consent)
                ON CONFLICT DO NOTHING
                """, new MapSqlParameterSource("user", user).addValue("id", request.submissionId())
                .addValue("tier", billing.getStatus(user).tier())
                .addValue("rating", request.rating()).addValue("topics", String.join(",", request.topics()))
                .addValue("comment", request.comment().strip()).addValue("consent", request.publicConsent()));
        return ApiResponse.ok(null);
    }

    @GetMapping("/feedback/featured")
    public ApiResponse<List<PublishedReview>> featured() {
        return ApiResponse.ok(jdbc.query("""
                SELECT tier, rating, comment FROM experience_feedback
                WHERE published AND public_consent ORDER BY created_at DESC, submission_id DESC LIMIT 3
                """, new MapSqlParameterSource(), (rs, row) ->
                new PublishedReview(rs.getString("tier"), rs.getInt("rating"), rs.getString("comment"))));
    }

    @GetMapping("/admin/feedback")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AdminPage> list(@RequestParam(name = "tier", defaultValue = "") String tier,
                                      @RequestParam(name = "topic", defaultValue = "") String topic,
                                      @RequestParam(name = "from", required = false) LocalDate from,
                                      @RequestParam(name = "to", required = false) LocalDate to,
                                      @RequestParam(name = "page", defaultValue = "0") int page) {
        if (page < 0) throw new BusinessRuleException("Invalid page");
        var filters = filters(tier, topic, from, to).addValue("offset", (long) page * 25);
        var items = entries(filters, "LIMIT 25 OFFSET :offset");
        long total = jdbc.queryForObject("SELECT count(*) " + MATCHING, filters, Long.class);
        return ApiResponse.ok(new AdminPage(items, total));
    }

    @GetMapping("/admin/feedback/export")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> export(@RequestParam(name = "tier", defaultValue = "") String tier,
                                         @RequestParam(name = "topic", defaultValue = "") String topic,
                                         @RequestParam(name = "from", required = false) LocalDate from,
                                         @RequestParam(name = "to", required = false) LocalDate to) {
        var rows = entries(filters(tier, topic, from, to), "LIMIT 10001");
        if (rows.size() > 10000) throw new BusinessRuleException("Narrow the date range");
        var csv = new StringBuilder("\uFEFFcreated_at,tier,rating,topics,comment,source\r\n");
        for (var row : rows) {
            csv.append(row.createdAt()).append(',').append(csvCell(row.tier())).append(',')
                    .append(row.rating()).append(',').append(csvCell(String.join("|", row.topics())))
                    .append(',').append(csvCell(row.comment())).append(",WEB\r\n");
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

    private List<Entry> entries(MapSqlParameterSource filters, String pagination) {
        return jdbc.query("""
                SELECT user_id, submission_id, tier, rating, topics, comment, public_consent, published, created_at
                """ + MATCHING + " ORDER BY created_at DESC, user_id DESC, submission_id DESC " + pagination,
                filters, (rs, row) -> new Entry(rs.getObject("user_id", UUID.class),
                        rs.getObject("submission_id", UUID.class), rs.getString("tier"), rs.getInt("rating"),
                        rs.getString("topics").isEmpty() ? List.of() : List.of(rs.getString("topics").split(",")),
                        rs.getString("comment"), rs.getBoolean("public_consent"), rs.getBoolean("published"),
                        rs.getObject("created_at", OffsetDateTime.class)));
    }

    private static MapSqlParameterSource filters(String tier, String topic, LocalDate from, LocalDate to) {
        if ((!topic.isEmpty() && !TOPICS.contains(topic)) || (from != null && to != null && from.isAfter(to))) {
            throw new BusinessRuleException("Invalid filters");
        }
        var start = from == null ? LocalDate.of(1900, 1, 1) : from;
        var end = to == null ? LocalDate.of(9999, 1, 1) : to.plusDays(1);
        return new MapSqlParameterSource("tier", tier).addValue("topic", topic)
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

