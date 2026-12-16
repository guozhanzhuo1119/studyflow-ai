-- V5: 学习条目挂载泛化——任意层级（学科/科目/章节/小节/知识点）都可以直接插入文件。
-- 树变成真正的文件系统：每个节点下既有子层级，也能直接放文本笔记、图片、PDF、文档。

-- 1) 新增通用挂载列与原始文件名
ALTER TABLE `study_items`
  ADD COLUMN `owner_type` varchar(20) NOT NULL DEFAULT '' AFTER `id`,
  ADD COLUMN `owner_id` varchar(36) NOT NULL DEFAULT '' AFTER `owner_type`,
  ADD COLUMN `file_name` varchar(255) DEFAULT NULL AFTER `file_path`;

-- 2) 存量数据迁移：旧的双挂载列 -> owner
UPDATE `study_items` SET `owner_type` = 'knowledge_point', `owner_id` = `knowledge_point_id`
  WHERE `knowledge_point_id` IS NOT NULL;
UPDATE `study_items` SET `owner_type` = 'section', `owner_id` = `section_id`
  WHERE `knowledge_point_id` IS NULL AND `section_id` IS NOT NULL;

-- 3) 删除旧列（含列的索引由 MySQL 自动移除）
ALTER TABLE `study_items`
  DROP COLUMN `knowledge_point_id`,
  DROP COLUMN `section_id`;

-- 4) owner 索引
CREATE INDEX `ix_study_items_owner` ON `study_items` (`owner_type`, `owner_id`);
