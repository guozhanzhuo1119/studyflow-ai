-- V4: 学习条目（study_items）——让最底层支持任意形式的内容，不只依赖 AI 出题。
-- 知识点/小节下可以像文件夹一样放：文本笔记、图片（后续可扩展更多 type）。
-- 题目（problems/variants）依然是独立体系，与 study_items 并列。

CREATE TABLE IF NOT EXISTS `study_items` (
  `id` varchar(36) NOT NULL,
  -- 挂载点：优先挂知识点；未归类的可以直接挂小节。至少要有一个父级。
  `knowledge_point_id` varchar(36) DEFAULT NULL,
  `section_id` varchar(36) DEFAULT NULL,
  -- 冗余冗余父级：挂知识点时同时记录其所属小节，便于级联删除与按小节聚合
  `name` varchar(200) NOT NULL,
  -- 条目类型：text = 文本笔记；image = 图片
  `type` varchar(20) NOT NULL,
  -- type=text 时存正文（LONGTEXT，笔记可能很长）
  `content` longtext,
  -- type=image 时存相对路径（/uploads/study-items/xxx.png），静态资源映射对外访问
  `file_path` varchar(500) DEFAULT NULL,
  `order_num` int NOT NULL DEFAULT 0,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_study_items_kp` (`knowledge_point_id`),
  KEY `ix_study_items_section` (`section_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
