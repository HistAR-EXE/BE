package com.histar.be.feedback;

import com.histar.be.common.exception.BusinessRuleException;
import com.histar.be.common.response.ApiResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/oc")
@PreAuthorize("hasRole('ADMIN')")
public class OcReportController {
    private final NamedParameterJdbcTemplate jdbc;
    public OcReportController(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    public ApiResponse<Map<String,Object>> report(@RequestParam("from") LocalDate from,
            @RequestParam("to") LocalDate to, @RequestParam(value="demo", defaultValue="false") boolean demo) {
        if (from.isAfter(to)) throw new BusinessRuleException("Invalid reporting period");
        var zone = ZoneId.of("Asia/Ho_Chi_Minh");
        var params = Map.of("start",from.atStartOfDay(zone).toOffsetDateTime(),
                "end",to.plusDays(1).atStartOfDay(zone).toOffsetDateTime(),"demo", demo);
        return ApiResponse.ok(jdbc.queryForMap("""
            WITH audience AS (
                SELECT id, created_at FROM profiles WHERE role='USER' AND
                (id IN ('5ba45043-aade-49ee-8183-090000000001','5ba45043-aade-49ee-8183-090000000002'))=:demo
            ), cohort AS (
                SELECT * FROM audience WHERE created_at >= :start AND created_at < :end
            ), orders AS (
                SELECT t.* FROM b2c_payment_transactions t JOIN audience a ON a.id=t.user_id
            ), paid AS (
                SELECT * FROM orders WHERE status='PAID' AND paid_at >= :start AND paid_at < :end
            )
            SELECT current_timestamp AS measured_at,
                (SELECT count(*) FROM cohort) AS registered,
                (SELECT count(*) FROM cohort c WHERE EXISTS (SELECT 1 FROM analytics_events e
                    WHERE e.user_id=c.id AND e.created_at>=c.created_at AND e.created_at<:end
                    AND e.event_type IN ('TOUR_SCENE_VIEWED','ARTIFACT_VIEWED','TIME_PORTAL_ERA_VIEWED'))) AS tried,
                (SELECT count(*) FROM cohort c WHERE EXISTS (SELECT 1 FROM referral_visits v
                    WHERE v.user_id=c.id AND v.visited_at<=c.created_at)) AS attributed,
                (SELECT count(*) FROM cohort c WHERE EXISTS (SELECT 1 FROM paid p
                    WHERE p.user_id=c.id AND p.paid_at>=c.created_at)) AS buyers,
                (SELECT round(avg(amount_vnd)) FROM paid) AS average_price,
                (SELECT count(*) FROM orders WHERE created_at>=:start AND created_at<:end) AS orders_created,
                (SELECT count(*) FROM paid) AS paid_orders,
                (SELECT coalesce(sum(amount_vnd),0) FROM paid) AS paid_value,
                (SELECT coalesce(sum(amount_vnd),0) FROM orders WHERE status='PENDING'
                    AND expires_at>now() AND created_at>=:start AND created_at<:end) AS pending_value,
                (SELECT count(*) FROM orders WHERE status='UNDERPAID' AND created_at>=:start AND created_at<:end) AS reconcile_orders,
                (SELECT count(distinct p.user_id) FROM paid p WHERE (SELECT count(*) FROM orders h
                    WHERE h.status='PAID' AND h.user_id=p.user_id AND h.paid_at<:end)>=2) AS repeat_buyers,
                (SELECT count(*) FROM experience_feedback f JOIN audience a ON a.id=f.user_id
                    WHERE f.created_at>=:start AND f.created_at<:end) AS feedback_count
            """,params));
    }
}
