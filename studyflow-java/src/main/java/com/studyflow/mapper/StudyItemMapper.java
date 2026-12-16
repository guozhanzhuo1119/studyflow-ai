package com.studyflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.studyflow.entity.StudyItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StudyItemMapper extends BaseMapper<StudyItem> {
}
