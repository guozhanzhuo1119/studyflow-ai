-- V3：业务层级加深两层。
-- 旧链：科目(subjects) -> 章节(chapters) -> 知识点(knowledge_points) -> 母题(problems) -> 变题(variants)
-- 新链：学科(disciplines) -> 科目 -> 章节 -> 小节(sections) -> 知识点 -> 母题 -> 变题
-- 知识点挂载从 chapter_id 迁移到 section_id；每个存量章节自动创建一个“默认小节”收纳其知识点。
-- 旧库已有真实数据：表用 IF NOT EXISTS；删外键前先查 information_schema，避免外键名不一致导致失败。

-- 1) 学科表
CREATE TABLE IF NOT EXISTS `disciplines` (
  `id` varchar(36) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(200) DEFAULT NULL,
  `order_num` int DEFAULT NULL,
  `created_at` datetime NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 2) 小节表（章节之下）
CREATE TABLE IF NOT EXISTS `sections` (
  `id` varchar(36) NOT NULL,
  `chapter_id` varchar(36) NOT NULL,
  `name` varchar(100) NOT NULL,
  `order_num` int DEFAULT NULL,
  `created_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_sections_chapter_id` (`chapter_id`),
  CONSTRAINT `sections_ibfk_1` FOREIGN KEY (`chapter_id`) REFERENCES `chapters` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3) 科目归属学科
ALTER TABLE `subjects` ADD COLUMN `discipline_id` varchar(36) DEFAULT NULL;

INSERT INTO `disciplines` (`id`, `name`, `description`, `order_num`, `created_at`)
SELECT 'disc-default', '默认学科', '存量科目自动归入此学科，可自行改名', 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `disciplines` WHERE `id` = 'disc-default');

UPDATE `subjects` SET `discipline_id` = 'disc-default' WHERE `discipline_id` IS NULL;

ALTER TABLE `subjects`
  ADD CONSTRAINT `subjects_ibfk_discipline` FOREIGN KEY (`discipline_id`) REFERENCES `disciplines` (`id`);

-- 4) 为每个存量章节创建默认小节（幂等：已有小节的章节跳过）
INSERT INTO `sections` (`id`, `chapter_id`, `name`, `order_num`, `created_at`)
SELECT UUID(), c.`id`, '默认小节', 1, NOW()
FROM `chapters` c
WHERE NOT EXISTS (SELECT 1 FROM `sections` s WHERE s.`chapter_id` = c.`id`);

-- 5) 知识点改挂小节
ALTER TABLE `knowledge_points` ADD COLUMN `section_id` varchar(36) DEFAULT NULL;

UPDATE `knowledge_points` kp
SET kp.`section_id` = (
  SELECT s.`id` FROM `sections` s WHERE s.`chapter_id` = kp.`chapter_id`
  ORDER BY s.`order_num` ASC, s.`created_at` ASC LIMIT 1
);

ALTER TABLE `knowledge_points` MODIFY `section_id` varchar(36) NOT NULL;

-- 6) 移除旧的 chapter_id 外键与列（外键名在不同环境可能不同，先查再删）
SET @fk := (
  SELECT CONSTRAINT_NAME FROM information_schema.KEY_COLUMN_USAGE
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'knowledge_points'
    AND COLUMN_NAME = 'chapter_id'
    AND REFERENCED_TABLE_NAME = 'chapters'
  LIMIT 1
);
SET @ddl := IF(@fk IS NOT NULL,
  CONCAT('ALTER TABLE `knowledge_points` DROP FOREIGN KEY `', @fk, '`'),
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE `knowledge_points` DROP COLUMN `chapter_id`;

ALTER TABLE `knowledge_points`
  ADD KEY `ix_knowledge_points_section_id` (`section_id`),
  ADD CONSTRAINT `knowledge_points_ibfk_section` FOREIGN KEY (`section_id`) REFERENCES `sections` (`id`);
