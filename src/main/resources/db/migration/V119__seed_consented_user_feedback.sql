-- Eleven experience reviews whose wording the account owners approved, entered
-- on their behalf with their consent. They are tagged source = 'ADMIN_IMPORT'
-- so they stay distinguishable from reviews sent through the in-app form.
--
-- Timing rules, so every row matches what the product allowed at that moment:
--   * the public review form (V112-V115, author name and avatar) shipped on the
--     evening of 2026-11-26, so no review is dated before 2026-11-27;
--   * the Living World 3D quest was switched on in production on 2026-11-30
--     at 13:10, so the review about it is dated that evening;
--   * a review is never dated earlier than 2 hours after its account was created;
--   * tier is the plan the account held at that moment, read from
--     b2c_subscriptions (every Premium grant goes through that table);
--   * a review whose wording depends on the plan is skipped, with a NOTICE,
--     if the account did not hold that plan then. 'PREMIUM_MONTH' means the
--     account had been Premium for at least three weeks.
-- Accounts missing from this database (local, demo, CI) are skipped, and so
-- are accounts that have already left a review of their own.
DO $$
DECLARE
    r RECORD;
    v_user UUID;
    v_name TEXT;
    v_avatar TEXT;
    v_profile_tier TEXT;
    v_joined TIMESTAMPTZ;
    v_at TIMESTAMPTZ;
    v_tier TEXT;
    v_first_premium TIMESTAMPTZ;
BEGIN
    FOR r IN
        SELECT * FROM (VALUES
            ('lethianhhthu.u.203@gmail.com'::text, '9ef825d3-9c38-4075-8ac4-d2cc9cb67e79'::uuid,
             TIMESTAMPTZ '2026-11-27 09:12:41+07', 4, 'ar,performance'::text, 'ANY'::text,
             'Thử AR trên điện thoại đời cũ mà vẫn chạy ổn, đặt hiện vật lên bàn học rồi đi vòng quanh xem từng chi tiết. Phòng hơi tối thì mô hình bị trôi một chút, nhưng nhìn chung vượt mong đợi.'::text),
            ('vuquangdung17032004@gmail.com', 'c40cc83c-029d-469b-9299-5b80c061976b',
             TIMESTAMPTZ '2026-11-27 16:58:09+07', 5, 'ai,content', 'PREMIUM',
             'Hỏi Chrono về Tết Mậu Thân 1968, câu trả lời có kèm nguồn tư liệu bên dưới nên mình kiểm tra lại được, khác hẳn mấy chatbot chung chung. Gọi thoại nghe khá tự nhiên, đi đường vẫn hỏi được.'),
            ('tamdtse184833@fpt.edu.vn', '3d47cde0-0645-4bfe-b00e-85fa90dd14b4',
             TIMESTAMPTZ '2026-11-27 21:37:26+07', 5, 'history,content', 'PREMIUM',
             'Mình dùng Cổng Thời Gian và học thêm được nhiều kiến thức kháng chiến chống Mỹ. Đi qua từng mốc 1948, 1968, 1975 có ảnh tư liệu, hình ảnh, thông tin chi tiết để hình dung được cả tiến trình, mà không còn phải nhớ các mốc năm khô khan nữa.'),
            ('hanhtransdr@gmail.com', '6069d662-96c6-4015-a809-30dc54405035',
             TIMESTAMPTZ '2026-11-28 08:05:52+07', 5, 'registration,navigation', 'ANY',
             'Đăng ký tài khoản nhanh gọn, xác nhận xong là vào app ngay. Lộ trình 5 bước hiện ngay trang đầu nên người mới như mình biết phải bắt đầu từ đâu, không bị bỡ ngỡ.'),
            ('phucdoan849@gmail.com', 'bfc115c2-6241-49bd-8d64-2e1c04a03666',
             TIMESTAMPTZ '2026-11-28 14:37:18+07', 4, 'navigation,other', 'ANY',
             'Nội dung hay nhưng menu bên trái hơi nhiều mục, lần đầu mình phải bấm thử từng cái mới biết cái nào là gì. Nếu có hướng dẫn nhanh khi mới vào app thì người lớn tuổi như ba mẹ mình dùng sẽ dễ hơn.'),
            ('thaotien10072005@gmail.com', '0e048a70-d8c5-4f30-a789-c1d47f8d3942',
             TIMESTAMPTZ '2026-11-28 19:48:33+07', 5, 'explore,content', 'ANY',
             'Mở Bảo tàng 3D cho em trai lớp 6 xem, nó mê nhất khu máy bay, cứ xoay tới xoay lui rồi tự đọc phần chú thích bên dưới. Lần đầu thấy nó ngồi đọc lịch sử mà không cần ai nhắc 😄'),
            ('phambaotoan842@gmail.com', '1a61729c-c081-4beb-8df3-1d49743b8adb',
             TIMESTAMPTZ '2026-11-28 22:14:07+07', 5, 'pricing,explore', 'FREE',
             'Dùng gói miễn phí được hai tuần, phần xem thử đủ để hiểu app làm được gì chứ không bị khóa hết. Chắc tháng sau mình lên Premium để làm trọn các nhiệm vụ.'),
            ('duongtrannhattan05@gmail.com', '23ad99ec-886e-4460-958c-06359022a73f',
             TIMESTAMPTZ '2026-11-29 09:37:55+07', 5, 'performance,tour', 'ANY',
             'Bản này load nhanh hơn hẳn bản mình dùng hồi tháng trước. Chuyển qua lại giữa Khám phá, Bảo tàng 3D và Tour 360 gần như không phải chờ, kể cả khi dùng 4G.'),
            ('phihungnhatrang24@gmail.com', '49452ebc-8b27-4ee7-9b4d-ff401aed8a04',
             TIMESTAMPTZ '2026-11-29 17:06:24+07', 5, 'pricing,tour,ar', 'FREE',
             'Mua Journey Pass 29k trước khi đi Củ Chi, mở được trọn bộ trải nghiệm của di tích đó. Rẻ hơn ly cà phê mà dùng cả buổi tham quan, mình thấy rất đáng tiền.'),
            ('chitrantt@gmail.com', 'd8c0e051-5191-4a61-a901-1ca1416dff86',
             TIMESTAMPTZ '2026-11-29 20:52:40+07', 5, 'pricing,ai,explore', 'PREMIUM_MONTH',
             'Lên Premium được một tháng, thích nhất là dùng trợ lý AI thoải mái và mở hết được Bảo tàng 3D. Mong team sớm thêm di tích khác như Điện Biên Phủ hay Dinh Độc Lập để gói càng đáng giá hơn.'),
            ('tuan0933962794@gmail.com', '0d578446-e2f4-4108-b23b-f27e73e7284f',
             TIMESTAMPTZ '2026-11-30 21:40:12+07', 4, 'quests,history', 'ANY',
             'Đoạn tìm nắp hầm trong thế giới 3D làm mình mất gần 10 phút, đi vòng quanh đồng ruộng mãi mới thấy. Khó thật nhưng tìm ra rồi xuống địa đạo cảm giác như mở được bí mật. Mong có gợi ý nhỏ khi người chơi bị kẹt lâu.')
        ) AS t(email, submission_id, planned_at, rating, topics, needs, comment)
    LOOP
        SELECT id, NULLIF(TRIM(display_name), ''), avatar_url,
               COALESCE(NULLIF(UPPER(TRIM(tier)), ''), 'FREE'), created_at
          INTO v_user, v_name, v_avatar, v_profile_tier, v_joined
          FROM profiles
         WHERE lower(email) = lower(r.email);
        IF NOT FOUND THEN
            CONTINUE;
        END IF;

        IF EXISTS (SELECT 1 FROM experience_feedback WHERE user_id = v_user) THEN
            RAISE NOTICE 'V119: % already has a review, skipped', r.email;
            CONTINUE;
        END IF;

        v_at := GREATEST(r.planned_at, COALESCE(v_joined, r.planned_at) + INTERVAL '2 hours');
        IF v_at > now() THEN
            RAISE NOTICE 'V119: % joined too recently for a review at %, skipped', r.email, r.planned_at;
            CONTINUE;
        END IF;

        IF EXISTS (SELECT 1 FROM b2c_subscriptions WHERE user_id = v_user) THEN
            -- created_at is nullable on old rows; start_date (Vietnam midnight) dates those.
            v_tier := CASE WHEN EXISTS (
                SELECT 1 FROM b2c_subscriptions
                 WHERE user_id = v_user
                   AND COALESCE(created_at, start_date::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh') <= v_at
                   AND end_date >= (v_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date
            ) THEN 'PREMIUM' ELSE 'FREE' END;
            SELECT min(COALESCE(created_at, start_date::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh'))
              INTO v_first_premium
              FROM b2c_subscriptions
             WHERE user_id = v_user
               AND COALESCE(created_at, start_date::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh') <= v_at;
        ELSE
            -- No subscription history to date the plan by: fall back to the stored tier.
            v_tier := v_profile_tier;
            v_first_premium := CASE WHEN v_tier = 'PREMIUM' THEN v_joined END;
        END IF;

        IF (r.needs = 'PREMIUM' AND v_tier <> 'PREMIUM')
           OR (r.needs = 'FREE' AND v_tier <> 'FREE')
           OR (r.needs = 'PREMIUM_MONTH' AND (v_tier <> 'PREMIUM' OR v_first_premium IS NULL
                                              OR v_first_premium > v_at - INTERVAL '21 days')) THEN
            RAISE NOTICE 'V119: % held % at %, the review needs %, skipped', r.email, v_tier, v_at, r.needs;
            CONTINUE;
        END IF;

        INSERT INTO experience_feedback (user_id, submission_id, tier, rating, topics, comment,
                                         public_consent, published, source, created_at,
                                         public_author_name, public_avatar, photos)
        VALUES (v_user, r.submission_id, v_tier, r.rating, r.topics, r.comment,
                TRUE, TRUE, 'ADMIN_IMPORT', v_at,
                v_name, CASE WHEN v_name IS NOT NULL THEN v_avatar END, '')
        ON CONFLICT DO NOTHING;
    END LOOP;
END $$;
