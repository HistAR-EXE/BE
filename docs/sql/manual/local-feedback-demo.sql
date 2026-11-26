-- Local preview only. Run explicitly against the local timelens database.
-- Fixed IDs make repeated runs preserve moderation edits.
INSERT INTO profiles (id, email, display_name, tier, role, provider)
VALUES ('5ba45043-aade-49ee-8183-090000000001','feedback-free@example.invalid','DEMO • Free','FREE','USER','local'),
       ('5ba45043-aade-49ee-8183-090000000002','feedback-premium@example.invalid','DEMO • Premium','PREMIUM','USER','local')
ON CONFLICT (id) DO NOTHING;

INSERT INTO experience_feedback (user_id, submission_id, tier, rating, topics, comment, public_consent, published, source)
SELECT p.id, d.submission_id::uuid, p.tier, d.rating, d.topics, d.comment, d.consent, d.published, 'LOCAL_DEMO'
FROM (VALUES
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000001',5,'tour,history','[DEMO] Tour 360 giúp mình hình dung lối đi bên trong địa đạo.',true,true),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000002',4,'content,ai','[DEMO] Mình thích xem nội dung lịch sử rồi hỏi thêm trợ lý AI.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000003',3,'navigation','[DEMO] Mình muốn dễ tìm lại điểm vừa xem trên bản đồ.',true,false),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000004',2,'payment,access','[DEMO] Mình cần hướng dẫn kiểm tra trạng thái gói sau thanh toán.',false,false),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000005',5,'tour','[DEMO] Đứng giữa cảnh 360°, mình mới hình dung được lối đi trong địa đạo hẹp đến mức nào.',true,true),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000006',2,'performance','[DEMO] Trên điện thoại của mình, cảnh đầu tải khá lâu. Mình tưởng đã bấm nhầm nên quay ra hai lần.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000007',4,'history','[DEMO] Mình thích đọc chuyện về bếp Hoàng Cầm. Nếu có thêm hình nhìn từ bên trên thì dễ hình dung hơn.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000008',3,'navigation','[DEMO] Mình tìm được giếng nước nhưng lúc quay lại bản đồ thì phải dò lại vị trí vừa xem.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000009',1,'technical','[DEMO] Mình thử mở cảnh hai lần trên máy cũ, cả hai lần đều chỉ thấy màn hình trắng.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000010',5,'content','[DEMO] Phần kể chuyện ở bếp làm mình nhớ nhất. Chi tiết nấu cơm mà phải giấu khói rất dễ hiểu.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000011',4,'ai','[DEMO] Đọc xong mình hỏi trợ lý thêm một câu về địa đạo. Câu trả lời ngắn nên khá dễ theo.',true,true),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000012',2,'access','[DEMO] Mình đã mua gói nhưng loay hoay một lúc mới biết phải vào đâu để kiểm tra.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000013',5,'explore','[DEMO] Mình mở bản đồ cho ba xem cùng. Hai ba con dừng khá lâu ở khu sinh hoạt dưới lòng đất.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000014',3,'tour','[DEMO] Cảnh nhìn rõ trên máy tính. Khi xoay trên điện thoại, mình muốn có cách trở về hướng ban đầu.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000015',4,'quests','[DEMO] Các nhiệm vụ giúp mình biết nên khám phá gì tiếp theo, nhất là ở lần đầu vào tour.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000016',1,'navigation','[DEMO] Mình bị lạc giữa các cảnh và cuối cùng thoát ra trước khi tìm thấy chỗ muốn xem.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000017',5,'history','[DEMO] Mình nhớ được vị trí của bếp và giếng nhờ tự đi qua từng khu. Cách học này hợp với mình.',true,true),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000018',2,'content','[DEMO] Một số chữ trên điện thoại hơi nhỏ. Mình phải đưa màn hình lại gần mới đọc được.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000019',4,'tour','[DEMO] Mẹ mình lần đầu xem tour ảo mà vẫn tự xoay được cảnh. Nút đổi điểm nhìn có thể rõ hơn.',true,true),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000020',3,'pricing','[DEMO] Mình muốn xem cụ thể gói Premium mở thêm những trải nghiệm nào trước khi quyết định mua.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000021',5,'ar','[DEMO] Được xoay hiện vật để xem mặt sau là phần mình thích nhất trong buổi trải nghiệm.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000022',4,'content','[DEMO] Mỗi đoạn thuyết minh vừa đủ ngắn để mình đọc trên xe buýt. Mình muốn lưu lại đoạn yêu thích.',true,true),
 ('feedback-premium@example.invalid','17aba211-bacd-423b-8000-000000000023',2,'registration','[DEMO] Sau khi đăng nhập, mình phải tự tìm lại trải nghiệm đang xem dở. Khá mất hứng.',true,true),
 ('feedback-free@example.invalid','17aba211-bacd-423b-8000-000000000024',5,'explore','[DEMO] Mình đã quay lại xem căn bếp lần thứ hai vì lần đầu mải nhìn xung quanh mà bỏ sót chi tiết.',true,true)
) AS d(email,submission_id,rating,topics,comment,consent,published)
JOIN profiles p ON p.email=d.email AND p.id IN ('5ba45043-aade-49ee-8183-090000000001','5ba45043-aade-49ee-8183-090000000002')
ON CONFLICT (user_id,submission_id) DO NOTHING;

INSERT INTO analytics_events(id,user_id,event_type,source)
VALUES ('67aba211-bacd-423b-8000-000000000001','5ba45043-aade-49ee-8183-090000000001','TOUR_SCENE_VIEWED','LOCAL_DEMO'),
       ('67aba211-bacd-423b-8000-000000000002','5ba45043-aade-49ee-8183-090000000002','ARTIFACT_VIEWED','LOCAL_DEMO')
ON CONFLICT (id) DO NOTHING;

INSERT INTO b2c_payment_transactions(user_id,provider,order_code,transfer_content,amount_vnd,status,expires_at,paid_at)
SELECT '5ba45043-aade-49ee-8183-090000000002'::uuid,'LOCAL_DEMO',code,code,49000,status,
       now()+interval '5 days',CASE WHEN status='PAID' THEN now() END
FROM (VALUES ('TL-LOCAL-OC-01','PAID'),('TL-LOCAL-OC-02','PAID'),('TL-LOCAL-OC-03','PENDING')) demo(code,status)
ON CONFLICT (order_code) DO NOTHING;

INSERT INTO referral_codes(code,creator_name,headline)
VALUES ('oc-local-demo','LOCAL_DEMO','Nguồn giới thiệu demo OC')
ON CONFLICT (code) DO NOTHING;
INSERT INTO referral_visits(id,referral_code,user_id,session_id,visited_at)
SELECT '77aba211-bacd-423b-8000-000000000001','oc-local-demo',id,'oc-demo-session',created_at - interval '1 minute'
FROM profiles WHERE id='5ba45043-aade-49ee-8183-090000000001'
ON CONFLICT (id) DO NOTHING;
